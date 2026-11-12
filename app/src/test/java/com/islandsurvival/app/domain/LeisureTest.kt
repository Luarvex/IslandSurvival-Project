package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LeisureTest {
    private val day = LocalDate.of(2026, 11, 12)

    @Test
    fun `casts come from focus, capped`() {
        assertEquals(FishingRules.FREE_CASTS, FishingRules.casts(0))
        assertEquals(FishingRules.FREE_CASTS, FishingRules.casts(14))
        assertEquals(FishingRules.FREE_CASTS + 1, FishingRules.casts(15))
        assertEquals(FishingRules.FREE_CASTS + 3, FishingRules.casts(50))
        assertEquals(FishingRules.MAX_CASTS, FishingRules.casts(600))
        assertEquals(1, FishingRules.minutesToNext(14))
        assertEquals(15, FishingRules.minutesToNext(30))
        assertNull(FishingRules.minutesToNext(600))
    }

    @Test
    fun `a pull counts only while the fish is on`() {
        val f = Fish.TUNA
        assertEquals(CatchResult.TOO_EARLY, FishingRules.judge(f, 2_000, 1_999))
        assertEquals(CatchResult.CAUGHT, FishingRules.judge(f, 2_000, 2_000))
        assertEquals(CatchResult.CAUGHT, FishingRules.judge(f, 2_000, 2_000 + f.windowMs))
        assertEquals(CatchResult.TOO_LATE, FishingRules.judge(f, 2_000, 2_001 + f.windowMs))
    }

    @Test
    fun `bites are fixed per day and cast, and rare fish are rare`() {
        assertEquals(FishingRules.bite(day, 3), FishingRules.bite(day, 3))
        val wait = FishingRules.waitMs(day, 3)
        assertTrue(wait in FishingRules.WAIT_MIN_MS until FishingRules.WAIT_MAX_MS)
        val year = (0 until 365).flatMap { d -> (0 until 5).map { n -> FishingRules.bite(day.plusDays(d.toLong()), n) } }
        val crabs = year.count { it == Fish.DIAMOND_CRAB }
        val sardines = year.count { it == Fish.SARDINE }
        assertTrue("crabs $crabs, sardines $sardines", crabs in 1 until sardines)
        // Rarer fish bite for less time.
        assertTrue(Fish.DIAMOND_CRAB.windowMs < Fish.SARDINE.windowMs)
    }

    @Test
    fun `fish coins grow with the level`() {
        assertEquals(Fish.SARDINE.coins, FishingRules.coins(Fish.SARDINE, 1))
        assertTrue(FishingRules.coins(Fish.SARDINE, 50) > FishingRules.coins(Fish.SARDINE, 1))
    }

    @Test
    fun `one island event a day, the same for everyone, every kind turns up`() {
        assertEquals(IslandEvent.on(day), IslandEvent.on(day))
        val week = (0 until 14).map { IslandEvent.on(day.plusDays(it.toLong())) }.toSet()
        assertEquals(IslandEvent.entries.toSet(), week)
        assertTrue(IslandEvent.entries.all { it.coins > 0 || it.diamonds > 0 || it.flags > 0 })
        assertEquals("event:$day", IslandEvent.key(day))
    }

    @Test
    fun `hearts every three requests up to five`() {
        assertEquals(0, Affection.hearts(2))
        assertEquals(1, Affection.hearts(3))
        assertEquals(Affection.MAX_HEARTS, Affection.hearts(100))
        assertEquals(1, Affection.toNext(2))
        assertEquals(3, Affection.toNext(3))
        assertNull(Affection.toNext(15))
        assertEquals(0, Affection.diamonds(4))
        assertTrue(Affection.diamonds(Affection.MAX_HEARTS) > 0)
        // Every islander has something to say at every level.
        Islander.entries.forEach { who -> (0..5).forEach { h -> assertTrue(Affection.line(who, h, day).isNotBlank()) } }
    }
}
