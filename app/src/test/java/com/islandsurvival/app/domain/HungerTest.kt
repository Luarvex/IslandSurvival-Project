package com.islandsurvival.app.domain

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
        // Lv1 is full after 20 h, Lv5 after 20.4 h (its cap is bigger, but it fills faster too).
        val at = t0 + 20 * hour + 20 * min
        val lv1 = HungerRules.advance(HungerState(0, t0), at, 1)
        val lv5 = HungerRules.advance(HungerState(0, t0), at, 5)
        assertTrue(lv1.hpLoss > 0)
        assertEquals(0, lv5.hpLoss)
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

    @Test
    fun `outlook says when the island starves and when hp would run out`() {
        // Lv1: 100 hunger = 20 h from empty; 50 HP = 5 ticks of 10 minutes.
        val o = HungerRules.outlook(HungerState(0, t0), 50, t0, 1)
        assertEquals(t0 + 20 * hour, o.fullAtMs)
        assertEquals(t0 + 20 * hour + 50 * min, o.zeroHpAtMs)
        // Half-way there, nothing changes: same moments.
        val later = HungerRules.outlook(HungerState(0, t0), 50, t0 + 7 * hour, 1)
        assertEquals(o, later)
        // Members get hungry at half the rate.
        assertEquals(t0 + 40 * hour, HungerRules.outlook(HungerState(0, t0), 50, t0, 1, slow = true).fullAtMs)
    }

    @Test
    fun `outlook counts a rest day and an island already starving`() {
        val rest = t0 + 5 * hour
        assertEquals(rest + 20 * hour, HungerRules.outlook(HungerState(0, t0), 50, t0, 1, restUntilMs = rest).fullAtMs)
        // Starving for 15 minutes already: one tick taken (HP 50 → 40), 5 minutes into the next.
        val now = t0 + 15 * min
        val o = HungerRules.outlook(HungerState(100, t0), 50, now, 1)
        assertEquals(now, o.fullAtMs)
        assertEquals(now + 35 * min, o.zeroHpAtMs) // 40 HP = 4 ticks = 40 min, minus the 5 already spent
        assertEquals(now, HungerRules.outlook(HungerState(100, t0), 0, now, 1).zeroHpAtMs)
    }

    @Test
    fun `hunger, feeding and food grow with the level but keep their share of the cap`() {
        assertEquals(720_000L, HungerRules.msPerPoint(1)) // 12 minutes a point, 20 h to full
        assertEquals(1_090, HungerRules.max(100))
        assertEquals(29.9, HungerRules.hoursToFull(100), 0.001)
        // Lv100: full after about 30 hours, not 218 as with a fixed rate.
        val full = HungerRules.advance(HungerState(0, t0), t0 + 30 * hour, 100)
        assertTrue(HungerRules.starving(full.state, 100))
        assertFalse(HungerRules.starving(HungerRules.advance(HungerState(0, t0), t0 + 29 * hour, 100).state, 100))
        // 25 focused minutes clear 50 at Lv1 (half the cap) and 545 at Lv100 (half of 1,090).
        assertEquals(50, HungerRules.feed(HungerState(100, t0), 25, 1).hunger)
        assertEquals(545, HungerRules.feed(HungerState(1_090, t0), 25, 100).hunger)
        // A rice ball (30 at Lv1) clears 327 at Lv100.
        assertEquals(1_090 - 327, HungerRules.eat(HungerState(1_090, t0), 30, 100).hunger)
    }
}
