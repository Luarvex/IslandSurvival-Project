package com.islandsurvival.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopArtTest {
    @Test
    fun `piles grow from one to a heap to a chest`() {
        val counts = (0..3).map { lv -> ShopArt.pile(Badge.DIAMOND, lv).count { it.badge == Badge.DIAMOND } }
        assertEquals(listOf(1, 3, 6, 10), counts)
        assertTrue(ShopArt.pile(Badge.COIN, 4).any { it.badge == Badge.CHEST })
        assertTrue(ShopArt.pile(Badge.COIN, 5).count { it.badge == Badge.COIN } > ShopArt.pile(Badge.COIN, 4).count { it.badge == Badge.COIN })
        // Every part stays inside the picture.
        (0..5).flatMap { ShopArt.pile(Badge.COIN, it) }.forEach {
            assertTrue(it.x >= 0f && it.y >= 0f && it.x + it.size <= 1.001f && it.y + it.size <= 1.001f)
        }
    }
}
