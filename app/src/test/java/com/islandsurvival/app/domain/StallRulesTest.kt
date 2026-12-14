package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StallRulesTest {
    private val stalls = BuildingType.entries.filter { BuildingCategory.of(it) == BuildingCategory.STALL }.sortedBy { it.unlockLevel }

    @Test
    fun `later stalls take longer to fill but pay more, per round and per minute`() {
        assertEquals(30, StallRules.minutesToFill(BuildingType.TENT))
        assertEquals(145, StallRules.minutesToFill(BuildingType.COCOA_STALL))
        stalls.zipWithNext().forEach { (a, b) ->
            assertTrue("$a → $b", StallRules.minutesToFill(b) >= StallRules.minutesToFill(a))
            assertTrue("$a → $b", StallRules.reward(b) >= StallRules.reward(a))
            val perMinA = StallRules.reward(a).toDouble() / StallRules.minutesToFill(a)
            val perMinB = StallRules.reward(b).toDouble() / StallRules.minutesToFill(b)
            assertTrue("$a → $b", perMinB >= perMinA)
        }
        assertEquals(30, StallRules.reward(BuildingType.TENT))
        assertTrue(StallRules.reward(BuildingType.COCOA_STALL) > 10 * StallRules.reward(BuildingType.TENT))
    }

    @Test
    fun `more stalls of a kind pay more, up to double`() {
        assertEquals(0, StallRules.sameKindPercent(1))
        assertEquals(20, StallRules.sameKindPercent(2))
        assertEquals(100, StallRules.sameKindPercent(6))
        assertEquals(100, StallRules.sameKindPercent(12))
        val base = StallRules.reward(BuildingType.TENT)
        assertEquals(base, StallRules.reward(BuildingType.TENT, 1))
        assertEquals(base * 140 / 100, StallRules.reward(BuildingType.TENT, 3))
    }

    @Test
    fun `more land runs more stalls at once`() {
        assertEquals(2, StallRules.slots(25)) // the first island
        assertEquals(3, StallRules.slots(36))
        assertEquals(StallRules.MAX_SLOTS, StallRules.slots(10_000))
        assertEquals(1, StallRules.slots(0))
        assertEquals(11, StallRules.landForNextSlot(25)) // 36 tiles for the third
        assertNull(StallRules.landForNextSlot(10_000))
    }

    @Test
    fun `the bar fills with focused minutes and holds one round`() {
        assertEquals(0.5f, StallRules.progress(BuildingType.TENT, 15))
        assertEquals(1f, StallRules.progress(BuildingType.TENT, 90))
        assertTrue(StallRules.ready(BuildingType.TENT, 30))
        assertTrue(!StallRules.ready(BuildingType.TENT, 29))
    }

    @Test
    fun `serving well adds a tip, and harder stalls have a faster marker and a narrower zone`() {
        assertEquals(ServeGrade.PERFECT, StallGame.grade(0.5f, 0.5f, 0.1f))
        assertEquals(ServeGrade.GOOD, StallGame.grade(0.58f, 0.5f, 0.1f))
        assertEquals(ServeGrade.OK, StallGame.grade(0.9f, 0.5f, 0.1f))
        assertEquals(45, StallGame.bonusPercent(List(3) { ServeGrade.PERFECT }))
        assertEquals(0, StallGame.bonusPercent(List(3) { ServeGrade.OK }))
        assertEquals(100, StallGame.total(100, 0)) // always paid
        assertEquals(145, StallGame.total(100, 999)) // the tip is capped
        assertTrue(StallGame.speed(BuildingType.COCOA_STALL, 0) > StallGame.speed(BuildingType.TENT, 0))
        assertTrue(StallGame.zoneHalf(BuildingType.COCOA_STALL, 0) < StallGame.zoneHalf(BuildingType.TENT, 0))
        assertTrue(StallGame.speed(BuildingType.TENT, 2) > StallGame.speed(BuildingType.TENT, 0))
        // The marker sweeps 0 → 1 → 0.
        assertEquals(0f, StallGame.marker(0, 1f))
        assertEquals(1f, StallGame.marker(1_000, 1f))
        assertEquals(0.5f, StallGame.marker(1_500, 1f), 0.001f)
        stalls.forEach { assertEquals(3, StallGame.menu(it).size) }
    }

    @Test
    fun `stalls all the way to Lv98, each with its own menu and art`() {
        assertTrue(stalls.size >= 23)
        assertEquals(98, stalls.last().unlockLevel)
        assertEquals(1f, StallRules.difficulty(stalls.last()))
        assertEquals(stalls.size, stalls.map { StallGame.menu(it) }.toSet().size)
        assertEquals(stalls.size, stalls.map { it.label }.toSet().size)
        stalls.forEach { assertTrue("$it", it.purchasable && it.cost > 0) }
    }
}
