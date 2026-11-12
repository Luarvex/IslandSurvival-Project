package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WheelTest {
    @Test
    fun `the wheel stops on the prize it drew`() {
        for (p in WheelPrize.entries) {
            for (within in listOf(0f, 0.2f, 0.5f, 0.8f, 1f)) {
                for (turns in listOf(0, 1, 6)) {
                    assertEquals("$p $within $turns", p, DailyWheel.under(DailyWheel.stopAngle(p, turns, within)))
                }
            }
        }
        // Always several whole turns first.
        assertTrue(DailyWheel.stopAngle(WheelPrize.COINS_S) >= 6 * 360f)
    }

    @Test
    fun `prizes come up by their weights, the big ones rarely`() {
        val r = Random(42)
        val n = 100_000
        val counts = (0 until n).map { DailyWheel.spin(r) }.groupingBy { it }.eachCount()
        for (p in WheelPrize.entries) {
            val expected = p.weight.toDouble() / DailyWheel.total
            val got = (counts[p] ?: 0).toDouble() / n
            assertEquals(p.name, expected, got, 0.01)
        }
        assertEquals(100, DailyWheel.total)
        assertTrue(WheelPrize.DIAMONDS_L.weight < WheelPrize.DIAMONDS_S.weight)
    }

    @Test
    fun `slices name their prize, coins growing with the level`() {
        assertEquals("金幣 ×30", WheelPrize.COINS_S.label(1))
        assertTrue(LevelScale.coins(WheelPrize.COINS_S.coins, 50) > 30)
        assertEquals("鑽石 ×15", WheelPrize.DIAMONDS_L.label(1))
        assertEquals("開拓旗 ×1", WheelPrize.FLAG.label(1))
        assertEquals("飯糰 ×1", WheelPrize.RICEBALL.label(1))
        assertEquals("wheel:2026-11-12", DailyWheel.key(java.time.LocalDate.of(2026, 11, 12)))
    }
}
