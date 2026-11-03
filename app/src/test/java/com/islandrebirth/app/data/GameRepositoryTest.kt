package com.islandrebirth.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.Confidence
import com.islandrebirth.app.domain.DailyQuests
import com.islandrebirth.app.domain.DailyRules
import com.islandrebirth.app.domain.QuestType
import com.islandrebirth.app.domain.ClaimCheck
import com.islandrebirth.app.domain.Territory
import com.islandrebirth.app.domain.EconomyRules
import com.islandrebirth.app.domain.FocusEngine
import com.islandrebirth.app.domain.FocusStatus
import com.islandrebirth.app.domain.PlaceCheck
import com.islandrebirth.app.domain.TimeReading
import com.islandrebirth.app.domain.Violation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class GameRepositoryTest {
    private lateinit var db: GameDatabase
    private lateinit var repo: GameRepository
    private val t0 = TimeReading(1_800_000_000_000L, 5_000_000L, 3)
    private val today = LocalDate.of(2026, 11, 3)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), GameDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = GameRepository(db)
        runBlocking { repo.ensureInitialized(t0.wallMs) }
    }

    @After
    fun tearDown() = db.close()

    private fun after(ms: Long) = TimeReading(t0.wallMs + ms, t0.elapsedMs + ms, 3)

    @Test
    fun `new player starts with island, hut and starter coins`() = runBlocking {
        val p = repo.player.first()
        assertEquals(EconomyRules.START_COINS, p.coins)
        assertEquals(100, p.hp)
        assertTrue(repo.buildings.first().any { it.type == BuildingType.HUT })
        repo.ensureInitialized(t0.wallMs + 1) // idempotent
        assertEquals(1, repo.buildings.first().count { it.type == BuildingType.HUT })
    }

    @Test
    fun `session survives a restart and settles exactly once`() = runBlocking {
        val id = repo.insertSession(FocusEngine.start(15, t0))
        // "App restarts": read it back from storage.
        val stored = repo.activeSession()!!
        assertEquals(id, stored.id)
        val done = FocusEngine.normalize(stored, after(15 * 60_000L))
        assertEquals(FocusStatus.COMPLETED, done.status)
        repo.saveSession(done)
        assertNull(repo.activeSession())

        val v = listOf(Violation("com.instagram.android", t0.wallMs + 60_000, t0.wallMs + 120_000, Confidence.HIGH))
        val before = repo.player.first()
        repo.settle(id, v, true, today, after(16 * 60_000L).wallMs)
        repo.settle(id, v + v, true, today, after(17 * 60_000L).wallMs) // duplicate call + duplicate events
        val p = repo.player.first()
        // 14 effective minutes inside the daily goal: 42 coins, once.
        assertEquals(before.coins + 14 * 3, p.coins)
        assertEquals(14, p.focusMinutesToday)
        assertEquals(14 * 2, p.xp)
        // 100 + 20 daily + 5 completion - 15 violation, capped at 100 → 100 - 15 + ... clamp
        assertEquals((100 + 20 + 5 - 15).coerceAtMost(100), p.hp)
        assertTrue(repo.unsettledSessions().isEmpty())
    }

    @Test
    fun `building purchases are atomic and validated`() = runBlocking {
        val start = repo.player.first().coins
        assertEquals(PlaceCheck.OK, repo.place(BuildingType.PALM, 0, 0, t0.wallMs).check)
        assertEquals(start - BuildingType.PALM.cost, repo.player.first().coins)
        assertEquals(PlaceCheck.OCCUPIED, repo.place(BuildingType.ROCK, 0, 0, t0.wallMs).check)
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, repo.place(BuildingType.ROCK, 8, 8, t0.wallMs).check)
        assertEquals(PlaceCheck.LOCKED, repo.place(BuildingType.WELL, 7, 7, t0.wallMs).check) // Lv5 item at Lv1
        assertEquals(start - BuildingType.PALM.cost, repo.player.first().coins)

        val palm = repo.buildings.first().first { it.x == 0 && it.y == 0 }
        assertEquals(PlaceCheck.OK, repo.move(palm.id, 7, 7))
        assertEquals(start - BuildingType.PALM.cost, repo.player.first().coins) // moving is free
        assertEquals(PlaceCheck.OK, repo.remove(palm.id, t0.wallMs))
        assertEquals(start - BuildingType.PALM.cost + BuildingType.PALM.cost / 2, repo.player.first().coins)

        val hut = repo.buildings.first().first { it.type == BuildingType.HUT }
        assertEquals(PlaceCheck.NOT_REMOVABLE, repo.remove(hut.id, t0.wallMs))
    }

    private fun completeSession(minutes: Int, startMs: Long): Long = runBlocking {
        val start = TimeReading(startMs, t0.elapsedMs, 3)
        val id = repo.insertSession(FocusEngine.start(minutes, start))
        val done = FocusEngine.normalize(repo.activeSession()!!, TimeReading(startMs + minutes * 60_000L, t0.elapsedMs + minutes * 60_000L, 3))
        repo.saveSession(done)
        repo.settle(id, emptyList(), false, today, startMs + minutes * 60_000L)
        id
    }

    @Test
    fun `reaching the daily goal opens the chest once and fills the collection`() = runBlocking {
        assertNull(repo.openChest(today, t0.wallMs)) // goal not reached yet
        completeSession(60, t0.wallMs)
        val p = repo.player.first()
        assertEquals(1, p.streak.count)
        val coins = p.coins
        val item = repo.openChest(today, t0.wallMs + 1, kotlin.random.Random(1))!!
        assertTrue(item.collectible)
        assertNull(repo.openChest(today, t0.wallMs + 2)) // once per day
        assertEquals(coins + DailyRules.CHEST_COINS, repo.player.first().coins)
        assertEquals(1, repo.inventory.first()[item])

        // Place it for free, take it back into the collection.
        val placed = repo.placeCollected(item, 0, 0, t0.wallMs)
        assertEquals(PlaceCheck.OK, placed.check)
        assertEquals(0, repo.inventory.first()[item])
        assertEquals(PlaceCheck.NOT_IN_COLLECTION, repo.placeCollected(item, 0, 1, t0.wallMs).check)
        repo.remove(placed.buildingId!!, t0.wallMs)
        assertEquals(1, repo.inventory.first()[item])
        assertEquals(coins + DailyRules.CHEST_COINS, repo.player.first().coins)
    }

    @Test
    fun `quests are claimed once and only when done`() = runBlocking {
        val quests = DailyQuests.forDate(today)
        val q = quests.first()
        assertFalse(repo.claimQuest(q, today, t0.wallMs)) // not done yet
        // Do a lot: a morning, pause-free 45-minute session plus a 25-minute one, place a building.
        val morning = java.time.LocalDateTime.of(2026, 11, 3, 9, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        completeSession(45, morning)
        completeSession(25, morning + 60 * 60_000L)
        repo.place(BuildingType.PALM, 0, 0, morning + 2 * 60 * 60_000L)
        val digest = repo.dayDigest(today)
        val done = quests.filter { DailyQuests.progress(it, digest).done }
        assertTrue(done.isNotEmpty())
        val before = repo.player.first().coins
        done.forEach { assertTrue(repo.claimQuest(it, today, morning)) }
        done.forEach { assertFalse(repo.claimQuest(it, today, morning)) }
        assertEquals(before + done.sumOf { it.reward }, repo.player.first().coins)
        assertFalse(repo.claimQuest(QuestType.entries.first { it !in quests }, today, morning)) // not today's quest
    }

    @Test
    fun `the world surrounds the island and grows one flag at a time`() = runBlocking {
        val world = repo.world.first()
        assertEquals(256, world.size)
        assertEquals(64, world.count { it.owned })
        assertEquals(Territory.START_FLAGS, repo.player.first().flags)

        assertEquals(ClaimCheck.NOT_ADJACENT, repo.claimTile(-2, 0, t0.wallMs).check)
        val r = repo.claimTile(-1, 0, t0.wallMs)
        assertEquals(ClaimCheck.OK, r.check)
        assertEquals(ClaimCheck.ALREADY_OWNED, repo.claimTile(-1, 0, t0.wallMs).check)
        assertEquals(Territory.START_FLAGS - 1, repo.player.first().flags)
        assertTrue(repo.world.first().single { it.x == -1 && it.y == 0 }.owned)

        // New land can be built on; the land beyond it still can't.
        assertEquals(PlaceCheck.OK, repo.place(BuildingType.PALM, -1, 0, t0.wallMs).check)
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, repo.place(BuildingType.PALM, -2, 0, t0.wallMs).check)

        repo.claimTile(-2, 0, t0.wallMs)
        repo.claimTile(-3, 0, t0.wallMs)
        assertEquals(ClaimCheck.NO_FLAGS, repo.claimTile(-4, 0, t0.wallMs).check)
    }

    @Test
    fun `daily quests pay expansion flags`() = runBlocking {
        val morning = java.time.LocalDateTime.of(2026, 11, 3, 9, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        completeSession(45, morning)
        completeSession(25, morning + 60 * 60_000L)
        repo.place(BuildingType.PALM, 0, 0, morning + 2 * 60 * 60_000L)
        val digest = repo.dayDigest(today)
        val done = DailyQuests.forDate(today).filter { DailyQuests.progress(it, digest).done }
        val flags = repo.player.first().flags
        done.forEach { repo.claimQuest(it, today, morning) }
        assertEquals(flags + done.size * Territory.FLAGS_PER_QUEST, repo.player.first().flags)
    }

    @Test
    fun `clear all resets to a fresh island`() = runBlocking {
        repo.place(BuildingType.PALM, 0, 0, t0.wallMs)
        repo.clearAll(t0.wallMs)
        assertEquals(EconomyRules.START_COINS, repo.player.first().coins)
        assertTrue(repo.buildings.first().none { it.x == 0 && it.y == 0 })
    }
}
