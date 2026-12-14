package com.islandsurvival.app.domain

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
        // 清晨 5–8, 白天 8–12, 下午 12–18, 夜晚 18–23, 深夜 23–5
        assertEquals(DayPhase.LATE_NIGHT, DayPhase.at(0))
        assertEquals(DayPhase.LATE_NIGHT, DayPhase.at(4))
        assertEquals(DayPhase.DAWN, DayPhase.at(5))
        assertEquals(DayPhase.DAWN, DayPhase.at(7))
        assertEquals(DayPhase.DAY, DayPhase.at(8))
        assertEquals(DayPhase.DAY, DayPhase.at(11))
        assertEquals(DayPhase.AFTERNOON, DayPhase.at(12))
        assertEquals(DayPhase.AFTERNOON, DayPhase.at(17))
        assertEquals(DayPhase.NIGHT, DayPhase.at(18))
        assertEquals(DayPhase.NIGHT, DayPhase.at(22))
        assertEquals(DayPhase.LATE_NIGHT, DayPhase.at(23))
        assertEquals("下午", DayPhase.AFTERNOON.label)
        assertEquals("23:00–05:00", DayPhase.LATE_NIGHT.hours)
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
    fun `coin packs climb gradually and cost more than before`() {
        // No jump between neighbouring tiers is bigger than 2×; bigger packs give more per NT$.
        CoinShop.PACKS.zipWithNext().forEach { (a, b) ->
            assertTrue(b.priceTwd > a.priceTwd && b.priceTwd <= a.priceTwd * 2)
            assertTrue(b.total.toDouble() / b.priceTwd >= a.total.toDouble() / a.priceTwd)
        }
        // About 9–11 coins per NT$ since 0.19.0 (0.16: 12–14, 0.15: 20, 0.10: 66).
        assertTrue(CoinShop.PACKS.all { it.total.toDouble() / it.priceTwd in 9.0..11.5 })
        assertEquals(listOf(40, 80, 160, 320, 590), CoinShop.PACKS.map { it.priceTwd })
        // 0.32.0: about 25% cheaper; 0.55.1: the smallest is 80 for 40 (same rate), above Play's minimum.
        assertEquals(listOf(40, 150, 290, 590, 1490, 2990), DiamondShop.PACKS.map { it.priceTwd })
        assertEquals(50, EconomyRules.START_COINS)
    }

    @Test
    fun `bundles cost 80 percent of what their contents cost through the top-up shop`() {
        for (b in BundleShop.BUNDLES) {
            val expected = BundlePricing.fullValue(b) * 0.8
            assertTrue("${b.id}: ${b.priceTwd} vs $expected", kotlin.math.abs(b.priceTwd - expected) <= 2.5)
            assertEquals(0, b.priceTwd % 5)
        }
        // Starter: 100 coins + 3 flags (360) + 2 small potions (120) + 3 rice balls (120) = 700 coins
        // at NT$40 per 360 → NT$77.8, plus 10 diamonds at NT$30 per 60 → NT$5; × 0.8 = NT$66.2 → NT$65.
        assertEquals(65, BundleShop.byId("bundle_starter")!!.priceTwd)
    }

    @Test
    fun `ten bundles on sale climb gradually in price, whatever the season`() {
        for (month in 1..12) {
            val day = java.time.LocalDate.of(2027, month, 15)
            val shelf = BundleShop.onSale(day)
            val prices = shelf.map { it.priceTwd }
            assertEquals("month $month", 10, prices.size)
            assertEquals(listOf(40, 65, 110, 160, 250, 355, 430, 655, 710, 1160), prices)
            // Each step is a gentle rise: never more than 1.8× the one before.
            prices.zipWithNext().forEach { (a, b) -> assertTrue("$a → $b", b > a && b <= a * 1.8) }
            // Exactly one seasonal bundle, the one for this month.
            assertEquals(1, shelf.count { it.season != null })
            assertTrue(shelf.single { it.season != null }.season!!.isOpen(day))
        }
        assertEquals(13, BundleShop.BUNDLES.map { it.id }.toSet().size)
        assertEquals(BundleSeason.entries.toSet(), BundleShop.BUNDLES.mapNotNull { it.season }.toSet())
        // Every month belongs to exactly one season.
        assertEquals((1..12).toList(), BundleSeason.entries.flatMap { it.months }.sorted())
        // One Play product for all four: same price, and the date picks the contents.
        val seasonal = BundleShop.BUNDLES.filter { it.season != null }
        assertEquals(setOf(BundleShop.SEASONAL_PRODUCT), seasonal.map { it.productId }.toSet())
        assertEquals(setOf(655), seasonal.map { it.priceTwd }.toSet())
        assertEquals(655, PlayProducts.catalog[BundleShop.SEASONAL_PRODUCT])
        assertTrue(BundleShop.BUNDLES.none { it.season != null && PlayProducts.catalog.containsKey(it.id) })
        assertEquals("bundle_autumn", BundleShop.seasonal(java.time.LocalDate.of(2027, 11, 30)).id)
        assertEquals("bundle_winter", BundleShop.onSale(java.time.LocalDate.of(2026, 12, 14)).single { it.season != null }.id)
        assertEquals("bundle_spring", BundleShop.onSale(java.time.LocalDate.of(2027, 3, 1)).single { it.season != null }.id)
        assertEquals("bundle_winter", BundleShop.onSale(java.time.LocalDate.of(2027, 2, 28)).single { it.season != null }.id)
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

    @Test
    fun `the sleep guard runs at night and ten minutes before, and its alarm is the next of those`() {
        val start = 23 * 60
        val end = 7 * 60
        val lead = 10
        // 0.80.11: off all day (no notification), on from 22:50 until 07:00.
        assertEquals(false, SleepRules.guardTime(12 * 60, start, end, lead))
        assertEquals(false, SleepRules.guardTime(22 * 60 + 49, start, end, lead))
        assertEquals(true, SleepRules.guardTime(22 * 60 + 50, start, end, lead))
        assertEquals(true, SleepRules.guardTime(2 * 60, start, end, lead))
        assertEquals(false, SleepRules.guardTime(7 * 60, start, end, lead))
        assertEquals(false, SleepRules.guardTime(12 * 60, 0, 0, lead)) // no sleep hours at all
        assertEquals(30, SleepRules.minutesUntilStart(22 * 60 + 30, start))
        assertEquals(10, SleepRules.minutesUntilStart(23 * 60 + 50, 0)) // across midnight
        val day = java.time.LocalDate.of(2026, 11, 13)
        // Midday: tonight at 22:50.
        assertEquals(day.atTime(22, 50), SleepRules.nextGuardStart(day.atTime(12, 0), start, lead))
        // Already past 22:50: tomorrow's.
        assertEquals(day.plusDays(1).atTime(22, 50), SleepRules.nextGuardStart(day.atTime(23, 30), start, lead))
        // Bedtime at 00:05: the guard comes up at 23:55 the evening before.
        assertEquals(day.atTime(23, 55), SleepRules.nextGuardStart(day.atTime(20, 0), 5, lead))
    }
}
