package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SealBonusTest {
    private val h = 3_600_000L

    @Test
    fun heavyAppsAreTheTopOfTheWeekOverAnHour() {
        val usage = mapOf("yt" to 9 * h, "ig" to 5 * h, "line" to 2 * h, "x" to h, "fb" to 3 * h, "tt" to 4 * h, "rare" to 10 * 60_000L)
        assertEquals(listOf("yt", "ig", "tt", "fb", "line"), SealBonus.heavyApps(usage))
    }

    @Test
    fun onlyAppsReallyUsedCountTwoPercentEachUpToTenAllHeavyIsTwenty() {
        val heavy = listOf("yt", "ig")
        val used = setOf("yt", "ig", "a", "b") + (1..9).map { "app$it" }
        assertEquals(0, SealBonus.boost(emptySet(), heavy, used).percent)
        assertEquals(4, SealBonus.boost(setOf("a", "b"), heavy, used).percent)
        // Apps nobody opens give nothing.
        assertEquals(0, SealBonus.boost(setOf("never1", "never2", "never3"), heavy, used).percent)
        assertEquals(2, SealBonus.boost(setOf("a", "never1"), heavy, used).percent)
        assertEquals(10, SealBonus.boost((1..9).map { "app$it" }.toSet(), heavy, used).percent)
        assertEquals(6, SealBonus.boost(setOf("yt", "a", "b"), heavy, used).percent)
        val all = SealBonus.boost(setOf("yt", "ig"), heavy, used)
        assertEquals(20, all.percent)
        assertTrue(all.allHeavy)
        assertEquals(listOf("ig"), SealBonus.missing(setOf("yt"), heavy))
        assertEquals(setOf("yt"), SealBonus.usedApps(mapOf("yt" to h, "short" to 10 * 60_000L)))
        // Without usage access nothing is known: no bonus (it couldn't be checked anyway).
        assertTrue(SealBonus.boost(setOf("yt"), emptyList(), emptySet()).none)
        assertEquals(all, SealBoost.decode(all.encode()))
    }

    @Test
    fun paidOnlyWhenNoSealedAppWasUsed() {
        val start = 1_800_000_000_000L
        val session = FocusSession(id = 1, targetMinutes = 30, wallStartMs = start, elapsedStartMs = 0, bootCount = 1,
            status = FocusStatus.COMPLETED, activeMsAtEnd = 30 * 60_000L, endWallMs = start + 30 * 60_000L)
        fun run(seal: SealBoost, violations: List<Violation> = emptyList()) = Settlement.compute(
            session, violations, true, PlayerState.new(start - 86_400_000L), java.time.LocalDate.of(2027, 1, 15), start + 30 * 60_000L,
            emptyList(), emptyList(), kotlin.random.Random(1), zone = java.time.ZoneOffset.ofHours(13), seal = seal,
        )
        val plain = run(SealBoost())
        val sealed = run(SealBoost(20, true, 2))
        assertEquals(plain.xp * 120 / 100, sealed.xp)
        assertEquals(plain.coins * 120 / 100, sealed.coins)
        assertTrue(sealed.notes.any { "封印加成 +20%" in it })
        val cheat = run(SealBoost(20, true, 2), listOf(Violation("yt", start + 60_000L, start + 61_000L, Confidence.HIGH)))
        assertTrue(cheat.notes.any { "沒有封印加成" in it })
        // Counted for the 1.0.0 seal achievements only when the bonus was given.
        assertTrue(sealed.sealApplied && !cheat.sealApplied && !plain.sealApplied)
    }
}
