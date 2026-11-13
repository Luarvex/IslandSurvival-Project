package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StoreTest {
    @Test
    fun `potions and fertilizers come in three sizes unlocked by level`() {
        val heals = ShopItem.entries.filter { it.kind == ItemKind.HEAL }
        val ferts = ShopItem.entries.filter { it.kind == ItemKind.FERTILIZE }
        assertEquals(listOf(20, 50, 100), heals.map { it.power })
        assertEquals(listOf(3, 5, 7), ferts.map { it.areaSide })
        assertTrue(heals.zipWithNext().all { (a, b) -> a.unlockLevel < b.unlockLevel })
        assertTrue(ferts.zipWithNext().all { (a, b) -> a.unlockLevel < b.unlockLevel })
    }

    @Test
    fun `fertilizer restores the scorched tiles in its square`() {
        val damaged = (0..6).flatMap { x -> (0..6).map { y -> Tile(x, y) } }.toSet()
        assertEquals(9, ItemRules.fertilized(ShopItem.FERTILIZER_SMALL, Tile(3, 3), damaged).size)
        assertEquals(25, ItemRules.fertilized(ShopItem.FERTILIZER_MEDIUM, Tile(3, 3), damaged).size)
        assertEquals(49, ItemRules.fertilized(ShopItem.FERTILIZER_LARGE, Tile(3, 3), damaged).size)
        assertEquals(4, ItemRules.fertilized(ShopItem.FERTILIZER_SMALL, Tile(0, 0), damaged).size) // corner
    }

    @Test
    fun `buying checks level, coins and the ticket cap`() {
        assertEquals(ItemCheck.LOCKED, ItemRules.checkBuy(ShopItem.POTION_LARGE, 24, 9999, 0))
        assertEquals(ItemCheck.NOT_ENOUGH_COINS, ItemRules.checkBuy(ShopItem.POTION_SMALL, 1, 59, 0))
        assertEquals(ItemCheck.OK, ItemRules.checkBuy(ShopItem.POTION_SMALL, 1, 60, 0))
        assertEquals(ItemCheck.TICKETS_FULL, ItemRules.checkBuy(ShopItem.REST_TICKET, 1, 9999, 3))
        assertEquals(60, ItemRules.price(ShopItem.POTION_SMALL))
    }

    @Test
    fun `the mine is open on mondays only`() {
        assertTrue(MineRules.isOpen(LocalDate.of(2026, 11, 2)))
        assertFalse(MineRules.isOpen(LocalDate.of(2026, 11, 3)))
        assertEquals(LocalDate.of(2026, 11, 9), MineRules.nextMonday(LocalDate.of(2026, 11, 2)))
        // One diamond every 5 minutes, up to the longest session (180 minutes, 36 diamonds).
        assertEquals(0, MineRules.diamonds(4))
        assertEquals(1, MineRules.diamonds(5))
        assertEquals(9, MineRules.diamonds(47))
        assertEquals(36, MineRules.MAX_DIAMONDS)
        assertEquals(36, MineRules.diamonds(500))
        assertEquals(5 * 60_000L, MineRules.toNextMs(0))
        assertEquals(60_000L, MineRules.toNextMs(4 * 60_000L))
    }

    @Test
    fun `the shop shows the next level see-through and hides the rest`() {
        assertEquals(ShopReveal.OPEN, ShopReveal.of(unlockLevel = 3, level = 3))
        assertEquals(ShopReveal.OPEN, ShopReveal.of(unlockLevel = 1, level = 3))
        assertEquals(ShopReveal.NEXT, ShopReveal.of(unlockLevel = 4, level = 3))
        assertEquals(ShopReveal.HIDDEN, ShopReveal.of(unlockLevel = 5, level = 3))
        assertEquals(ShopReveal.HIDDEN, ShopReveal.of(unlockLevel = 100, level = 1))
        // Already owned (say, bought before a Game Over took a level): shown as it is.
        assertEquals(ShopReveal.OPEN, ShopReveal.of(unlockLevel = 10, level = 3, owned = true))
    }
}
