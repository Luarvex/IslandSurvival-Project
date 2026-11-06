package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.BundleShop
import com.islandsurvival.app.domain.CoinShop
import com.islandsurvival.app.domain.DiamondShop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopArtTest {
    @Test
    fun `packs grow from one to a pile to a chest`() {
        val counts = (0..3).map { lv -> ShopArt.pile(Badge.DIAMOND, lv).count { it.badge == Badge.DIAMOND } }
        assertEquals(listOf(1, 3, 6, 10), counts)
        assertTrue(ShopArt.pile(Badge.COIN, 4).any { it.badge == Badge.CHEST })
        assertTrue(ShopArt.pile(Badge.COIN, 5).count { it.badge == Badge.COIN } > ShopArt.pile(Badge.COIN, 4).count { it.badge == Badge.COIN })
        // The biggest pack of each kind is always the overflowing chest; the smallest a single one.
        assertEquals(5, ShopArt.levelFor(DiamondShop.PACKS.size - 1, DiamondShop.PACKS.size))
        assertEquals(5, ShopArt.levelFor(CoinShop.PACKS.size - 1, CoinShop.PACKS.size))
        assertEquals(0, ShopArt.levelFor(0, CoinShop.PACKS.size))
        // Every part stays inside the picture.
        (0..5).flatMap { ShopArt.pile(Badge.COIN, it) }.forEach {
            assertTrue(it.x >= 0f && it.y >= 0f && it.x + it.size <= 1.001f && it.y + it.size <= 1.001f)
        }
    }

    @Test
    fun `every bundle has its own picture, none a plain gift box`() {
        val arts = BundleShop.BUNDLES.map { ShopArt.bundle(it.id) }
        arts.forEach { parts -> assertTrue(parts.none { it.badge == Badge.GIFT }) }
        assertEquals(arts.size, arts.toSet().size)
    }
}
