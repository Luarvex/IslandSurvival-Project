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
    fun `buying checks level, coins, the ticket cap and gives members a discount`() {
        assertEquals(ItemCheck.LOCKED, ItemRules.checkBuy(ShopItem.POTION_LARGE, 24, 9999, 0, false))
        assertEquals(ItemCheck.NOT_ENOUGH_COINS, ItemRules.checkBuy(ShopItem.POTION_SMALL, 1, 59, 0, false))
        assertEquals(ItemCheck.OK, ItemRules.checkBuy(ShopItem.POTION_SMALL, 1, 48, 0, true)) // 60 × 0.8
        assertEquals(ItemCheck.TICKETS_FULL, ItemRules.checkBuy(ShopItem.REST_TICKET, 1, 9999, 3, false))
        assertEquals(48, ItemRules.price(ShopItem.POTION_SMALL, true))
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
        // 1.0.0: higher islands dig faster (+1% every 2 levels: Lv100 ×1.49), never shown in numbers.
        assertEquals(100, MineRules.percent(1))
        assertEquals(149, MineRules.percent(100))
        assertEquals(53, MineRules.maxDiamonds(100))
        assertEquals(14, MineRules.diamonds(47, 100))
        assertEquals(1, MineRules.dugAt(5 * 60_000L, 1))
        assertEquals(1, MineRules.dugAt(4 * 60_000L, 100)) // 5 min × 100 / 149 ≈ 3 min 21 s
        assertTrue(MineRules.msPerDiamond(100) < MineRules.msPerDiamond(1))
        // The run keeps the category it was focused on, and still counts as a mine run.
        val label = FocusLabel(FocusTag.entries.first(), "數學")
        val tag = MineRules.tag(label)
        assertTrue(MineRules.isMine(tag))
        assertTrue(MineRules.isMine(MineRules.TAG))
        assertFalse(MineRules.isMine(label.key))
        assertEquals(label, FocusLabel.parse(tag))
        assertEquals(null, FocusLabel.parse(MineRules.TAG))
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

    @Test
    fun `a membership extends by a month from now or from its end`() {
        val now = 1_000_000L
        assertEquals(now + Subscription.PERIOD_MS, Subscription.extend(0, now))
        assertEquals(now + 2 * Subscription.PERIOD_MS, Subscription.extend(now + Subscription.PERIOD_MS, now))
        assertTrue(Subscription.PERKS.size >= 10)
    }
}

class FirstPurchaseTest {
    @org.junit.Test
    fun `the first purchase is 25 percent off, the second 20 percent, then full price`() {
        org.junit.Assert.assertEquals(225, FirstPurchase.price(300, 0))
        org.junit.Assert.assertEquals(240, FirstPurchase.price(300, 1))
        org.junit.Assert.assertEquals(300, FirstPurchase.price(300, 2))
        org.junit.Assert.assertEquals(300, FirstPurchase.price(300, 9))
        // 島主月卡 members top up at 8 折; the better discount applies, they don't add up.
        org.junit.Assert.assertEquals(240, FirstPurchase.price(300, 9, memberTopUp = true))
        org.junit.Assert.assertEquals(240, FirstPurchase.price(300, 1, memberTopUp = true))
        org.junit.Assert.assertEquals(225, FirstPurchase.price(300, 0, memberTopUp = true))
        org.junit.Assert.assertEquals("島主月卡 8 折", FirstPurchase.label(5, memberTopUp = true))
        org.junit.Assert.assertEquals(null, FirstPurchase.label(5))
        org.junit.Assert.assertEquals(23, FirstPurchase.price(30, 0)) // 22.5 rounds up
        org.junit.Assert.assertEquals("首購 75 折", FirstPurchase.label(0))
        org.junit.Assert.assertNull(FirstPurchase.label(2))
    }
}
