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
        assertEquals("wheel:2026-11-12", DailyWheel.key(java.time.LocalDate.of(2026, 11, 12)))
    }

    @Test
    fun `item slices give only what the level has opened in the shop`() {
        val day = java.time.LocalDate.of(2026, 11, 13)
        // Food: the best food opened so far (a small potion before any food opens at Lv2).
        assertEquals(ShopItem.POTION_SMALL, WheelPrize.FOOD.item(1, day))
        assertEquals(ShopItem.RICEBALL, WheelPrize.FOOD.item(2, day))
        assertEquals(ShopItem.BENTO, WheelPrize.FOOD.item(8, day))
        assertEquals(ShopItem.CAKE, WheelPrize.FOOD.item(40, day))
        assertEquals("堆肥 ×1", WheelPrize.FOOD.label(2, day))
        // Item: a useful item opened at the level, a different one as the days go by.
        for (level in 1..40) {
            val seen = (0L until 60L).map { WheelPrize.ITEM.item(level, day.plusDays(it))!! }
            assertTrue(seen.all { it.unlockLevel <= level })
            assertTrue(seen.none { it.kind == ItemKind.FOOD || it.kind == ItemKind.FLAG || it.kind == ItemKind.REST || it.kind == ItemKind.VACATION })
            val open = ShopItem.entries.count { it.unlockLevel <= level && it.kind !in setOf(ItemKind.FOOD, ItemKind.FLAG, ItemKind.REST, ItemKind.VACATION) }
            assertEquals("Lv$level", open, seen.toSet().size)
            assertEquals(seen[0], WheelPrize.ITEM.item(level, day)) // the same all day
        }
        assertEquals(ShopItem.POTION_SMALL, WheelPrize.ITEM.item(1, day))
        // Coins, diamonds and flags are as they were.
        assertEquals(listOf(30, 60, 150), WheelPrize.entries.filter { it.coins > 0 }.map { it.coins })
        assertEquals(listOf(3, 15), WheelPrize.entries.filter { it.diamonds > 0 }.map { it.diamonds })
        assertTrue(WheelPrize.entries.filter { it.coins > 0 || it.diamonds > 0 || it.flags > 0 }.all { it.item(30, day) == null })
    }
}
