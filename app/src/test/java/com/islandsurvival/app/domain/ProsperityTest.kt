package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

/** 島嶼繁榮度 (0.84.0): points, levels, bonuses, and what they do to a session. */
class ProsperityTest {
    @Test
    fun `a building is worth about the square root of its price`() {
        assertEquals(0, Prosperity.points(BuildingType.HUT))
        assertEquals(Prosperity.DRIFT_POINTS, Prosperity.points(BuildingType.SHELL))
        assertEquals(Prosperity.MILESTONE_POINTS, Prosperity.points(BuildingType.LIGHTHOUSE))
        assertEquals(Prosperity.MILESTONE_POINTS, Prosperity.points(BuildingType.FRIEND_TREE))
        // Every building is worth at least 1, and pricier ones never less.
        val sold = BuildingType.entries.filter { it.purchasable && it.diamondCost == 0 }.sortedBy { it.cost }
        assertTrue(sold.all { Prosperity.points(it) >= 1 })
        sold.zipWithNext().forEach { (a, b) -> assertTrue("$a $b", Prosperity.points(a) <= Prosperity.points(b)) }
        // The priciest is about 100.
        assertTrue(BuildingType.entries.all { Prosperity.points(it) <= 100 })
        // Diamonds count as 150 coins each.
        val diamond = BuildingType.entries.first { it.diamondCost > 0 }
        assertEquals(kotlin.math.round(kotlin.math.sqrt(diamond.diamondCost * 150.0) / 2).toInt(), Prosperity.points(diamond))
    }

    @Test
    fun `the score adds buildings and land`() {
        assertEquals(25 * Prosperity.LAND_POINTS, Prosperity.score(emptyList(), 25))
        assertEquals(Prosperity.DRIFT_POINTS * 2 + 9 * Prosperity.LAND_POINTS, Prosperity.score(listOf(BuildingType.SHELL, BuildingType.CRAB, BuildingType.HUT), 9))
    }

    @Test
    fun `levels and their bonuses`() {
        assertEquals(0, Prosperity.tier(0))
        assertEquals(0, Prosperity.tier(99))
        assertEquals(1, Prosperity.tier(100))
        assertEquals(7, Prosperity.tier(3_200))
        assertEquals(Prosperity.MAX_TIER, Prosperity.tier(1_000_000))
        assertEquals(300, Prosperity.nextAt(150))
        assertNull(Prosperity.nextAt(1_000_000))
        assertTrue(Prosperity.bonus(0).none)
        assertEquals(ProsperityBonus(coinPercent = 4, xpPercent = 4, healPercent = 0), Prosperity.bonus(2))
        assertEquals(ProsperityBonus(coinPercent = 6, xpPercent = 6, healPercent = 10), Prosperity.bonus(3))
        assertEquals(ProsperityBonus(coinPercent = 20, xpPercent = 20, healPercent = 30), Prosperity.bonus(Prosperity.MAX_TIER))
        assertEquals("金幣 +6%、經驗 +6%、專注回復 HP +10%", Prosperity.describe(Prosperity.bonus(3)))
        assertEquals("繁華城鎮", Prosperity.name(7))
    }

    private val today = LocalDate.of(2027, 1, 15)
    private val now = 1_800_000_000_000L
    private val player = PlayerState.new(now - 30L * 24 * 3_600_000).copy(lastDailyBonusDate = today, hunger = HungerState(), hp = 20)

    private fun settle(status: FocusStatus, bonus: ProsperityBonus, activeMin: Int = 25) = Settlement.compute(
        FocusSession(id = 7, targetMinutes = 25, status = status, wallStartMs = now - 25 * 60_000L, elapsedStartMs = 0, bootCount = 1, activeMsAtEnd = activeMin * 60_000L),
        emptyList(), true, player, today, now, emptyList(), IslandRules.allTiles(), Random(1),
        zone = java.time.ZoneOffset.ofHours(13), prosperity = bonus,
    )

    @Test
    fun `a prosperous island pays more for a finished session`() {
        val plain = settle(FocusStatus.COMPLETED, ProsperityBonus())
        val built = settle(FocusStatus.COMPLETED, Prosperity.bonus(Prosperity.MAX_TIER))
        assertEquals(plain.coins * 120 / 100, built.coins)
        assertEquals(plain.xp * 120 / 100, built.xp)
        assertTrue(built.hpDelta > plain.hpDelta)
        assertTrue(built.notes.any { it.startsWith("島嶼繁榮加成") })
        // Nothing for a session given up.
        val quit = settle(FocusStatus.ABANDONED, Prosperity.bonus(Prosperity.MAX_TIER), activeMin = 1)
        val quitPlain = settle(FocusStatus.ABANDONED, ProsperityBonus(), activeMin = 1)
        assertEquals(quitPlain.coins, quit.coins)
        assertEquals(quitPlain.xp, quit.xp)
        assertTrue(quit.notes.none { it.startsWith("島嶼繁榮加成") })
    }
}
