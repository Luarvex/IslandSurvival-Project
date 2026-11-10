package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class GiftCodeTest {
    @Test
    fun `the shop sale halves prices, rounding up`() {
        assertEquals(100, ShopSale.price(200, true))
        assertEquals(3, ShopSale.price(5, true))
        assertEquals(5, ShopSale.price(5, false))
        assertEquals(0, ShopSale.price(0, true))
        assertEquals(30, ItemRules.price(ShopItem.POTION_SMALL, onSale = true))
    }

    @Test
    fun `a coin multiplier adds to the coins the player has now`() {
        assertEquals(100, GiftCodeRules.multiplierBonus(200, 1.5))
        assertEquals(0, GiftCodeRules.multiplierBonus(200, 1.0))
        assertEquals(0, GiftCodeRules.multiplierBonus(0, 1.5))
        assertEquals(1_800, GiftCodeRules.multiplierBonus(200, 99.0)) // capped at ×10
        assertEquals("1.5", GiftCodeRules.formatMultiplier(1.5))
        assertEquals("2", GiftCodeRules.formatMultiplier(2.0))
        assertEquals(
            listOf("現有金幣 ×1.5", "商店半價 24 小時", "開拓旗 ×5"),
            CodeReward("TEST", flags = 5, coinMultiplier = 1.5, shopSaleHours = 24).lines(),
        )
    }
}
