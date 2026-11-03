package com.islandrebirth.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.Confidence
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
        // 14 effective minutes: 42 coins + 30 daily bonus, once.
        assertEquals(before.coins + 14 * 3 + 30, p.coins)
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
        assertEquals(PlaceCheck.NOT_ENOUGH_COINS, repo.place(BuildingType.WELL, 7, 7, t0.wallMs).check)
        assertEquals(start - BuildingType.PALM.cost, repo.player.first().coins)

        val palm = repo.buildings.first().first { it.x == 0 && it.y == 0 }
        assertEquals(PlaceCheck.OK, repo.move(palm.id, 7, 7))
        assertEquals(start - BuildingType.PALM.cost, repo.player.first().coins) // moving is free
        assertEquals(PlaceCheck.OK, repo.remove(palm.id, t0.wallMs))
        assertEquals(start - BuildingType.PALM.cost + BuildingType.PALM.cost / 2, repo.player.first().coins)

        val hut = repo.buildings.first().first { it.type == BuildingType.HUT }
        assertEquals(PlaceCheck.NOT_REMOVABLE, repo.remove(hut.id, t0.wallMs))
    }

    @Test
    fun `clear all resets to a fresh island`() = runBlocking {
        repo.place(BuildingType.PALM, 0, 0, t0.wallMs)
        repo.clearAll(t0.wallMs)
        assertEquals(EconomyRules.START_COINS, repo.player.first().coins)
        assertTrue(repo.buildings.first().none { it.x == 0 && it.y == 0 })
    }
}
