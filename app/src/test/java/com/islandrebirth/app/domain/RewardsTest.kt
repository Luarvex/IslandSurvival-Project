package com.islandrebirth.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class RewardsTest {
    @Test
    fun `longer sessions multiply rewards, more time left costs more`() {
        assertEquals(1.0, FocusRewards.lengthMultiplier(0), 1e-9)
        assertEquals(1.5, FocusRewards.lengthMultiplier(60), 1e-9)
        assertEquals(2.0, FocusRewards.lengthMultiplier(120), 1e-9)
        assertEquals(2.0, FocusRewards.lengthMultiplier(240), 1e-9) // capped
        assertEquals(22, FocusRewards.remainingMinutes(3 * 60_000L, 25 * 60_000L))
        assertEquals(16, FocusRewards.abandonHp(22))
        assertEquals(40, FocusRewards.abandonHp(200)) // capped
        assertTrue(FocusRewards.abandonCoins(30) > FocusRewards.abandonCoins(5))
    }

    @Test
    fun `day phases follow the clock`() {
        assertEquals(DayPhase.LATE_NIGHT, DayPhase.at(3))
        assertEquals(DayPhase.DAWN, DayPhase.at(5))
        assertEquals(DayPhase.DAY, DayPhase.at(12))
        assertEquals(DayPhase.DUSK, DayPhase.at(18))
        assertEquals(DayPhase.NIGHT, DayPhase.at(23))
        assertEquals(20, DayPhase.lightBonusPercent(50))
    }

    @Test
    fun `buffs stack, get used up and survive a round trip`() {
        val now = 1_000_000L
        var b = Buffs.activate(emptyMap(), BuffType.COIN_MAGNET, now)
        b = Buffs.activate(b, BuffType.COIN_MAGNET, now) // 48 h
        assertEquals(now + 48 * 3_600_000L, b.getValue(BuffType.COIN_MAGNET).untilMs)
        b = Buffs.activate(b, BuffType.FOCUS_TEA, now)
        assertEquals(3, b.getValue(BuffType.FOCUS_TEA).charges)
        b = Buffs.consume(b, BuffType.FOCUS_TEA)
        assertEquals(2, b.getValue(BuffType.FOCUS_TEA).charges)
        assertEquals(b, Buffs.decode(Buffs.encode(b)))
        assertFalse(Buffs.active(Buffs.prune(b, now + 49 * 3_600_000L), BuffType.COIN_MAGNET, now + 49 * 3_600_000L))
        assertEquals(10, ShopItem.entries.count { it.isBuffItem })
    }

    @Test
    fun `sleep hours cross midnight and longer nights pay more`() {
        val start = 23 * 60
        val end = 7 * 60
        assertEquals(8 * 60, SleepRules.durationMinutes(start, end))
        assertTrue(SleepRules.isAsleep(23 * 60 + 30, start, end))
        assertTrue(SleepRules.isAsleep(3 * 60, start, end))
        assertFalse(SleepRules.isAsleep(12 * 60, start, end))
        assertEquals(LocalDate.of(2026, 11, 5), SleepRules.nightOf(LocalDateTime.of(2026, 11, 4, 23, 30), start, end))
        assertEquals(LocalDate.of(2026, 11, 5), SleepRules.nightOf(LocalDateTime.of(2026, 11, 5, 3, 0), start, end))
        assertEquals(276, SleepRules.baseReward(start, end))
        assertTrue(SleepRules.baseReward(start, 8 * 60) > SleepRules.baseReward(start, end))
        assertEquals(276 * 150 / 100, SleepRules.reward(start, end, streakBefore = 9)) // +50% max
    }

    @Test
    fun `bigger coin packs give more coins per NT dollar`() {
        assertEquals(50, CoinShop.PACKS.first().priceTwd) // 1,000 coins
        assertTrue(CoinShop.PACKS.zipWithNext().all { (a, b) -> b.total.toDouble() / b.priceTwd >= a.total.toDouble() / a.priceTwd })
        assertEquals(50, EconomyRules.START_COINS)
    }

    @Test
    fun `bundles cost 80 percent of what their contents cost through the top-up shop`() {
        for (b in BundleShop.BUNDLES) {
            val expected = BundlePricing.fullValue(b) * 0.8
            assertTrue("${b.id}: ${b.priceTwd} vs $expected", kotlin.math.abs(b.priceTwd - expected) <= 2.5)
            assertEquals(0, b.priceTwd % 5)
        }
        // Starter: 1,500 coins + 3 flags (360) + rest ticket (300) + 2 small potions (120) + 3 rice balls (120)
        // = 2,400 coins → NT$120, plus 30 diamonds → NT$15; × 0.8 = NT$108 → NT$110.
        assertEquals(110, BundleShop.byId("bundle_starter")!!.priceTwd)
    }

    @Test
    fun `several items can be bought at once within coins and the ticket cap`() {
        val potion = ShopItem.POTION_SMALL // 60 coins
        assertEquals(ItemCheck.OK, ItemRules.checkBuy(potion, 1, 180, 0, subscribed = false, quantity = 3))
        assertEquals(ItemCheck.NOT_ENOUGH_COINS, ItemRules.checkBuy(potion, 1, 179, 0, subscribed = false, quantity = 3))
        assertEquals(2, ItemRules.maxQuantity(potion, 179, 0, subscribed = false))
        assertEquals(ItemRules.MAX_PER_PURCHASE, ItemRules.maxQuantity(potion, 1_000_000, 0, subscribed = false))
        val ticket = ShopItem.REST_TICKET
        assertEquals(StreakRules.MAX_TICKETS - 1, ItemRules.maxQuantity(ticket, 100_000, 1, subscribed = false))
        assertEquals(ItemCheck.TICKETS_FULL, ItemRules.checkBuy(ticket, 1, 100_000, 1, subscribed = false, quantity = StreakRules.MAX_TICKETS))
    }

    @Test
    fun `two hundred more buildings in the right groups`() {
        val shop = BuildingType.entries.filter { it.purchasable }
        assertTrue(shop.count { it.subscriberOnly } >= 52)
        assertTrue(shop.count { it.premium } >= 125)
        assertTrue(shop.count { !it.premium && !it.subscriberOnly } >= 236)
    }
}
