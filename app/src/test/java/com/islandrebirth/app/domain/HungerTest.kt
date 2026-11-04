package com.islandrebirth.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HungerTest {
    private val hour = 3_600_000L
    private val min = 60_000L
    private val t0 = 1_800_000_000_000L

    @Test
    fun `hunger rises 5 per hour and the cap grows with level`() {
        assertEquals(100, HungerRules.max(1))
        assertEquals(190, HungerRules.max(10))
        assertEquals(290, HungerRules.max(20))
        val r = HungerRules.advance(HungerState(0, t0), t0 + 4 * hour, 1)
        assertEquals(20, r.state.hunger)
        assertEquals(0, r.hpLoss)
    }

    @Test
    fun `applying often or rarely gives the same result`() {
        var s = HungerState(0, t0)
        var loss = 0
        for (m in 1..(30 * 60)) { // every minute for 30 hours
            val r = HungerRules.advance(s, t0 + m * min, 1)
            s = r.state
            loss += r.hpLoss
        }
        val once = HungerRules.advance(HungerState(0, t0), t0 + 30 * hour, 1)
        assertEquals(once.state.hunger, s.hunger)
        assertEquals(once.hpLoss, loss)
    }

    @Test
    fun `at the cap the island loses 10 hp every 10 minutes`() {
        val full = HungerState(100, t0)
        assertTrue(HungerRules.starving(full, 1))
        assertEquals(0, HungerRules.advance(full, t0 + 9 * min, 1).hpLoss)
        val r = HungerRules.advance(full, t0 + 35 * min, 1)
        assertEquals(30, r.hpLoss)
        // The leftover 5 minutes carry over to the next tick.
        assertEquals(10, HungerRules.advance(r.state, t0 + 40 * min, 1).hpLoss)
    }

    @Test
    fun `reaching the cap mid-way only starves for the time after it`() {
        // 90 → 100 takes 2 hours; then 30 more minutes of starving.
        val r = HungerRules.advance(HungerState(90, t0), t0 + 2 * hour + 30 * min, 1)
        assertEquals(100, r.state.hunger)
        assertEquals(30, r.hpLoss)
    }

    @Test
    fun `a higher level can go longer before starving`() {
        val lv1 = HungerRules.advance(HungerState(0, t0), t0 + 24 * hour, 1)
        val lv5 = HungerRules.advance(HungerState(0, t0), t0 + 24 * hour, 5)
        assertTrue(lv1.hpLoss > 0)
        assertEquals(0, lv5.hpLoss) // cap 140 = 28 hours
    }

    @Test
    fun `focus feeds the island and stops starvation`() {
        val fed = HungerRules.feed(HungerState(100, t0, starveCarryMs = 7 * min), 25)
        assertEquals(50, fed.hunger)
        assertEquals(0, fed.starveCarryMs)
        assertFalse(HungerRules.starving(fed, 1))
        assertEquals(0, HungerRules.feed(HungerState(30, t0), 60).hunger)
    }

    @Test
    fun `a rest ticket pauses hunger and starvation until it ends`() {
        val restEnd = t0 + 10 * hour
        val resting = HungerRules.advance(HungerState(100, t0), t0 + 5 * hour, 1, restUntilMs = restEnd)
        assertEquals(0, resting.hpLoss)
        assertEquals(100, resting.state.hunger)
        // After the rest day, starvation resumes from its end.
        val after = HungerRules.advance(resting.state, restEnd + 20 * min, 1, restUntilMs = restEnd)
        assertEquals(20, after.hpLoss)
    }

    @Test
    fun `members get hungry half as fast`() {
        val r = HungerRules.advance(HungerState(0, t0), t0 + 4 * hour, 1, slow = true)
        assertEquals(10, r.state.hunger)
    }

    @Test
    fun `older saves start counting now, and a clock set back pauses hunger`() {
        val first = HungerRules.advance(HungerState(), t0, 1)
        assertEquals(HungerState(0, t0), first.state)
        assertEquals(0, first.hpLoss)
        val back = HungerRules.advance(HungerState(40, t0), t0 - 5 * hour, 1)
        assertEquals(HungerState(40, t0), back.state)
    }
}
