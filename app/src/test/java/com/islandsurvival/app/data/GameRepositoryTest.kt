package com.islandsurvival.app.data

import com.islandsurvival.app.domain.isAnimal

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.Confidence
import com.islandsurvival.app.domain.DailyQuests
import com.islandsurvival.app.domain.DailyRules
import com.islandsurvival.app.domain.QuestType
import com.islandsurvival.app.domain.ClaimCheck
import com.islandsurvival.app.domain.ReleaseCheck
import com.islandsurvival.app.domain.Territory
import com.islandsurvival.app.domain.EconomyRules
import com.islandsurvival.app.domain.FocusEngine
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.PlaceCheck
import com.islandsurvival.app.domain.ItemCheck
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.domain.GiftKind
import com.islandsurvival.app.domain.TimeReading
import com.islandsurvival.app.domain.Violation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
    /** 08:00 UTC + 13 h = night: no time-of-day bonus without lamps, so the numbers stay simple. */
    private val zone = java.time.ZoneOffset.ofHours(13)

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

    /** New islands start with 0 coins; tests that shop first get some. */
    private fun giveCoins(n: Int) = runBlocking { db.dao().updatePlayer(db.dao().player()!!.copy(coins = n)) }
    private fun giveFlags(n: Int) = runBlocking { db.dao().updatePlayer(db.dao().player()!!.copy(expansionFlags = n)) }

    @Test
    fun `new player starts with island, hut and starter coins`() = runBlocking {
        val p = repo.player.first()
        assertEquals(EconomyRules.START_COINS, p.coins)
        assertEquals(EconomyRules.HP_START, p.hp)
        assertTrue(repo.buildings.first().any { it.type == BuildingType.HUT })
        // Only 50 coins: no flags, rest tickets, items or decorations.
        assertEquals(listOf(BuildingType.HUT), repo.buildings.first().map { it.type })
        assertEquals(0, p.flags)
        assertEquals(0, p.streak.restTickets)
        assertEquals(0, p.diamonds)
        assertTrue(repo.inventory.first().values.all { it == 0 })
        assertTrue(repo.items.first().values.all { it == 0 })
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
        repo.settle(id, v, true, today, after(16 * 60_000L).wallMs, zone)
        repo.settle(id, v + v, true, today, after(17 * 60_000L).wallMs, zone) // duplicate call + duplicate events
        val p = repo.player.first()
        // 14 effective minutes inside the daily goal: 42 coins × the 14-minute bonus (1.12), once.
        assertEquals(before.coins + 47, p.coins)
        assertEquals(14, p.focusMinutesToday)
        assertEquals(31, p.xp)
        // Start 50 + 20 daily + 2 completion (the violation costs no HP), capped at the Lv1 max of 50.
        assertEquals(50, p.hp)
        assertTrue(repo.unsettledSessions().isEmpty())
    }

    @Test
    fun `building purchases are atomic and validated`() = runBlocking {
        giveCoins(300)
        val start = repo.player.first().coins
        assertEquals(PlaceCheck.OK, repo.place(BuildingType.PALM, 3, 3, t0.wallMs).check)
        assertEquals(start - BuildingType.PALM.cost, repo.player.first().coins)
        assertEquals(PlaceCheck.OCCUPIED, repo.place(BuildingType.ROCK, 3, 3, t0.wallMs).check)
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, repo.place(BuildingType.ROCK, 0, 0, t0.wallMs).check)
        assertEquals(PlaceCheck.LOCKED, repo.place(BuildingType.WELL, 5, 5, t0.wallMs).check) // Lv5 item at Lv1
        assertEquals(start - BuildingType.PALM.cost, repo.player.first().coins)

        val palm = repo.buildings.first().first { it.x == 3 && it.y == 3 }
        assertEquals(PlaceCheck.OK, repo.move(palm.id, 5, 5))
        assertEquals(start - BuildingType.PALM.cost, repo.player.first().coins) // moving is free
        assertEquals(PlaceCheck.OK, repo.remove(palm.id, t0.wallMs))
        // Removing never sells: it goes back to the bag, and placing it again is free.
        assertEquals(start - BuildingType.PALM.cost, repo.player.first().coins)
        assertEquals(1, repo.inventory.first()[BuildingType.PALM])
        assertEquals(PlaceCheck.OK, repo.restore(BuildingType.PALM, 5, 5, t0.wallMs).check)
        assertEquals(0, repo.inventory.first()[BuildingType.PALM])

        // A floor goes under a building on the same tile.
        assertEquals(PlaceCheck.OK, repo.place(BuildingType.WOOD_FLOOR, 5, 5, t0.wallMs).check)
        assertEquals(PlaceCheck.OCCUPIED, repo.place(BuildingType.SAND_PATH, 5, 5, t0.wallMs).check)

        val hut = repo.buildings.first().first { it.type == BuildingType.HUT }
        assertEquals(PlaceCheck.NOT_REMOVABLE, repo.remove(hut.id, t0.wallMs))
    }

    private fun completeSession(minutes: Int, startMs: Long): Long = runBlocking {
        val start = TimeReading(startMs, t0.elapsedMs, 3)
        val id = repo.insertSession(FocusEngine.start(minutes, start))
        val done = FocusEngine.normalize(repo.activeSession()!!, TimeReading(startMs + minutes * 60_000L, t0.elapsedMs + minutes * 60_000L, 3))
        repo.saveSession(done)
        repo.settle(id, emptyList(), false, today, startMs + minutes * 60_000L, zone)
        id
    }

    @Test
    fun `reaching the daily goal opens the chest once and fills the collection`() = runBlocking {
        assertNull(repo.openChest(today, t0.wallMs)) // goal not reached yet
        completeSession(60, t0.wallMs)
        val p = repo.player.first()
        assertEquals(0, p.streak.count) // the streak follows daily quests, not the focus goal
        val coins = p.coins
        val item = repo.openChest(today, t0.wallMs + 1, kotlin.random.Random(1))!!
        assertTrue(item.collectible)
        assertNull(repo.openChest(today, t0.wallMs + 2)) // once per day
        assertEquals(coins + DailyRules.CHEST_COINS, repo.player.first().coins)
        assertEquals(1, repo.inventory.first()[item])

        // Place it for free, take it back into the collection.
        val placed = repo.placeCollected(item, 3, 3, t0.wallMs)
        assertEquals(PlaceCheck.OK, placed.check)
        assertEquals(0, repo.inventory.first()[item])
        assertEquals(PlaceCheck.NOT_IN_COLLECTION, repo.placeCollected(item, 3, 4, t0.wallMs).check)
        repo.remove(placed.buildingId!!, t0.wallMs)
        assertEquals(1, repo.inventory.first()[item])
        assertEquals(coins + DailyRules.CHEST_COINS, repo.player.first().coins)
    }

    @Test
    fun `a long streak gets every streak building it reached, each once`() = runBlocking {
        val day = java.time.Instant.ofEpochMilli(t0.wallMs).atZone(zone).toLocalDate()
        // A 29-day streak from before 0.85.11: only the first round's buildings were ever given.
        val dao = db.dao()
        dao.updatePlayer(dao.player()!!.copy(streakCount = 29, bestStreak = 29, streakDate = day.minusDays(1).toString()))
        completeSession(45, t0.wallMs)
        assertEquals(30, repo.updateStreak(day, t0.wallMs, zone))
        // Days 3, 7, 14, 17, 21 and 28: two of each.
        val bag = repo.inventory.first()
        assertEquals(2, bag[BuildingType.CAMPFIRE])
        assertEquals(2, bag[BuildingType.LIGHTHOUSE])
        assertEquals(2, bag[BuildingType.WINDMILL])
        // Starting over later doesn't pay the same days again.
        dao.updatePlayer(dao.player()!!.copy(streakCount = 2, streakDate = day.toString()))
        val next = day.plusDays(1)
        completeSession(45, t0.wallMs + 24 * 3_600_000L)
        assertEquals(3, repo.updateStreak(next, t0.wallMs + 24 * 3_600_000L, zone))
        assertEquals(2, repo.inventory.first()[BuildingType.CAMPFIRE])
    }

    @Test
    fun `a day counts once any daily quest is done, and a vacation day keeps the streak`() = runBlocking {
        val day = java.time.Instant.ofEpochMilli(t0.wallMs).atZone(zone).toLocalDate() // 21:00 local
        assertNull(repo.updateStreak(day, t0.wallMs, zone)) // nothing done yet
        // 45 + 25 minutes, no pauses, nothing blocked: every quest but the morning one is done.
        completeSession(45, t0.wallMs)
        completeSession(25, t0.wallMs + 60 * 60_000L)
        assertEquals(1, repo.updateStreak(day, t0.wallMs, zone))
        assertNull(repo.updateStreak(day, t0.wallMs, zone)) // once a day
        assertEquals(1, repo.player.first().streak.count)

        // The next day: a vacation ticket instead of quests.
        val nextMs = t0.wallMs + 24 * 3_600_000L
        val next = day.plusDays(1)
        assertEquals(ItemCheck.NONE_OWNED, repo.useItem(ShopItem.VACATION_TICKET, nextMs, zone))
        giveCoins(1_000)
        assertEquals(ItemCheck.OK, repo.buyItem(ShopItem.VACATION_TICKET, nextMs, 2))
        assertEquals(ItemCheck.OK, repo.useItem(ShopItem.VACATION_TICKET, nextMs, zone))
        assertEquals(ItemCheck.ALREADY_ON_VACATION, repo.useItem(ShopItem.VACATION_TICKET, nextMs + 1, zone))
        assertEquals(1, repo.items.first()[ShopItem.VACATION_TICKET])
        assertTrue(repo.onVacation(next))
        assertEquals(1, repo.player.first().streak.count) // the vacation day doesn't count...
        assertNull(repo.updateStreak(next, nextMs, zone))
        // ...and the day after, the streak is still there.
        val later = com.islandsurvival.app.domain.StreakRules.rollover(repo.player.first().streak, next.plusDays(1))
        assertFalse(later.broken)
        assertEquals(1, later.streak.count)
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
        repo.place(BuildingType.PALM, 3, 3, morning + 2 * 60 * 60_000L)
        val digest = repo.dayDigest(today)
        val done = quests.filter { DailyQuests.progress(it, digest).done }
        assertTrue(done.isNotEmpty())
        val before = repo.player.first().coins
        val level = com.islandsurvival.app.domain.Progression.levelFor(repo.player.first().xp)
        done.forEach { assertTrue(repo.claimQuest(it, today, morning)) }
        done.forEach { assertFalse(repo.claimQuest(it, today, morning)) }
        // Quest coins grow with the island's level (0.56.0).
        assertEquals(before + done.sumOf { com.islandsurvival.app.domain.LevelScale.coins(it.reward, level) }, repo.player.first().coins)
        assertFalse(repo.claimQuest(QuestType.entries.first { it !in quests }, today, morning)) // not today's quest
    }

    @Test
    fun `a claim can be undone for its flag and redone`() = runBlocking {
        giveFlags(2) // new islands start without flags
        val flags = repo.player.first().flags
        assertEquals(ClaimCheck.OK, repo.claimTile(1, 4, t0.wallMs).check)
        assertEquals(flags - 1, repo.player.first().flags)

        // 上一步: the land goes back and the flag is refunded.
        assertTrue(repo.unclaimTile(1, 4, t0.wallMs))
        assertEquals(flags, repo.player.first().flags)
        assertFalse(repo.world.first().any { it.x == 1 && it.y == 4 && it.owned })
        assertFalse(repo.unclaimTile(1, 4, t0.wallMs)) // not owned any more

        // 下一步: claiming it again works.
        assertEquals(ClaimCheck.OK, repo.claimTile(1, 4, t0.wallMs).check)
        assertEquals(flags - 1, repo.player.first().flags)
        assertTrue(repo.world.first().any { it.x == 1 && it.y == 4 && it.owned })

        // Land with a building on it can't be taken back.
        giveCoins(100)
        assertEquals(PlaceCheck.OK, repo.place(BuildingType.PALM, 1, 4, t0.wallMs).check)
        assertFalse(repo.unclaimTile(1, 4, t0.wallMs))
    }

    @Test
    fun `claimed land can be given back for its flag any time, but not the start or a bridge`() = runBlocking {
        giveFlags(3)
        assertEquals(ClaimCheck.OK, repo.claimTile(1, 4, t0.wallMs).check)
        assertEquals(ClaimCheck.OK, repo.claimTile(0, 4, t0.wallMs).check)
        val flags = repo.player.first().flags
        // The starting island and the tile holding the arm on stay.
        assertEquals(ReleaseCheck.START, repo.releaseTile(2, 4, t0.wallMs))
        assertEquals(ReleaseCheck.SPLITS, repo.releaseTile(1, 4, t0.wallMs))
        // Burnt land is repaired first.
        db.dao().setTileDamaged(0, 4, true)
        assertEquals(ReleaseCheck.BURNT, repo.releaseTile(0, 4, t0.wallMs))
        db.dao().setTileDamaged(0, 4, false)
        // The tip goes back, then the one before it.
        assertEquals(ReleaseCheck.OK, repo.releaseCheck(0, 4))
        assertEquals(ReleaseCheck.OK, repo.releaseTile(0, 4, t0.wallMs))
        assertEquals(ReleaseCheck.OK, repo.releaseTile(1, 4, t0.wallMs))
        assertEquals(flags + 2, repo.player.first().flags)
        assertEquals(25, repo.world.first().count { it.owned })
        assertEquals(ReleaseCheck.NOT_OWNED, repo.releaseTile(1, 4, t0.wallMs))
        // Claimed again later, it can go back again (one flag each way).
        assertEquals(ClaimCheck.OK, repo.claimTile(1, 4, t0.wallMs).check)
        assertEquals(ReleaseCheck.OK, repo.releaseTile(1, 4, t0.wallMs))
        assertEquals(flags + 2, repo.player.first().flags)
    }

    @Test
    fun `the territory grows one flag at a time with no world edge`() = runBlocking {
        val world = repo.world.first()
        assertEquals(25, world.size) // only owned land is stored
        assertTrue(world.all { it.owned })
        assertEquals(Territory.START_FLAGS, repo.player.first().flags)
        assertEquals(ClaimCheck.NO_FLAGS, repo.claimTile(1, 4, t0.wallMs).check)
        giveFlags(3)

        assertEquals(ClaimCheck.NOT_ADJACENT, repo.claimTile(0, 4, t0.wallMs).check)
        val r = repo.claimTile(1, 4, t0.wallMs)
        assertEquals(ClaimCheck.OK, r.check)
        assertEquals(ClaimCheck.ALREADY_OWNED, repo.claimTile(1, 4, t0.wallMs).check)
        assertEquals(2, repo.player.first().flags)
        assertTrue(repo.world.first().single { it.x == 1 && it.y == 4 }.owned)

        // New land can be built on; the land beyond it still can't.
        giveCoins(100)
        assertEquals(PlaceCheck.OK, repo.place(BuildingType.PALM, 1, 4, t0.wallMs).check)
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, repo.place(BuildingType.PALM, 0, 4, t0.wallMs).check)

        repo.claimTile(0, 4, t0.wallMs)
        repo.claimTile(-1, 4, t0.wallMs) // beyond where the old 16×16 world had its rim
        assertEquals(28, repo.world.first().size)
        assertEquals(ClaimCheck.NO_FLAGS, repo.claimTile(-2, 4, t0.wallMs).check)

        // Scorched land blocks flags next to it.
        giveFlags(5)
        db.dao().setTileDamaged(2, 2, true)
        assertEquals(ClaimCheck.NEXT_TO_BURNT, repo.claimTile(2, 1, t0.wallMs).check)
        assertEquals(5, repo.player.first().flags)
    }

    @Test
    fun `cheap scorched land is repaired with coins only, valuable land also costs diamonds`() = runBlocking {
        val dao = db.dao()
        dao.updatePlayer(dao.player()!!.copy(coins = 1_000, diamonds = 0, xp = 3_000)) // Lv8
        dao.setTileDamaged(3, 3, true)
        assertEquals(0, repo.repairCost(3, 3, t0.wallMs).diamonds)
        assertEquals(PlaceCheck.OK, repo.repair(3, 3, t0.wallMs))
        dao.updatePlayer(dao.player()!!.copy(diamonds = 100))
        assertEquals(PlaceCheck.OK, repo.place(BuildingType.UNICORN, 3, 4, t0.wallMs).check)
        dao.updatePlayer(dao.player()!!.copy(diamonds = 0))
        dao.setTileDamaged(3, 4, true)
        assertTrue(repo.repairCost(3, 4, t0.wallMs).diamonds > 0)
        assertEquals(PlaceCheck.NOT_ENOUGH_DIAMONDS, repo.repair(3, 4, t0.wallMs))
    }

    @Test
    fun `winter buildings are only sold in winter`() = runBlocking {
        giveCoins(1_000)
        val nov = java.time.LocalDateTime.of(2026, 11, 20, 12, 0).atZone(zone).toInstant().toEpochMilli()
        val jun = java.time.LocalDateTime.of(2027, 6, 20, 12, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(PlaceCheck.OUT_OF_SEASON, repo.buyBuilding(BuildingType.WINTER_SNOWBALLS, jun, zone = zone))
        assertEquals(PlaceCheck.OK, repo.buyBuilding(BuildingType.WINTER_SNOWBALLS, nov, zone = zone))
        // Once bought it can be placed any time of year.
        assertEquals(PlaceCheck.OK, repo.placeCollected(BuildingType.WINTER_SNOWBALLS, 3, 3, jun).check)
    }

    @Test
    fun `premium buildings cost diamonds and return to the collection`() = runBlocking {
        assertEquals(EconomyRules.START_DIAMONDS, repo.player.first().diamonds)
        val dao = db.dao()
        dao.updatePlayer(dao.player()!!.copy(xp = 3_000, diamonds = 100)) // Lv8
        val coins = repo.player.first().coins
        val r = repo.place(BuildingType.UNICORN, 3, 3, t0.wallMs)
        assertEquals(PlaceCheck.OK, r.check)
        assertEquals(70, repo.player.first().diamonds)
        assertEquals(coins, repo.player.first().coins)
        assertEquals(PlaceCheck.OK, repo.place(BuildingType.GOLD_STATUE, 5, 5, t0.wallMs).check)
        assertEquals(20, repo.player.first().diamonds)
        assertEquals(PlaceCheck.NOT_ENOUGH_DIAMONDS, repo.place(BuildingType.AURORA_LAMP, 2, 2, t0.wallMs).check)
        repo.remove(r.buildingId!!, t0.wallMs)
        assertEquals(1, repo.inventory.first()[BuildingType.UNICORN])
        assertEquals(20, repo.player.first().diamonds) // no refund: it went back to the collection
        assertEquals(PlaceCheck.OK, repo.placeCollected(BuildingType.UNICORN, 3, 4, t0.wallMs).check)
        assertEquals(20, repo.player.first().diamonds) // placing it again is free
    }

    @Test
    fun `potions, food and fertilizer are bought with coins and used from the bag`() = runBlocking {
        val dao = db.dao()
        dao.updatePlayer(dao.player()!!.copy(coins = 1_000, xp = 2_000, hp = 10)) // Lv6
        assertEquals(ItemCheck.OK, repo.buyItem(ShopItem.POTION_SMALL, t0.wallMs))
        assertEquals(1_000 - 60, repo.player.first().coins)
        assertEquals(1, repo.items.first()[ShopItem.POTION_SMALL])
        assertEquals(ItemCheck.LOCKED, repo.buyItem(ShopItem.POTION_LARGE, t0.wallMs))
        assertEquals(ItemCheck.OK, repo.useItem(ShopItem.POTION_SMALL, t0.wallMs))
        // A small potion heals 20 at Lv1, scaled with max HP (2,000 XP is Lv6: 75/50 → 30).
        val lv = com.islandsurvival.app.domain.Progression.levelFor(2_000)
        assertEquals(10 + com.islandsurvival.app.domain.LevelScale.hp(20, lv), repo.player.first().hp)
        assertEquals(ItemCheck.NONE_OWNED, repo.useItem(ShopItem.POTION_SMALL, t0.wallMs))

        // Burn the island, then a small fertilizer restores a 3×3 square.
        dao.tiles().forEach { dao.setTileDamaged(it.x, it.y, true) }
        repo.buyItem(ShopItem.FERTILIZER_SMALL, t0.wallMs)
        val r = repo.useFertilizer(ShopItem.FERTILIZER_SMALL, 4, 4)
        assertEquals(ItemCheck.OK, r.check)
        assertEquals(9, r.restored.size)
        assertEquals(25 - 9, repo.damagedTiles.first().size)

        assertEquals(ItemCheck.OK, repo.buyItem(ShopItem.FLAG, t0.wallMs))
        assertEquals(Territory.START_FLAGS + 1, repo.player.first().flags)
    }

    @Test
    fun `on vacation the island doesn't get hungry, and after it hunger carries on from the end`() = runBlocking {
        val hour = 3_600_000L
        repo.applyHunger(t0.wallMs + 24 * hour) // a day: half way to the Lv1 cap
        assertEquals(50, repo.player.first().hunger.hunger)
        assertTrue(repo.startVacation(t0.wallMs + 24 * hour))
        assertTrue(com.islandsurvival.app.domain.VacationRules.on(repo.player.first().restUntilMs))
        // Ten days away: no hunger, no HP lost.
        val away = repo.applyHunger(t0.wallMs + 11 * 24 * hour)
        assertEquals(0, away.hpLoss)
        assertEquals(50, repo.player.first().hunger.hunger)
        assertEquals(50, repo.player.first().hp)
        // Back: a day later it is full (the other half), not starving for ten days.
        repo.endVacation(t0.wallMs + 11 * 24 * hour)
        assertFalse(com.islandsurvival.app.domain.VacationRules.on(repo.player.first().restUntilMs))
        repo.applyHunger(t0.wallMs + 12 * 24 * hour)
        assertEquals(100, repo.player.first().hunger.hunger)
        assertEquals(50, repo.player.first().hp)
    }

    @Test
    fun `no vacation in the middle of a focus session`() = runBlocking {
        val id = repo.insertSession(com.islandsurvival.app.domain.FocusEngine.start(25, t0), null)
        assertTrue(id > 0)
        assertFalse(repo.startVacation(t0.wallMs + 60_000L))
        assertFalse(com.islandsurvival.app.domain.VacationRules.on(repo.player.first().restUntilMs))
    }

    @Test
    fun `a rest ticket stops hunger for the rest of the day`() = runBlocking {
        val zone = java.time.ZoneOffset.UTC
        assertEquals(ItemCheck.NONE_OWNED, repo.useItem(ShopItem.REST_TICKET, t0.wallMs, zone)) // none at the start
        db.dao().updatePlayer(db.dao().player()!!.copy(restTickets = 1))
        val start = repo.player.first().streak.restTickets
        assertEquals(ItemCheck.OK, repo.useItem(ShopItem.REST_TICKET, t0.wallMs, zone))
        assertEquals(start - 1, repo.player.first().streak.restTickets)
        assertEquals(ItemCheck.ALREADY_RESTING, repo.useItem(ShopItem.REST_TICKET, t0.wallMs + 1, zone))
        val midnight = repo.player.first().restUntilMs
        assertTrue(midnight > t0.wallMs)
        repo.applyHunger(midnight - 1)
        assertEquals(0, repo.player.first().hunger.hunger) // no hunger while resting
    }

    @Test
    fun `starving to hp 0 is a game over - the level's xp gone, level kept, once`() = runBlocking {
        val dao = db.dao()
        val lv5 = com.islandsurvival.app.domain.Progression.xpForLevel(5) + 50
        dao.updatePlayer(dao.player()!!.copy(xp = lv5))
        val r = repo.applyHunger(t0.wallMs + 54 * 3_600_000L) // Lv5: full after 49.2 h, then starving to HP 0
        assertEquals(com.islandsurvival.app.domain.GameOver(5, 5, 50), r.gameOver)
        val p = repo.player.first()
        assertEquals(0, p.hp)
        assertEquals(com.islandsurvival.app.domain.Progression.xpForLevel(5), p.xp)
        assertTrue(r.burned.isNotEmpty())
        // Still at 0 later: no second Game Over until HP has come back up.
        assertNull(repo.applyHunger(t0.wallMs + 58 * 3_600_000L).gameOver)
        assertEquals(com.islandsurvival.app.domain.Progression.xpForLevel(5), repo.player.first().xp)
    }

    @Test
    fun `a fire charm saves the island from starvation`() = runBlocking {
        val dao = db.dao()
        dao.updatePlayer(dao.player()!!.copy(coins = 1_000, xp = 1_000)) // Lv5
        assertEquals(ItemCheck.OK, repo.buyItem(ShopItem.FIRE_CHARM, t0.wallMs))
        val r = repo.applyHunger(t0.wallMs + 52 * 3_600_000L) // Lv5: full after 49.2 h, then starving to HP 0
        assertTrue(r.burned.isEmpty())
        assertEquals(1, repo.player.first().hp)
        assertEquals(0, repo.items.first()[ShopItem.FIRE_CHARM] ?: 0)
    }

    @Test
    fun `buildings bought in the shop go to the bag and are placed for free`() = runBlocking {
        giveCoins(100)
        val coins = repo.player.first().coins
        assertEquals(PlaceCheck.OK, repo.buyBuilding(BuildingType.PALM, t0.wallMs))
        assertEquals(coins - BuildingType.PALM.cost, repo.player.first().coins)
        assertEquals(1, repo.inventory.first()[BuildingType.PALM])
        assertEquals(PlaceCheck.OK, repo.placeCollected(BuildingType.PALM, 3, 3, t0.wallMs).check)
        assertEquals(coins - BuildingType.PALM.cost, repo.player.first().coins)
        assertEquals(PlaceCheck.MEMBERS_ONLY, repo.buyBuilding(BuildingType.MEMBER_TEMPLE, t0.wallMs))
    }

    @Test
    fun `the starter pass opens a cell per focus day and pays each once`() = runBlocking {
        assertEquals(0, repo.starterPass().opened)
        assertNull(repo.claimStarterCell(1, t0.wallMs))
        val day = 24 * 3_600_000L
        completeSession(25, t0.wallMs)
        completeSession(25, t0.wallMs + 3_600_000L) // same day: still one cell
        completeSession(25, t0.wallMs + day)
        completeSession(25, t0.wallMs + 2 * day)
        val s = repo.starterPass()
        assertEquals(3, s.opened)
        assertEquals(listOf(1, 2, 3), s.claimable)
        val coins = repo.player.first().coins
        assertNotNull(repo.claimStarterCell(1, t0.wallMs))
        assertNull(repo.claimStarterCell(1, t0.wallMs))
        assertEquals(coins + 100, repo.player.first().coins)
        assertNull(repo.claimStarterCell(4, t0.wallMs))
        repo.claimStarterCell(3, t0.wallMs)
        assertEquals(1, repo.inventory.first()[BuildingType.LAMP])
        assertEquals(listOf(2), repo.starterPass().claimable)
    }

    @Test
    fun `the comeback reward heals the island and pays once per 60 days`() = runBlocking {
        val dao = db.dao()
        val made = java.time.Instant.ofEpochMilli(t0.wallMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        assertNull(repo.comebackDue(made, made.plusDays(10)))
        // Two vacation days: 21 days missed minus 2 is still short of 20.
        listOf(3L, 4L).forEach {
            dao.insertLedger(com.islandsurvival.app.data.LedgerEntity(currency = "REWARD", delta = 0, reason = "VACATION", sessionId = null,
                idempotencyKey = "vacation:${made.plusDays(it)}", createdAtMs = t0.wallMs))
        }
        assertNull(repo.comebackDue(made, made.plusDays(22)))
        val back = made.plusDays(25)
        assertEquals(22, repo.comebackDue(made, back))
        dao.insertLedger(com.islandsurvival.app.data.LedgerEntity(currency = "XP_LOST", delta = -120, reason = "GAME_OVER", sessionId = null,
            idempotencyKey = "hunger:test", createdAtMs = t0.wallMs + 5 * 86_400_000L))
        val tile = dao.tiles().first { it.owned }
        dao.setTileDamaged(tile.x, tile.y, true)
        dao.updatePlayer(dao.player()!!.copy(hp = 0))
        val before = repo.player.first()
        val g = repo.claimComeback(made, back, t0.wallMs + 25 * 86_400_000L)!!
        val after = repo.player.first()
        assertEquals(120, g.xpBack)
        assertEquals(1, g.repaired)
        assertEquals(before.xp + 120, after.xp)
        assertEquals(before.coins + g.coins, after.coins)
        assertEquals(before.diamonds + g.diamonds, after.diamonds)
        assertEquals(after.maxHp(), after.hp)
        assertTrue(after.buff(com.islandsurvival.app.domain.BuffType.WELCOME_BACK, t0.wallMs + 26 * 86_400_000L))
        assertFalse(dao.tiles().first { it.x == tile.x && it.y == tile.y }.damaged)
        assertNull(repo.claimComeback(made, back, t0.wallMs + 25 * 86_400_000L))
        // Away again soon after: not before 60 days.
        assertNull(repo.comebackDue(back, back.plusDays(30)))
        assertEquals(59, repo.comebackDue(back, back.plusDays(60)))
    }

    @Test
    fun `newbie quests pay their reward once when all are done`() = runBlocking {
        assertTrue(repo.newbieProgress().done.isEmpty())
        assertFalse(repo.claimNewbieReward(t0.wallMs))
        completeSession(25, t0.wallMs)
        repo.place(BuildingType.ROCK, 3, 3, t0.wallMs)
        giveFlags(1)
        repo.claimTile(1, 4, t0.wallMs)
        repo.setBlocked("com.instagram.android", "Instagram", true)
        repo.buyItem(ShopItem.POTION_SMALL, t0.wallMs)
        // 0.80.0: and an island event (fishing once, before 1.0.0), and a visit next door.
        assertFalse(repo.newbieProgress().allDone)
        repo.claimIslandEvent(today, t0.wallMs, slot = 0, score = 1)
        repo.noteNeighborVisit(t0.wallMs)
        assertTrue(repo.newbieProgress().allDone)
        val before = repo.player.first()
        val potions = repo.items.first()[ShopItem.POTION_SMALL] ?: 0
        assertTrue(repo.claimNewbieReward(t0.wallMs))
        assertFalse(repo.claimNewbieReward(t0.wallMs))
        assertEquals(1, db.dao().countLedgerKey("newbie:reward:c"))
        assertEquals(1, db.dao().countLedgerKey("newbie:reward:d"))
        val after = repo.player.first()
        assertEquals(before.coins + 100, after.coins)
        assertEquals(before.diamonds + 20, after.diamonds)
        assertEquals((before.streak.restTickets + 1).coerceAtMost(3), after.streak.restTickets)
        assertEquals(potions + 1, repo.items.first()[ShopItem.POTION_SMALL])
        assertEquals(1, repo.items.first()[ShopItem.FERTILIZER_SMALL])
        assertTrue(repo.newbieProgress().claimed)
    }

    @Test
    fun `three ad chests a day, each paid once, and members get the daily gift`() = runBlocking {
        // 1.0.0: three 廣告禮包 a day; each pays the chest picked, once.
        for (n in 1..com.islandsurvival.app.domain.AdChestRules.PER_DAY) {
            val (next, chests) = repo.nextAdChests(today)!!
            assertEquals(n, next)
            assertEquals(chests, repo.nextAdChests(today)!!.second) // the same three until one is opened
            assertEquals(chests[1], repo.claimAdChest(today, n, 1, t0.wallMs))
            assertNull(repo.claimAdChest(today, n, 0, t0.wallMs))
        }
        assertEquals(3, repo.adChestsOpened(today))
        assertNull(repo.nextAdChests(today))
        assertNull(repo.claimAdChest(today, 4, 0, t0.wallMs))
        assertNotNull(repo.nextAdChests(today.plusDays(1)))

        assertFalse(repo.claimMemberDaily(today, t0.wallMs)) // not a member yet
        assertTrue(repo.subscribe("tok-1", t0.wallMs))
        assertFalse(repo.subscribe("tok-1", t0.wallMs)) // same purchase only once
        val p = repo.player.first()
        assertTrue(p.subscribed(t0.wallMs + 29L * 24 * 3_600_000))
        assertEquals(1, repo.items.first()[ShopItem.POTION_LARGE])
        assertTrue(repo.claimMemberDaily(today, t0.wallMs))
        assertFalse(repo.claimMemberDaily(today, t0.wallMs))
        assertEquals(1, repo.items.first()[ShopItem.RICEBALL])
    }

    @Test
    fun `1_0_0 the membership subscription grants each Play order once`() = runBlocking {
        val day = 86_400_000L
        val playEnd = t0.wallMs + 31 * day
        assertTrue(repo.subscribe("tok#GPA.1", t0.wallMs, playEnd))
        assertEquals(playEnd, repo.player.first().subscriptionUntilMs) // Google's end when it is later than 30 days
        assertFalse(repo.subscribe("tok#GPA.1", t0.wallMs + day, playEnd)) // the same order: once
        // The renewal: a new order on the same token, items again.
        assertTrue(repo.subscribe("tok#GPA.1..0", playEnd, playEnd + 28 * day))
        assertEquals(playEnd + 30 * day, repo.player.first().subscriptionUntilMs)
        assertEquals(2, repo.items.first()[ShopItem.POTION_LARGE])
    }

    @Test
    fun `live events 1_0_0 - more ad chests, diamond bonus, login gift, pass points`() = runBlocking {
        // 廣告寶箱加碼: the day's limit goes up while the event is on.
        repeat(3) { n -> repo.claimAdChest(today, n + 1, 0, t0.wallMs) }
        assertNull(repo.nextAdChests(today))
        assertEquals(4, repo.nextAdChests(today, perDay = 5)!!.first)
        assertNotNull(repo.claimAdChest(today, 4, 2, t0.wallMs, perDay = 5))
        assertNull(repo.claimAdChest(today, 6, 0, t0.wallMs, perDay = 5))

        // 儲值鑽石加贈: once per purchase, in the ledger with the purchase.
        val d0 = repo.player.first().diamonds
        assertTrue(repo.grantDiamonds(330, "tok-b", t0.wallMs))
        assertTrue(repo.grantDiamondBonus(66, "tok-b", t0.wallMs))
        assertFalse(repo.grantDiamondBonus(66, "tok-b", t0.wallMs))
        assertEquals(d0 + 396, repo.player.first().diamonds)

        // 每日登入禮: once a day per event; coins and diamonds also in the ledger.
        val gift = com.islandsurvival.app.domain.CodeReward("live:7", coins = 300, diamonds = 5, items = listOf(ShopItem.POTION_SMALL to 1))
        val p0 = repo.player.first()
        assertTrue(repo.grantLiveGift(7, today, gift, t0.wallMs))
        assertFalse(repo.grantLiveGift(7, today, gift, t0.wallMs))
        assertTrue(repo.grantLiveGift(7, today.plusDays(1), gift, t0.wallMs))
        assertEquals(p0.coins + 600, repo.player.first().coins)
        assertEquals(p0.diamonds + 10, repo.player.first().diamonds)
        val keys = db.dao().ledgerKeysWithPrefix("livegift:7:$today")
        assertTrue(keys.containsAll(listOf("livegift:7:$today", "livegift:7:$today:c", "livegift:7:$today:d")))

        // 通行證點數加成: focus points +100%, and the day's focus cap still counts only the focus points.
        val month = com.islandsurvival.app.domain.MonthlyPass.season(today)
        val start = java.time.LocalDateTime.of(2026, 11, 3, 9, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val id = repo.insertSession(FocusEngine.start(30, TimeReading(start, t0.elapsedMs, 3)))
        repo.saveSession(FocusEngine.normalize(repo.activeSession()!!, TimeReading(start + 30 * 60_000L, t0.elapsedMs + 30 * 60_000L, 3)))
        repo.settle(id, emptyList(), false, today, start + 30 * 60_000L, zone, live = com.islandsurvival.app.domain.LiveBoost(passPercent = 100))
        assertEquals(18, repo.focusPassToday(today))
        assertEquals(36, repo.passPoints(month))
    }

    @Test
    fun `purchased diamonds are granted once per purchase token`() = runBlocking {
        val before = repo.player.first().diamonds
        assertTrue(repo.grantDiamonds(330, "token-1", t0.wallMs))
        assertFalse(repo.grantDiamonds(330, "token-1", t0.wallMs))
        assertEquals(before + 330, repo.player.first().diamonds)
    }

    @Test
    fun `buying several items or buildings at once charges for all of them`() = runBlocking {
        db.dao().let { dao -> dao.updatePlayer(dao.player()!!.copy(coins = 1_000)) }
        assertEquals(com.islandsurvival.app.domain.ItemCheck.OK, repo.buyItem(ShopItem.POTION_SMALL, t0.wallMs, quantity = 3))
        assertEquals(3, repo.items.first()[ShopItem.POTION_SMALL])
        assertEquals(1_000 - 3 * ShopItem.POTION_SMALL.coinCost, repo.player.first().coins)
        // Not enough for all of them: nothing is bought.
        assertEquals(com.islandsurvival.app.domain.ItemCheck.NOT_ENOUGH_COINS, repo.buyItem(ShopItem.POTION_SMALL, t0.wallMs, quantity = 99))
        assertEquals(3, repo.items.first()[ShopItem.POTION_SMALL])

        val coins = repo.player.first().coins
        assertEquals(PlaceCheck.OK, repo.buyBuilding(BuildingType.ROCK, t0.wallMs, quantity = 4))
        assertEquals(coins - 4 * BuildingType.ROCK.cost, repo.player.first().coins)
        assertEquals(4, repo.inventory.first()[BuildingType.ROCK])
    }

    @Test
    fun `the level can be set directly from the test tools`() = runBlocking {
        repo.setLevel(12)
        assertEquals(12, com.islandsurvival.app.domain.Progression.levelFor(repo.player.first().xp))
        repo.setLevel(500)
        assertEquals(com.islandsurvival.app.domain.Progression.MAX_LEVEL, com.islandsurvival.app.domain.Progression.levelFor(repo.player.first().xp))
        repo.setLevel(1)
        val p = repo.player.first()
        assertEquals(1, com.islandsurvival.app.domain.Progression.levelFor(p.xp))
        assertTrue(p.hp <= com.islandsurvival.app.domain.HpRules.max(1))
    }

    @Test
    fun `a bundle grants everything once per token and respects its purchase limit`() = runBlocking {
        val starter = com.islandsurvival.app.domain.BundleShop.byId("bundle_starter")!!
        val before = repo.player.first()
        assertTrue(repo.grantBundle(starter, "b-1", t0.wallMs))
        assertFalse(repo.grantBundle(starter, "b-1", t0.wallMs)) // same purchase only once
        val after = repo.player.first()
        assertEquals(before.coins + starter.coins, after.coins)
        assertEquals(before.diamonds + starter.diamonds, after.diamonds)
        assertEquals(before.flags + starter.flags, after.flags)
        assertEquals(2, repo.items.first()[ShopItem.POTION_SMALL])
        assertEquals(3, repo.items.first()[ShopItem.RICEBALL])
        assertEquals(1, repo.bundlesBought(starter))
        // The starter pack is limited to one: a second purchase grants nothing.
        assertFalse(repo.grantBundle(starter, "b-2", t0.wallMs))
        assertEquals(after.coins, repo.player.first().coins)

        // Unlimited bundles can be bought again.
        val focus = com.islandsurvival.app.domain.BundleShop.byId("bundle_focus")!!
        assertTrue(repo.grantBundle(focus, "b-3", t0.wallMs))
        assertTrue(repo.grantBundle(focus, "b-4", t0.wallMs))
        assertEquals(4, repo.items.first()[ShopItem.FOCUS_TEA])
    }

    @Test
    fun `hp above the level's max comes down to it`() = runBlocking {
        val dao = db.dao()
        dao.updatePlayer(dao.player()!!.copy(hp = 60)) // a save from when Lv1 allowed 60
        assertTrue(repo.clampHpToMax())
        assertEquals(50, repo.player.first().hp)
        assertFalse(repo.clampHpToMax()) // nothing to do the second time
    }

    @Test
    fun `friend gifts are paid once and sending one takes it from you`() = runBlocking {
        val dao = db.dao()
        dao.updatePlayer(dao.player()!!.copy(coins = 100, diamonds = 20))
        fun gift(id: Long, kind: GiftKind, amount: Int = 0, items: List<Pair<ShopItem, Int>> = emptyList()) =
            com.islandsurvival.app.domain.FriendGift(id, "愛麗絲", kind, amount, items)
        // Sending: taken first, refused when there isn't enough, put back on failure.
        assertFalse(repo.takeForGift(gift(0, GiftKind.COINS, 500), t0.wallMs))
        assertTrue(repo.takeForGift(gift(0, GiftKind.COINS, 60), t0.wallMs))
        assertEquals(40, repo.player.first().coins)
        repo.refundGift(gift(0, GiftKind.COINS, 60), t0.wallMs)
        assertEquals(100, repo.player.first().coins)
        assertFalse(repo.takeForGift(gift(0, GiftKind.DIAMONDS, 30), t0.wallMs))
        assertTrue(repo.takeForGift(gift(0, GiftKind.DIAMONDS, 10), t0.wallMs))
        assertEquals(10, repo.player.first().diamonds)
        repo.refundGift(gift(0, GiftKind.DIAMONDS, 10), t0.wallMs)
        assertEquals(20, repo.player.first().diamonds)
        assertFalse(repo.takeForGift(gift(0, GiftKind.PACK, 1, listOf(ShopItem.POTION_SMALL to 1)), t0.wallMs)) // none in the bag
        // Receiving: each gift once.
        val coins = gift(11, GiftKind.COINS, 300)
        assertTrue(repo.receiveGift(coins, t0.wallMs))
        assertFalse(repo.receiveGift(coins, t0.wallMs))
        assertEquals(400, repo.player.first().coins)
        assertTrue(repo.receiveGift(gift(12, GiftKind.DIAMONDS, 30), t0.wallMs))
        assertEquals(50, repo.player.first().diamonds)
        val pack = gift(13, GiftKind.PACK, 5, listOf(ShopItem.POTION_SMALL to 3, ShopItem.CAKE to 2))
        assertTrue(repo.receiveGift(pack, t0.wallMs))
        assertFalse(repo.receiveGift(pack, t0.wallMs))
        // A pack goes out whole, or not at all.
        assertFalse(repo.takeForGift(gift(0, GiftKind.PACK, 5, listOf(ShopItem.POTION_SMALL to 3, ShopItem.CAKE to 3)), t0.wallMs))
        assertTrue(repo.takeForGift(gift(0, GiftKind.PACK, 5, listOf(ShopItem.POTION_SMALL to 3, ShopItem.CAKE to 2)), t0.wallMs))
        assertFalse(repo.takeForGift(gift(0, GiftKind.PACK, 1, listOf(ShopItem.POTION_SMALL to 1)), t0.wallMs))
        // 1.0.0 儲值禮物: the whole top-up (bonus included), once; an unknown pack gives nothing.
        val before = repo.player.first()
        val topUp = com.islandsurvival.app.domain.FriendGift(14, "愛麗絲", GiftKind.PAID_PACK, 1, packId = "diamonds_330")
        assertTrue(repo.receiveGift(topUp, t0.wallMs))
        assertFalse(repo.receiveGift(topUp, t0.wallMs))
        assertEquals(before.diamonds + 330, repo.player.first().diamonds)
        assertTrue(repo.receiveGift(com.islandsurvival.app.domain.FriendGift(15, "愛麗絲", GiftKind.PAID_PACK, 1, packId = "coins_720"), t0.wallMs))
        assertEquals(before.coins + 756, repo.player.first().coins)
        assertTrue(repo.receiveGift(com.islandsurvival.app.domain.FriendGift(16, "愛麗絲", GiftKind.PAID_PACK, 1, packId = "nope"), t0.wallMs))
        assertEquals(before.coins + 756, repo.player.first().coins)
    }

    @Test
    fun `a gift code pays once`() = runBlocking {
        val before = repo.player.first()
        val r = com.islandsurvival.app.domain.CodeReward("WELCOME", coins = 500, diamonds = 30, items = listOf(ShopItem.CAKE to 2), buildings = listOf(BuildingType.PALM to 1))
        assertTrue(repo.grantCodeReward(r, t0.wallMs))
        assertFalse(repo.grantCodeReward(r.copy(code = "welcome"), t0.wallMs))
        val p = repo.player.first()
        assertEquals(before.coins + 500, p.coins)
        assertEquals(before.diamonds + 30, p.diamonds)
        assertEquals(2, repo.items.first()[ShopItem.CAKE])
        assertEquals(1, repo.inventory.first()[BuildingType.PALM])
    }

    @Test
    fun `glory monuments come one per 30 days, each once`() = runBlocking {
        assertEquals(listOf(BuildingType.GLORY_MONUMENT), repo.grantGloryMonuments(1, t0.wallMs))
        assertEquals(emptyList<BuildingType>(), repo.grantGloryMonuments(1, t0.wallMs))
        // Four months later: the 2nd to 4th.
        assertEquals(
            listOf(BuildingType.GLORY_MONUMENT_BRONZE, BuildingType.GLORY_MONUMENT_BRONZE, BuildingType.GLORY_MONUMENT_SILVER),
            repo.grantGloryMonuments(4, t0.wallMs),
        )
        val inv = repo.inventory.first()
        assertEquals(1, inv[BuildingType.GLORY_MONUMENT])
        assertEquals(2, inv[BuildingType.GLORY_MONUMENT_BRONZE])
        assertEquals(1, inv[BuildingType.GLORY_MONUMENT_SILVER])
        assertFalse(BuildingType.GLORY_MONUMENT_DIAMOND.purchasable)
    }

    @Test
    fun `membership days and passes from the admin site, and a free trial, arrive once`() = runBlocking {
        val month = com.islandsurvival.app.domain.MonthlyPass.season(java.time.Instant.ofEpochMilli(t0.wallMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate())
        val flags = repo.player.first().flags
        val r = com.islandsurvival.app.domain.CodeReward("mail:9", memberDays = 10, passes = 2)
        assertTrue(repo.grantMailReward(9, r, t0.wallMs))
        assertFalse(repo.grantMailReward(9, r, t0.wallMs))
        val p = repo.player.first()
        assertEquals(t0.wallMs + 10 * 86_400_000L, p.subscriptionUntilMs)
        // No welcome gift: that's for purchases.
        assertEquals(flags, p.flags)
        assertEquals(0, repo.paidPurchases())
        // The membership gave this month's 豪華版, so the two passes are the next two months.
        assertTrue(repo.passPremium(month))
        assertTrue(repo.passPremium(month.plusMonths(1)))
        assertTrue(repo.passPremium(month.plusMonths(2)))
        assertFalse(repo.passPremium(month.plusMonths(3)))
        // A trial goes after the current membership, once.
        assertFalse(repo.trialGranted(4))
        assertTrue(repo.grantMemberTrial(4, 7, t0.wallMs))
        assertFalse(repo.grantMemberTrial(4, 7, t0.wallMs))
        assertTrue(repo.trialGranted(4))
        assertEquals(t0.wallMs + 17 * 86_400_000L, repo.player.first().subscriptionUntilMs)
    }

    @Test
    fun `a gifted membership and pass arrive once, and the pass moves to a month without one`() = runBlocking {
        val month = com.islandsurvival.app.domain.MonthlyPass.season(java.time.Instant.ofEpochMilli(t0.wallMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate())
        val member = com.islandsurvival.app.domain.FriendGift(21, "愛麗絲", GiftKind.MEMBERSHIP, 1)
        assertTrue(repo.receiveGift(member, t0.wallMs))
        assertFalse(repo.receiveGift(member, t0.wallMs))
        assertTrue(repo.player.first().subscribed(t0.wallMs))
        // A gift isn't the player's own purchase: first-purchase discounts stay.
        assertEquals(0, repo.paidPurchases())
        // The membership already gave this month's 豪華版, so a gifted pass goes to next month.
        assertTrue(repo.passPremium(month))
        assertFalse(repo.passPremium(month.plusMonths(1)))
        assertTrue(repo.receiveGift(com.islandsurvival.app.domain.FriendGift(22, "愛麗絲", GiftKind.PASS, 1), t0.wallMs))
        assertTrue(repo.passPremium(month.plusMonths(1)))
        assertTrue(repo.receiveGift(com.islandsurvival.app.domain.FriendGift(23, "愛麗絲", GiftKind.PASS, 1), t0.wallMs))
        assertTrue(repo.passPremium(month.plusMonths(2)))
        // Buying one for a friend counts as a purchase.
        assertTrue(repo.recordGiftPurchase(GiftKind.PASS, "tok-gift", t0.wallMs))
        assertFalse(repo.recordGiftPurchase(GiftKind.PASS, "tok-gift", t0.wallMs))
        assertEquals(1, repo.paidPurchases())
    }

    @Test
    fun `a friend's building goes on its tile when free, otherwise into the bag`() = runBlocking {
        val owned = db.dao().tiles().filter { it.owned }.map { com.islandsurvival.app.domain.Tile(it.x, it.y) }
        val taken = db.dao().buildings().map { com.islandsurvival.app.domain.Tile(it.x, it.y) }.toSet()
        val free = owned.first { it !in taken }
        val c1 = com.islandsurvival.app.domain.Contribution(21, "愛麗絲", BuildingType.PALM, free.x, free.y)
        assertEquals(GameRepository.ContributionResult.PLACED, repo.applyContribution(c1, t0.wallMs))
        assertEquals(GameRepository.ContributionResult.ALREADY, repo.applyContribution(c1, t0.wallMs))
        // The same tile again (now taken), and a tile outside the island: both go to the bag.
        val c2 = com.islandsurvival.app.domain.Contribution(22, "愛麗絲", BuildingType.PALM, free.x, free.y)
        val c3 = com.islandsurvival.app.domain.Contribution(23, "愛麗絲", BuildingType.BENCH, 400, 400)
        assertEquals(GameRepository.ContributionResult.TO_BAG, repo.applyContribution(c2, t0.wallMs))
        assertEquals(GameRepository.ContributionResult.TO_BAG, repo.applyContribution(c3, t0.wallMs))
        assertEquals(1, db.dao().inventory(BuildingType.PALM.name)?.count)
    }

    @Test
    fun `starving long enough burns the island`() = runBlocking {
        val hour = 3_600_000L
        // 48 h to reach the Lv1 cap, then a tick every 20 minutes at Lv1, a little slower with the
        // starting island's 防禦值 (25 tiles: 繁榮度 125, 5%: about 21 minutes).
        assertEquals(5, com.islandsurvival.app.domain.Defense.percent(repo.defense()))
        val r1 = repo.applyHunger(t0.wallMs + 48 * hour + 43 * 60_000L)
        assertEquals(20, r1.hpLoss)
        assertEquals(30, repo.player.first().hp)
        assertTrue(r1.burned.isEmpty())
        val r2 = repo.applyHunger(t0.wallMs + 50 * hour)
        assertEquals(30, r2.hpLoss)
        assertEquals(0, repo.player.first().hp)
        assertEquals(25, r2.burned.size)
        assertEquals(25, repo.damagedTiles.first().size)
        assertEquals(0, repo.applyHunger(t0.wallMs + 50 * hour).hpLoss) // nothing new
    }

    @Test
    fun `daily quests pay expansion flags`() = runBlocking {
        val morning = java.time.LocalDateTime.of(2026, 11, 3, 9, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        completeSession(45, morning)
        completeSession(25, morning + 60 * 60_000L)
        repo.place(BuildingType.PALM, 3, 3, morning + 2 * 60 * 60_000L)
        val digest = repo.dayDigest(today)
        val done = DailyQuests.forDate(today).filter { DailyQuests.progress(it, digest).done }
        val flags = repo.player.first().flags
        done.forEach { repo.claimQuest(it, today, morning) }
        assertEquals(flags + done.size * Territory.FLAGS_PER_QUEST, repo.player.first().flags)
    }

    @Test
    fun `clear all resets to a fresh island`() = runBlocking {
        repo.place(BuildingType.PALM, 3, 3, t0.wallMs)
        repo.clearAll(t0.wallMs)
        assertEquals(EconomyRules.START_COINS, repo.player.first().coins)
        assertTrue(repo.buildings.first().none { it.x == 3 && it.y == 3 })
    }

    @Test
    fun `an appeal returns a violation's hp once, twice a week at most`() = runBlocking {
        val dao = db.dao()
        val zoneNow = after(16 * 60_000L).wallMs
        // Three sessions, each with one penalised violation.
        val ids = (0 until 3).map { n ->
            val start = after(n * 60 * 60_000L)
            val id = repo.insertSession(FocusEngine.start(15, start))
            val done = FocusEngine.normalize(repo.activeSession()!!, TimeReading(start.wallMs + 15 * 60_000L, start.elapsedMs + 15 * 60_000L, 3))
            repo.saveSession(done)
            val v = listOf(Violation("com.instagram.android", start.wallMs + 60_000, start.wallMs + 120_000, Confidence.HIGH))
            repo.settle(id, v, true, today, start.wallMs + 16 * 60_000L, zone)
            id
        }
        // Since 0.31.0 a violation costs no HP by itself; appeals are for records from before then.
        ids.forEach { id -> dao.events(id).filter { it.type == "VIOLATION" }.forEach { dao.markPenalized(it.id) } }
        val events = ids.map { id -> dao.events(id).single { it.type == "VIOLATION" } }
        assertTrue(events.all { it.penalized })
        dao.updatePlayer(dao.player()!!.copy(hp = 20))

        val (ok, refund) = repo.appeal(events[0].id, com.islandsurvival.app.domain.AppealRules.Reason.NOT_ME, zoneNow)
        assertEquals(com.islandsurvival.app.domain.AppealCheck.OK, ok)
        assertEquals(10, refund)
        assertEquals(30, dao.player()!!.hp)
        assertEquals(com.islandsurvival.app.domain.AppealRules.Reason.NOT_ME, com.islandsurvival.app.domain.AppealRules.reasonOf(dao.event(events[0].id)!!.details))
        assertEquals(com.islandsurvival.app.domain.AppealCheck.ALREADY, repo.appeal(events[0].id, com.islandsurvival.app.domain.AppealRules.Reason.NOT_ME, zoneNow).first)
        assertEquals(com.islandsurvival.app.domain.AppealCheck.OK, repo.appeal(events[1].id, com.islandsurvival.app.domain.AppealRules.Reason.WRONG, zoneNow).first)
        assertEquals(0, repo.appealsLeft(zoneNow))
        assertEquals(com.islandsurvival.app.domain.AppealCheck.LIMIT, repo.appeal(events[2].id, com.islandsurvival.app.domain.AppealRules.Reason.URGENT, zoneNow).first)
        // A week later the window has moved on.
        val nextWeek = zoneNow + com.islandsurvival.app.domain.AppealRules.WINDOW_MS + 1
        assertEquals(com.islandsurvival.app.domain.AppealCheck.OK, repo.appeal(events[2].id, com.islandsurvival.app.domain.AppealRules.Reason.URGENT, nextWeek).first)
    }

    @Test
    fun `each stall's bar fills with focus, a full bar pays one round, and land limits the stalls`() = runBlocking {
        val dao = db.dao()
        val tent = BuildingType.TENT // the first stall: 30 minutes
        val id1 = dao.insertBuilding(BuildingEntity(type = tent.name, x = 3, y = 3, createdAtMs = t0.wallMs))
        val id2 = dao.insertBuilding(BuildingEntity(type = BuildingType.SEAFOOD_STALL.name, x = 4, y = 3, createdAtMs = t0.wallMs))
        repo.stalls().forEach { assertEquals(0, it.minutes); assertFalse(it.ready) }
        assertEquals(0, repo.runStall(id1, 0, t0.wallMs)) // not full yet
        // 30 focused minutes: the tent is full, the seafood stall (Lv38, 80 minutes) isn't.
        val id = repo.insertSession(FocusEngine.start(30, t0))
        repo.saveSession(FocusEngine.normalize(repo.activeSession()!!, after(30 * 60_000L)))
        repo.settle(id, emptyList(), true, today, after(31 * 60_000L).wallMs, zone)
        val (a, b) = repo.stalls()
        assertTrue(a.ready)
        assertEquals(30, a.minutes)
        assertFalse(b.ready)
        assertEquals(30f / com.islandsurvival.app.domain.StallRules.minutesToFill(BuildingType.SEAFOOD_STALL), b.progress)
        // A full bar pays the stall's coins plus the game's tip, once; the bar starts over.
        val coins = repo.player.first().coins
        val paid = repo.runStall(id1, 45, after(40 * 60_000L).wallMs)
        assertEquals(com.islandsurvival.app.domain.StallGame.total(com.islandsurvival.app.domain.StallRules.reward(tent), 45), paid)
        assertEquals(coins + paid, repo.player.first().coins)
        assertEquals(0, repo.runStall(id1, 45, after(41 * 60_000L).wallMs))
        assertEquals(0, repo.stalls().first { it.id == id1 }.minutes)
        // The first island (25 tiles) runs 2 stalls: a third can't be placed, and one put there anyway rests.
        dao.upsertInventory(com.islandsurvival.app.data.InventoryEntity(tent.name, 1, 1))
        val taken = dao.buildings().map { it.x to it.y }.toSet()
        val free = dao.tiles().filter { it.owned && !it.damaged && (it.x to it.y) !in taken }.first()
        assertEquals(PlaceCheck.STALL_LIMIT, repo.placeCollected(tent, free.x, free.y, t0.wallMs).check)
        val id3 = dao.insertBuilding(BuildingEntity(type = tent.name, x = free.x, y = free.y, createdAtMs = t0.wallMs))
        assertFalse(repo.stalls().first { it.id == id3 }.open)
        // 同款加成 (1.0.0): two tents now, so each tent's round pays 20% more; the seafood stall doesn't.
        repo.stalls().first { it.id == id1 }.let { assertEquals(2, it.sameKind); assertEquals(com.islandsurvival.app.domain.StallRules.reward(tent) * 120 / 100, it.reward) }
        assertEquals(0, repo.stalls().first { it.id == id2 }.bonusPercent)
        // The old till (before progress bars) is paid out once.
        dao.updatePlayer(dao.player()!!.copy(harvestCoins = 50))
        val before = repo.player.first().coins
        assertEquals(50, repo.cashOldTill(t0.wallMs))
        assertEquals(before + 50, repo.player.first().coins)
        assertEquals(0, repo.cashOldTill(t0.wallMs))
        assertTrue(id2 > 0)
    }

    @Test
    fun `the first islander thanks the player once their request is done`() = runBlocking {
        val who = com.islandsurvival.app.domain.Islander.FISHER // the hut is enough
        assertTrue(who in com.islandsurvival.app.domain.Islander.livingWith(repo.houseCount()))
        val day = LocalDate.of(2026, 11, 3)
        // Nothing done yet: no reward.
        assertFalse(repo.claimIslander(who, day, t0.wallMs))
        // Achievements: a brand-new island has reached nothing that pays.
        val stats = repo.achievementStats()
        assertEquals(0, stats.sessions)
        assertTrue(repo.collectedTypes().contains(BuildingType.HUT))
        assertFalse(repo.claimAchievement(com.islandsurvival.app.domain.Achievement.SESSIONS_1, t0.wallMs))
    }

    @Test
    fun `an achievement pays once`() = runBlocking {
        val id = repo.insertSession(FocusEngine.start(15, t0))
        repo.saveSession(FocusEngine.normalize(repo.activeSession()!!, after(15 * 60_000L)))
        repo.settle(id, emptyList(), true, today, after(16 * 60_000L).wallMs, zone)
        assertEquals(1, repo.achievementStats().sessions)
        val coins = repo.player.first().coins
        assertTrue(repo.claimAchievement(com.islandsurvival.app.domain.Achievement.SESSIONS_1, t0.wallMs))
        assertFalse(repo.claimAchievement(com.islandsurvival.app.domain.Achievement.SESSIONS_1, t0.wallMs))
        assertEquals(coins + com.islandsurvival.app.domain.Achievement.SESSIONS_1.coins, repo.player.first().coins)
        assertTrue(com.islandsurvival.app.domain.Achievement.SESSIONS_1.key in repo.claimedAchievements())
    }

    @Test
    fun `levelling up gives coins and flags once per level`() = runBlocking {
        val dao = db.dao()
        dao.updatePlayer(dao.player()!!.copy(xp = com.islandsurvival.app.domain.Progression.xpForLevel(2) - 1))
        val before = repo.player.first()
        val id = repo.insertSession(FocusEngine.start(15, t0))
        repo.saveSession(FocusEngine.normalize(repo.activeSession()!!, after(15 * 60_000L)))
        val settled = repo.settle(id, emptyList(), true, today, after(16 * 60_000L).wallMs, zone)
        val p = repo.player.first()
        assertEquals(2, com.islandsurvival.app.domain.Progression.levelFor(p.xp))
        assertEquals(before.coins + (settled.coinsGained ?: 0) + com.islandsurvival.app.domain.LevelRewards.coins(2), p.coins)
        assertEquals(before.flags + com.islandsurvival.app.domain.LevelRewards.flags(2), p.flags)
        // A permanent extra max HP and hunger cap on top of the level's own.
        assertEquals(before.maxHpBonus + com.islandsurvival.app.domain.LevelRewards.maxHp(2), p.maxHpBonus)
        assertEquals(before.hungerCapBonus + com.islandsurvival.app.domain.LevelRewards.hungerCap(2), p.hungerCapBonus)
        assertTrue(settled.notes!!.contains("升到 Lv 2"))
        assertTrue(settled.notes!!.contains("土地養分上限"))
        val gift = com.islandsurvival.app.domain.LevelRewards.items(2, before.createdAtMs)
        val bag = repo.items.first()
        gift.forEach { (item, n) -> assertEquals(n, bag[item]) }
        // One gift per level, kept in the ledger so it is never paid twice.
        assertEquals(1, dao.countLedgerKey(com.islandsurvival.app.domain.LevelRewards.key(2)))
    }

    @Test
    fun `paid purchases are counted once each for the first-purchase discount`() = runBlocking {
        assertEquals(0, repo.paidPurchases())
        repo.grantDiamonds(60, "mock-diamonds_60-a", t0.wallMs)
        assertEquals(1, repo.paidPurchases())
        // A bundle writes several ledger rows under one purchase token; it is still one purchase.
        repo.grantBundle(com.islandsurvival.app.domain.BundleShop.BUNDLES.first { b -> b.diamonds > 0 }, "mock-bundle-b", t0.wallMs)
        assertEquals(2, repo.paidPurchases())
        repo.grantDiamonds(60, "mock-diamonds_60-a", t0.wallMs) // the same token again: not a new purchase
        assertEquals(2, repo.paidPurchases())
    }

    @Test
    fun `the monthly pass fills from quests and weekly goals and pays each tier once`() = runBlocking {
        val month = com.islandsurvival.app.domain.MonthlyPass.season(today)
        val hour = 3_600_000L
        val morning = java.time.LocalDateTime.of(2026, 11, 3, 9, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        repeat(3) { completeSession(45, morning + it * 2 * hour) }

        // Focus adds points as it settles: 135 minutes → 27 steps of 5 → 81.
        assertEquals(81, repo.focusPassToday(today))
        assertEquals(81, repo.passPoints(month))
        // Daily quests add points.
        val done = DailyQuests.forDate(today).filter { DailyQuests.progress(it, repo.dayDigest(today)).done }
        assertTrue(done.isNotEmpty())
        done.forEach { repo.claimQuest(it, today, morning + 8 * hour) }
        assertEquals(81 + done.size * com.islandsurvival.app.domain.MonthlyPass.QUEST_POINTS, repo.passPoints(month))

        // This week (from Monday 11/2) asks for three 45-minute sessions, among others.
        val goal = com.islandsurvival.app.domain.WeeklyGoal.LONG
        assertTrue(goal in com.islandsurvival.app.domain.WeeklyGoals.forWeek(java.time.LocalDate.of(2026, 11, 2)))
        val before = repo.passPoints(month)
        assertFalse(repo.claimWeeklyGoal(com.islandsurvival.app.domain.WeeklyGoal.MINUTES, today, morning + 9 * hour)) // not this week's
        assertTrue(repo.claimWeeklyGoal(goal, today, morning + 9 * hour))
        assertFalse(repo.claimWeeklyGoal(goal, today, morning + 9 * hour)) // once a week
        assertEquals(before + com.islandsurvival.app.domain.WeeklyGoals.POINTS, repo.passPoints(month))
        assertEquals(setOf(goal.name), repo.weeklyClaimed(today))

        // Top up to tier 3 and claim.
        db.dao().insertLedger(LedgerEntity(currency = "PASS", delta = 3 * com.islandsurvival.app.domain.MonthlyPass.POINTS_PER_TIER - repo.passPoints(month), reason = "TEST", sessionId = null,
            idempotencyKey = "pass-pt:$month:test", createdAtMs = morning))
        assertEquals(3, com.islandsurvival.app.domain.MonthlyPass.tier(repo.passPoints(month)))
        assertNull(repo.claimPassTier(month, 4, false, morning)) // not reached
        val coins = repo.player.first().coins
        val gift = repo.claimPassTier(month, 1, false, morning)!!
        assertEquals(coins + gift.coins, repo.player.first().coins)
        // The ledger records the real amounts (the admin save check reads them).
        assertEquals(1, db.dao().countLedgerKey("pass-free:$month:1:c"))
        assertNull(repo.claimPassTier(month, 1, false, morning)) // once
        assertNull(repo.claimPassTier(month, 1, true, morning)) // 豪華版 not owned

        // Buying 豪華版 opens the second track for the tiers already reached.
        assertFalse(repo.passPremium(month))
        val paid = repo.paidPurchases()
        assertTrue(repo.grantPassPremium(month, "tok-pass", morning))
        assertTrue(repo.passPremium(month))
        assertEquals(paid + 1, repo.paidPurchases()) // counts toward the first-purchase discounts
        assertFalse(repo.grantPassPremium(month, "tok-pass-2", morning)) // once a month
        assertEquals(5, repo.claimAllPass(month, morning).size) // free 2–3, 豪華 1–3
        assertEquals(setOf(1, 2, 3), repo.passClaimed(month, true))
        assertTrue(repo.claimAllPass(month, morning).isEmpty())

        // Further tiers bring XP (with its level-up gifts), buildings and permanent bonuses.
        db.dao().insertLedger(LedgerEntity(currency = "PASS", delta = 15 * com.islandsurvival.app.domain.MonthlyPass.POINTS_PER_TIER - repo.passPoints(month), reason = "TEST", sessionId = null,
            idempotencyKey = "pass-pt:$month:test2", createdAtMs = morning))
        val p0 = repo.player.first()
        val bag = repo.inventory.first().values.sum()
        val gifts = repo.claimAllPass(month, morning)
        val all = gifts.reduce { a, b -> a + b }
        val p1 = repo.player.first()
        assertEquals(3, all.maxHp) // free tier 10 +1, 豪華 tier 10 +2
        assertEquals(10, all.hungerCap) // 豪華 tier 15
        // Plus what the levels reached with the pass's XP give.
        val levels = com.islandsurvival.app.domain.LevelRewards.reached(p0.xp, p1.xp)
        assertEquals(p0.maxHpBonus + 3 + levels.sumOf { com.islandsurvival.app.domain.LevelRewards.maxHp(it) }, p1.maxHpBonus)
        assertEquals(p0.hungerCapBonus + 10 + levels.sumOf { com.islandsurvival.app.domain.LevelRewards.hungerCap(it) }, p1.hungerCapBonus)
        assertTrue(p1.xp >= p0.xp + all.xp)
        assertEquals(3, all.buildings.size) // 豪華 tier 15, plus November’s 落葉堆
        assertEquals(bag + all.buildings.size, repo.inventory.first().values.sum())
        // Next month starts over.
        assertEquals(0, repo.passPoints(month.plusMonths(1)))
        assertFalse(repo.passPremium(month.plusMonths(1)))
    }

    @Test
    fun `a special pass earns by its own rules next to the monthly one, with its own deluxe`() = runBlocking {
        val month = com.islandsurvival.app.domain.MonthlyPass.season(today)
        val local = java.time.ZoneId.systemDefault()
        val morning = java.time.LocalDateTime.of(2026, 11, 3, 9, 0).atZone(local).toInstant().toEpochMilli()
        val day = 86_400_000L
        try {
            com.islandsurvival.app.domain.PassSeasons.server = listOf(
                com.islandsurvival.app.domain.PassSeason(
                    key = "sp-anniv", special = true, titleZh = "一週年慶", titleEn = "Anniversary",
                    startMs = morning - day, endMs = morning + 5 * day, tiers = 2, pointsPerTier = 50,
                    free = listOf(com.islandsurvival.app.domain.PassGift(coins = 7), com.islandsurvival.app.domain.PassGift(items = listOf(ShopItem.POTION_SMALL to 2))),
                    premium = listOf(com.islandsurvival.app.domain.PassGift(diamonds = 9), com.islandsurvival.app.domain.PassGift(buildings = listOf(BuildingType.BENCH))),
                    rules = listOf(
                        com.islandsurvival.app.domain.PassRule("f", com.islandsurvival.app.domain.PassRuleKind.FOCUS_RATE, minutes = 10, points = 10),
                        com.islandsurvival.app.domain.PassRule("long", com.islandsurvival.app.domain.PassRuleKind.SESSION_BONUS, minutes = 45, points = 20),
                        com.islandsurvival.app.domain.PassRule("open", com.islandsurvival.app.domain.PassRuleKind.DAILY_OPEN, points = 3),
                    ),
                ),
            )
            completeSession(45, morning)
            // Monthly: 27 by the built-in rule; special: 40 (every 10 min) + 20 (45-minute session).
            assertEquals(27, repo.passPoints(month))
            assertEquals(60, repo.passPoints("sp-anniv"))
            assertEquals(3, repo.awardDailyOpen(morning + 3_600_000L))
            assertEquals(0, repo.awardDailyOpen(morning + 7_200_000L)) // once a day
            assertEquals(63, repo.passPoints("sp-anniv"))
            assertEquals(27, repo.passPoints(month)) // the monthly pass has no open rule

            assertNull(repo.claimPassTier("sp-anniv", 2, false, morning)) // tier 1 of 2
            val coins = repo.player.first().coins
            assertEquals(7, repo.claimPassTier("sp-anniv", 1, false, morning)!!.coins)
            assertEquals(coins + 7, repo.player.first().coins)
            assertEquals(1, db.dao().countLedgerKey("pass-free:sp-anniv:1:c"))
            // Membership deluxe is for the monthly pass only; the special one is bought on its own.
            repo.markMemberPass(month, morning)
            assertTrue(repo.passPremium(month))
            assertFalse(repo.passPremium("sp-anniv"))
            assertNull(repo.claimPassTier("sp-anniv", 1, true, morning))
            assertTrue(repo.grantPassPremium("sp-anniv", "tok-sp", morning))
            assertFalse(repo.grantPassPremium("sp-anniv", "tok-sp2", morning))
            assertEquals(9, repo.claimAllPass("sp-anniv", morning).single().diamonds)
            db.dao().insertLedger(LedgerEntity(currency = "PASS", delta = 100, reason = "TEST", sessionId = null,
                idempotencyKey = "pass-pt:sp-anniv:test", createdAtMs = morning))
            val bag = repo.inventory.first().values.sum()
            assertEquals(2, repo.claimAllPass("sp-anniv", morning).size)
            assertEquals(bag + 1, repo.inventory.first().values.sum()) // the bench (potions go to the item bag)
            assertNull(repo.claimPassTier("sp-anniv", 3, false, morning)) // only 2 tiers
        } finally {
            com.islandsurvival.app.domain.PassSeasons.server = emptyList()
        }
    }

    @Test
    fun `the membership includes the premium pass`() = runBlocking {
        val month = com.islandsurvival.app.domain.MonthlyPass.season(java.time.Instant.ofEpochMilli(t0.wallMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate())
        assertFalse(repo.passPremium(month))
        repo.subscribe("tok-member", t0.wallMs)
        assertTrue(repo.passPremium(month))
    }

    @Test
    fun `free mode never writes its free membership into the real row, however long a save takes`() = runBlocking {
        val real = repo.player.first()
        assertFalse(real.subscribed(System.currentTimeMillis()))
        repo.free = true
        // Each grant reads the player and saves it; the clock moves on in between. Before 1.0.15
        // the free card's end (read time + 30 days) had to match to the millisecond, so a save
        // that straddled a tick wrote the free card into the real row (flaky on slow CI).
        repeat(300) { assertTrue(repo.grantCoins(1, "tok-tick-$it", t0.wallMs)) }
        repo.free = false
        val after = repo.player.first()
        assertEquals(real.coins + 300, after.coins)
        assertFalse(after.subscribed(System.currentTimeMillis()))
    }

    @Test
    fun `free mode reads plenty but leaves the real numbers, and admin or glory accounts get the premium pass`() = runBlocking {
        val real = repo.player.first()
        val realPotions = repo.items.first()[ShopItem.POTION_SMALL] ?: 0
        repo.free = true
        val p = repo.player.first()
        assertEquals(real.coins + com.islandsurvival.app.domain.AdminRules.AMOUNT, p.coins)
        assertEquals(real.diamonds + com.islandsurvival.app.domain.AdminRules.AMOUNT, p.diamonds)
        assertEquals(real.flags + com.islandsurvival.app.domain.AdminRules.AMOUNT, p.flags)
        assertEquals(com.islandsurvival.app.domain.StreakRules.MAX_TICKETS, p.streak.restTickets)
        assertEquals(realPotions + com.islandsurvival.app.domain.AdminRules.ITEMS, repo.items.first()[ShopItem.POTION_SMALL])
        assertTrue(p.subscribed(System.currentTimeMillis() + 29L * 86_400_000L))
        // Buying and using things takes nothing from the real island.
        assertEquals(com.islandsurvival.app.domain.ItemCheck.OK, repo.buyItem(ShopItem.POTION_SMALL, t0.wallMs, 3))
        // Gains still count.
        assertTrue(repo.grantCoins(40, "tok-free", t0.wallMs))
        repo.free = false
        val after = repo.player.first()
        assertEquals(real.coins + 40, after.coins)
        assertEquals(real.diamonds, after.diamonds)
        assertEquals(real.flags, after.flags)
        assertEquals(real.streak.restTickets, after.streak.restTickets)
        assertEquals(realPotions + 3, repo.items.first()[ShopItem.POTION_SMALL] ?: 0) // bought ones are kept
        assertEquals(real.subscribed(System.currentTimeMillis()), after.subscribed(System.currentTimeMillis()))
        // Balances an older version topped up come back from the noted snapshot.
        val before = com.islandsurvival.app.domain.UnlimitedSnapshot(1, 2, 3, 1, emptyMap(), memberUntilMs = 0)
        assertEquals(before, com.islandsurvival.app.domain.UnlimitedSnapshot.decode(before.encode()))
        assertEquals(-1L, com.islandsurvival.app.domain.UnlimitedSnapshot.decode("1|2|3|1|")!!.memberUntilMs) // 1.0.7 and before
        repo.restoreUnlimited(before)
        assertFalse(repo.player.first().subscribed(System.currentTimeMillis()))

        val month = com.islandsurvival.app.domain.MonthlyPass.season(today)
        assertFalse(repo.passPremium(month))
        repo.markRolePass(month, t0.wallMs)
        assertTrue(repo.passPremium(month))
        assertFalse(repo.passPremium(month.plusMonths(1)))
    }

    @Test
    fun `the admin auto-fill of 0473 is taken back once, leaving real progress`() = runBlocking {
        val month = com.islandsurvival.app.domain.MonthlyPass.season(today)
        // While that month's pass can still be claimed (1.0.0: 7 days after it ends, no later).
        val inSeason = today.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val dao = db.dao()
        val start = repo.player.first()
        // Real progress: 250 points from quests, tiers 1 and 2 claimed on the free track.
        dao.insertLedger(LedgerEntity(currency = "PASS", delta = 250, reason = "TEST", sessionId = null,
            idempotencyKey = "pass-pt:$month:quest:test", createdAtMs = inSeason))
        repo.claimPassTier(month, 1, false, inSeason)
        repo.claimPassTier(month, 2, false, inSeason)
        // What 0.47.3 did on top: points to tier 50 and every tier claimed.
        dao.insertLedger(LedgerEntity(currency = "PASS", delta = 4_750, reason = "PASS_POINTS", sessionId = null,
            idempotencyKey = "pass-pt:$month:admin:1", createdAtMs = inSeason))
        repo.markRolePass(month, inSeason)
        repo.claimAllPass(month, inSeason)
        val filled = repo.player.first()
        assertTrue(filled.maxHpBonus > 0 && filled.hungerCapBonus > 0)

        assertTrue(repo.undoAdminFill())
        assertEquals(250, repo.passPoints(month)) // the quests' points stay
        assertTrue(repo.passClaimed(month, false).isEmpty())
        assertTrue(repo.passClaimed(month, true).isEmpty())
        assertTrue(repo.passPremium(month)) // 豪華版 stays on
        val after = repo.player.first()
        // The pass's bonuses go; the levels' own (reached with the pass's XP) stay.
        val levels = com.islandsurvival.app.domain.LevelRewards.reached(start.xp, after.xp)
        assertEquals(levels.sumOf { com.islandsurvival.app.domain.LevelRewards.maxHp(it) }, after.maxHpBonus)
        assertEquals(levels.sumOf { com.islandsurvival.app.domain.LevelRewards.hungerCap(it) }, after.hungerCapBonus)
        assertTrue(after.hp <= after.maxHp())
        assertFalse(repo.undoAdminFill()) // only once
        // Tier 2 can be claimed again from the real points.
        assertNotNull(repo.claimPassTier(month, 2, true, inSeason))
    }

    @Test
    fun `animals are bought straight onto the island and come and go through the bag`() = runBlocking {
        val duck = BuildingType.entries.filter { it.isAnimal }.minBy { it.unlockLevel }
        repo.setLevel(duck.unlockLevel)
        giveCoins(10_000)
        val before = db.dao().buildings().count { it.type == duck.name }
        val r = repo.buyAnimal(duck, t0.wallMs, quantity = 2, random = kotlin.random.Random(1))
        assertEquals(PlaceCheck.OK, r.check)
        assertEquals(2, r.placed)
        assertEquals(before + 2, db.dao().buildings().count { it.type == duck.name })
        assertEquals(0, repo.inventory.first()[duck] ?: 0) // nothing waits in the bag
        // − calls one back into the bag, + lets it out again.
        assertEquals(PlaceCheck.OK, repo.recallAnimal(duck))
        assertEquals(before + 1, db.dao().buildings().count { it.type == duck.name })
        assertEquals(1, repo.inventory.first()[duck])
        assertEquals(PlaceCheck.OK, repo.releaseAnimal(duck, t0.wallMs))
        assertEquals(before + 2, db.dao().buildings().count { it.type == duck.name })
        assertEquals(PlaceCheck.NOT_IN_COLLECTION, repo.releaseAnimal(duck, t0.wallMs)) // the bag is empty
        // Each one stands on its own free tile of the island.
        val owned = db.dao().tiles().filter { it.owned }.map { com.islandsurvival.app.domain.Tile(it.x, it.y) }.toSet()
        val ducks = db.dao().buildings().filter { it.type == duck.name }
        assertTrue(ducks.all { com.islandsurvival.app.domain.Tile(it.x, it.y) in owned })
        assertEquals(ducks.size, ducks.map { it.x to it.y }.toSet().size)
        // They count for the animal achievements.
        assertEquals(ducks.size, repo.achievementStats().animals)
    }

    @Test
    fun `the three test codes - half-price shop, 100 diamonds, coins x1_5 with flags and fertilizers`() = runBlocking {
        giveCoins(1_000)
        // test1: half price for 24 hours, buildings and items.
        assertTrue(repo.grantCodeReward(com.islandsurvival.app.domain.CodeReward("TEST1", shopSaleHours = 24), t0.wallMs))
        assertTrue(repo.player.first().onSale(t0.wallMs + 23 * 3_600_000L))
        assertFalse(repo.player.first().onSale(t0.wallMs + 25 * 3_600_000L))
        assertEquals(com.islandsurvival.app.domain.ItemCheck.OK, repo.buyItem(ShopItem.POTION_SMALL, t0.wallMs))
        assertEquals(1_000 - 30, repo.player.first().coins) // 60 → 30
        assertEquals(PlaceCheck.OK, repo.buyBuilding(BuildingType.PALM, t0.wallMs))
        assertEquals(1_000 - 30 - (BuildingType.PALM.cost + 1) / 2, repo.player.first().coins)
        // test2: 100 diamonds.
        val d = repo.player.first().diamonds
        assertTrue(repo.grantCodeReward(com.islandsurvival.app.domain.CodeReward("TEST2", diamonds = 100), t0.wallMs))
        assertEquals(d + 100, repo.player.first().diamonds)
        // test3: the coins the player has now ×1.5, 5 flags, one of each fertilizer.
        giveCoins(400)
        val flags = repo.player.first().flags
        val r = com.islandsurvival.app.domain.CodeReward(
            "TEST3", flags = 5, coinMultiplier = 1.5,
            items = listOf(ShopItem.FERTILIZER_SMALL to 1, ShopItem.FERTILIZER_MEDIUM to 1, ShopItem.FERTILIZER_LARGE to 1),
        )
        assertTrue(repo.grantCodeReward(r, t0.wallMs))
        assertEquals(600, repo.player.first().coins)
        assertEquals(flags + 5, repo.player.first().flags)
        listOf(ShopItem.FERTILIZER_SMALL, ShopItem.FERTILIZER_MEDIUM, ShopItem.FERTILIZER_LARGE).forEach { assertEquals(1, repo.items.first()[it]) }
        // Once each on this save.
        assertFalse(repo.grantCodeReward(r, t0.wallMs))
        assertEquals(600, repo.player.first().coins)
    }

    // ---- 競賽版 0.80.0: the day's event, hearts, helping a neighbour build ----------

    // ---- 競賽版 0.80.2: the daily login wheel ------------------------------------------

    /** A "random" that always lands on [prize]. */
    private fun landOn(prize: com.islandsurvival.app.domain.WheelPrize) = object : kotlin.random.Random() {
        override fun nextBits(bitCount: Int) = 0
        override fun nextInt(until: Int): Int =
            com.islandsurvival.app.domain.WheelPrize.entries.takeWhile { it != prize }.sumOf { it.weight }
    }

    @Test
    fun `the wheel spins once a day and pays what it lands on`() = runBlocking {
        val before = repo.player.first()
        assertFalse(repo.wheelSpun(today))
        val (prize, coins) = repo.spinWheel(today, t0.wallMs, landOn(com.islandsurvival.app.domain.WheelPrize.COINS_M))!!
        assertEquals(com.islandsurvival.app.domain.WheelPrize.COINS_M, prize)
        assertEquals(60, coins)
        assertEquals(before.coins + 60, repo.player.first().coins)
        assertTrue(repo.wheelSpun(today))
        // Not twice the same day, whatever it would land on.
        assertNull(repo.spinWheel(today, t0.wallMs, landOn(com.islandsurvival.app.domain.WheelPrize.DIAMONDS_L)))
        assertEquals(before.diamonds, repo.player.first().diamonds)
        // The next day it spins again.
        assertFalse(repo.wheelSpun(today.plusDays(1)))
        repo.spinWheel(today.plusDays(1), t0.wallMs, landOn(com.islandsurvival.app.domain.WheelPrize.DIAMONDS_L))
        assertEquals(before.diamonds + 15, repo.player.first().diamonds)
    }

    @Test
    fun `a spin noted from the account stops the wheel here without paying`() = runBlocking {
        val before = repo.player.first()
        repo.markWheelSpun(today, t0.wallMs)
        assertTrue(repo.wheelSpun(today))
        assertNull(repo.spinWheel(today, t0.wallMs, drawn = com.islandsurvival.app.domain.WheelPrize.DIAMONDS_L))
        assertEquals(before.diamonds, repo.player.first().diamonds)
        assertEquals(before.coins, repo.player.first().coins)
    }

    @Test
    fun `focusing together pays once per friend and day`() = runBlocking {
        val before = repo.player.first()
        val r = repo.grantCofocus("u1", today, t0.wallMs)!!
        assertEquals(before.coins + r.coins, repo.player.first().coins)
        assertEquals(before.diamonds + 1, repo.player.first().diamonds)
        assertNull(repo.grantCofocus("u1", today, t0.wallMs))
        assertNotNull(repo.grantCofocus("u2", today, t0.wallMs))
        assertNotNull(repo.grantCofocus("u1", today.plusDays(1), t0.wallMs))
    }

    @Test
    fun `tutorial chapter gifts are paid once a save`() = runBlocking {
        val before = repo.player.first()
        assertTrue(repo.grantTutorialChapter(1, com.islandsurvival.app.domain.EventReward(coins = 80), t0.wallMs))
        assertFalse(repo.grantTutorialChapter(1, com.islandsurvival.app.domain.EventReward(coins = 80), t0.wallMs))
        assertEquals(before.coins + 80, repo.player.first().coins)
    }

    @Test
    fun `wheel flags go to the player and items into the bag`() = runBlocking {
        val flags = repo.player.first().flags
        repo.spinWheel(today, t0.wallMs, landOn(com.islandsurvival.app.domain.WheelPrize.FLAG))
        assertEquals(flags + 1, repo.player.first().flags)
        // 0.81.4: the food slice gives the best food the level has opened (a small potion at Lv1).
        val level = com.islandsurvival.app.domain.Progression.levelFor(repo.player.first().xp)
        val day = today.plusDays(1)
        val food = com.islandsurvival.app.domain.WheelPrize.FOOD.item(level, day)!!
        assertTrue(food.unlockLevel <= level)
        val before = db.dao().inventory(food.key)?.count ?: 0
        repo.spinWheel(day, t0.wallMs, landOn(com.islandsurvival.app.domain.WheelPrize.FOOD))
        assertEquals(before + 1, db.dao().inventory(food.key)?.count)
    }

    @Test
    fun `the monday mine is one stopwatch run a monday that pays diamonds`() = runBlocking {
        val monday = LocalDate.of(2026, 11, 2)
        val run = com.islandsurvival.app.domain.FocusEngine.start(com.islandsurvival.app.domain.MineRules.MAX_MINUTES, t0)
        assertNull(repo.startMine(run, monday.plusDays(1))) // not a Monday
        val id = repo.startMine(run, monday)!!
        assertNull(repo.startMine(run, monday)) // one try a Monday
        assertTrue(repo.player.first().mineTried(monday))
        // Stopped after 32 minutes: 6 diamonds.
        val stopped = com.islandsurvival.app.domain.FocusEngine.finish(
            run.copy(id = id), com.islandsurvival.app.domain.TimeReading(t0.wallMs + 32 * 60_000L, t0.elapsedMs + 32 * 60_000L, t0.bootCount),
        )
        repo.saveSession(stopped)
        val before = repo.player.first().diamonds
        repo.settle(id, emptyList(), true, monday, t0.wallMs + 32 * 60_000L)
        assertEquals(before + 6, repo.player.first().diamonds)
        assertEquals(32, repo.player.first().mineMinutes)
        // Next Monday it opens again.
        assertNotNull(repo.startMine(com.islandsurvival.app.domain.FocusEngine.start(com.islandsurvival.app.domain.MineRules.MAX_MINUTES, t0), monday.plusDays(7)))
    }

    @Test
    fun `a feedback thank-you pays once`() = runBlocking {
        val before = repo.player.first()
        assertTrue(repo.grantFeedbackThanks(4, 100, 10, t0.wallMs))
        assertFalse(repo.grantFeedbackThanks(4, 100, 10, t0.wallMs))
        assertEquals(before.coins + 100, repo.player.first().coins)
        assertEquals(before.diamonds + 10, repo.player.first().diamonds)
    }

    @Test
    fun `a friendship level gift pays once per friend and level`() = runBlocking {
        val before = repo.player.first()
        assertTrue(repo.grantBondReward("friend-a", 5, t0.wallMs))
        assertFalse(repo.grantBondReward("friend-a", 5, t0.wallMs))
        // The same level with another friend is its own gift.
        assertTrue(repo.grantBondReward("friend-b", 5, t0.wallMs))
        val lv5 = com.islandsurvival.app.domain.BondRules.reward(5)
        assertEquals(before.coins + 2 * lv5.coins, repo.player.first().coins)
        assertEquals(2, repo.inventory.first()[BuildingType.FRIEND_BENCH])
        assertEquals(2, db.dao().inventory(com.islandsurvival.app.domain.ShopItem.COIN_MAGNET.key)?.count) // its items too
        assertTrue(repo.grantBondReward("friend-a", 10, t0.wallMs))
        assertEquals(before.diamonds + com.islandsurvival.app.domain.BondRules.reward(10).diamonds, repo.player.first().diamonds)
        assertEquals(1, repo.inventory.first()[BuildingType.FRIEND_TREE])
    }

    @Test
    fun `a session keeps its subcategory`() = runBlocking {
        val id = repo.insertSession(com.islandsurvival.app.domain.FocusEngine.start(25, t0), com.islandsurvival.app.domain.FocusLabel(com.islandsurvival.app.domain.FocusTag.STUDY, "數學"))
        assertEquals("STUDY/數學", db.dao().session(id)?.tag)
    }

    @Test
    fun `each of the day's island events pays once`() = runBlocking {
        val slots = com.islandsurvival.app.domain.EventSchedule.slots(today)
        val before = repo.player.first()
        assertTrue(repo.eventsPlayed(today).isEmpty())
        val (e, got) = repo.claimIslandEvent(today, t0.wallMs, slot = 0, score = 1)!!
        assertEquals(slots[0].event, e)
        assertEquals(e.reward(today, 1), got) // Lv1: no scaling
        assertNull(repo.claimIslandEvent(today, t0.wallMs, slot = 0, score = 2))
        assertEquals(setOf(0), repo.eventsPlayed(today))
        val after = repo.player.first()
        assertEquals(before.coins + got.coins, after.coins)
        assertEquals(before.diamonds + got.diamonds, after.diamonds)
        // The others are separate, and the next day starts over.
        assertNotNull(repo.claimIslandEvent(today, t0.wallMs, slot = 1))
        assertEquals(setOf(0, 1), repo.eventsPlayed(today))
        assertNull(repo.claimIslandEvent(today, t0.wallMs, slot = 9)) // no such event
        assertTrue(repo.eventsPlayed(today.plusDays(1)).isEmpty())
    }

    @Test
    fun `hearts come from requests done and pay once each`() = runBlocking {
        val who = com.islandsurvival.app.domain.Islander.FISHER
        assertNull(repo.claimAffection(who, 1, t0.wallMs))
        repeat(3) { d ->
            db.dao().insertLedger(LedgerEntity(currency = "COINS", delta = 0, reason = "TEST", sessionId = null,
                idempotencyKey = com.islandsurvival.app.domain.Islander.key(who, today.plusDays(d.toLong())), createdAtMs = t0.wallMs))
        }
        // The flag key of a request isn't another request.
        db.dao().insertLedger(LedgerEntity(currency = "FLAG", delta = 0, reason = "TEST", sessionId = null,
            idempotencyKey = com.islandsurvival.app.domain.Islander.key(who, today) + ":flag", createdAtMs = t0.wallMs))
        assertEquals(3, repo.islanderRequestsDone()[who])
        assertEquals(0, repo.islanderRequestsDone()[com.islandsurvival.app.domain.Islander.BAKER])
        val coins = repo.player.first().coins
        assertEquals(com.islandsurvival.app.domain.Affection.coins(1), repo.claimAffection(who, 1, t0.wallMs))
        assertNull(repo.claimAffection(who, 1, t0.wallMs))
        assertNull(repo.claimAffection(who, 2, t0.wallMs))
        assertEquals(coins + com.islandsurvival.app.domain.Affection.coins(1), repo.player.first().coins)
    }

    @Test
    fun `helping a neighbour takes from the bag, can be put back, and thanks three times a day`() = runBlocking {
        giveCoins(1_000)
        assertEquals(PlaceCheck.OK, repo.buyBuilding(BuildingType.PALM, t0.wallMs, quantity = 5))
        assertTrue(repo.takeFromBag(BuildingType.PALM, t0.wallMs))
        assertEquals(4, repo.inventory.first()[BuildingType.PALM])
        repo.returnToBag(BuildingType.PALM)
        assertEquals(5, repo.inventory.first()[BuildingType.PALM])
        assertFalse(repo.takeFromBag(BuildingType.ROCK, t0.wallMs))
        val coins = repo.player.first().coins
        val thanks = (0 until 4).map { repo.helpReward(today, BuildingType.PALM, t0.wallMs) }
        assertEquals(listOf(10, 10, 10, 0), thanks)
        assertEquals(coins + 30, repo.player.first().coins)
        // 阿潮 takes three a day too.
        repeat(3) { assertTrue(repo.useNpcHelp(today, t0.wallMs)) }
        assertFalse(repo.useNpcHelp(today, t0.wallMs))
        assertEquals(3, repo.npcHelpsToday(today))
        repo.noteNeighborVisit(t0.wallMs)
        repo.noteNeighborVisit(t0.wallMs)
        assertTrue(com.islandsurvival.app.domain.NewbieTask.MEET_NEIGHBOR in repo.newbieProgress().done)
    }

    @Test
    fun `undoing a help gives the building back and pays back the thank-you`() = runBlocking {
        giveCoins(1_000)
        assertEquals(PlaceCheck.OK, repo.buyBuilding(BuildingType.PALM, t0.wallMs, quantity = 3))
        val coins = repo.player.first().coins
        assertTrue(repo.takeFromBag(BuildingType.PALM, t0.wallMs))
        val thanks = repo.helpReward(today, BuildingType.PALM, t0.wallMs)
        assertTrue(repo.useNpcHelp(today, t0.wallMs))
        assertEquals(coins + thanks, repo.player.first().coins)

        assertTrue(repo.undoHelp(BuildingType.PALM, today, thanks, t0.wallMs))
        repo.undoNpcHelp(today)
        assertEquals(coins, repo.player.first().coins)
        assertEquals(3, repo.inventory.first()[BuildingType.PALM])
        assertEquals(0, repo.npcHelpsToday(today))
        // The thank-you slot is free again: three more a day, as before.
        assertEquals(listOf(10, 10, 10, 0), (0 until 4).map { repo.helpReward(today, BuildingType.PALM, t0.wallMs) })

        // Coins already spent: the thank-you can't be paid back, so nothing changes.
        giveCoins(5)
        assertFalse(repo.undoHelp(BuildingType.PALM, today, 10, t0.wallMs))
        assertEquals(3, repo.inventory.first()[BuildingType.PALM])
    }

    @Test
    fun `members buy a past pass building with diamonds, not during its month`() = runBlocking {
        val dao = db.dao()
        val zone = java.time.ZoneId.of("Asia/Taipei")
        fun at(y: Int, m: Int, d: Int) = java.time.LocalDate.of(y, m, d).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val feb = at(2027, 2, 3)
        val lion = BuildingType.PASS_NY_LION
        dao.updatePlayer(dao.player()!!.copy(diamonds = 500))
        assertEquals(PlaceCheck.MEMBERS_ONLY, repo.buyLimited(lion, feb, zone))
        dao.updatePlayer(dao.player()!!.copy(subscriptionUntilMs = feb + 86_400_000L * 10))
        assertEquals(PlaceCheck.PASS_SEASON, repo.buyLimited(lion, at(2027, 1, 20), zone)) // in January's pass
        assertEquals(PlaceCheck.NOT_PURCHASABLE, repo.buyLimited(BuildingType.CAMPFIRE, feb, zone))
        assertEquals(PlaceCheck.OK, repo.buyLimited(lion, feb, zone))
        assertEquals(340, repo.player.first().diamonds)
        assertEquals(1, repo.inventory.first()[lion])
        assertEquals(1, dao.countReasonSince("BUY_PASS_NY_LION", 0))
        dao.updatePlayer(dao.player()!!.copy(diamonds = 100))
        assertEquals(PlaceCheck.NOT_ENOUGH_DIAMONDS, repo.buyLimited(lion, feb, zone))
    }
}
