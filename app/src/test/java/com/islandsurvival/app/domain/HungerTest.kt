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
    fun `hunger fills in 2 days at Lv1 and the cap grows with level`() {
        assertEquals(100, HungerRules.max(1))
        assertEquals(190, HungerRules.max(10))
        assertEquals(290, HungerRules.max(20))
        val r = HungerRules.advance(HungerState(0, t0), t0 + 24 * hour, 1)
        assertEquals(50, r.state.hunger) // half way after a day
        assertEquals(0, r.hpLoss)
    }

    @Test
    fun `applying often or rarely gives the same result`() {
        var s = HungerState(0, t0)
        var loss = 0
        for (m in 1..(50 * 60)) { // every minute for 50 hours: filling up, then starving
            val r = HungerRules.advance(s, t0 + m * min, 1)
            s = r.state
            loss += r.hpLoss
        }
        val once = HungerRules.advance(HungerState(0, t0), t0 + 50 * hour, 1)
        assertEquals(once.state.hunger, s.hunger)
        assertEquals(once.hpLoss, loss)
    }

    @Test
    fun `at the cap the island loses 10 hp every 20 minutes up to Lv10`() {
        val full = HungerState(100, t0)
        assertTrue(HungerRules.starving(full, 1))
        assertEquals(0, HungerRules.advance(full, t0 + 19 * min, 1).hpLoss)
        val r = HungerRules.advance(full, t0 + 70 * min, 1)
        assertEquals(30, r.hpLoss)
        // The leftover 10 minutes carry over to the next tick.
        assertEquals(10, HungerRules.advance(r.state, t0 + 80 * min, 1).hpLoss)
        // Gentler for new islands: 20 minutes a tick up to Lv10, 15 up to Lv20, then 10.
        assertEquals(listOf(20L, 20L, 15L, 15L, 10L, 10L), listOf(1, 10, 11, 20, 21, 100).map { HungerRules.starveIntervalMs(it) / min })
    }

    @Test
    fun `defense slows the starving ticks down`() {
        val full = HungerState(100, t0)
        // 50% defense: a tick every 40 minutes at Lv1 instead of 20.
        assertEquals(40L, HungerRules.starveIntervalMs(1, 50) / min)
        assertEquals(50L, HungerRules.starveIntervalMs(1, 60) / min) // at most 60%: 2.5×
        assertEquals(10, HungerRules.advance(full, t0 + 70 * min, 1, defensePercent = 50).hpLoss)
        assertEquals(30, HungerRules.advance(full, t0 + 70 * min, 1, defensePercent = 0).hpLoss)
        // The outlook moves the empty-HP time back to match.
        val plain = HungerRules.outlook(full, 20, t0, 1)
        val guarded = HungerRules.outlook(full, 20, t0, 1, defensePercent = 50)
        assertEquals(40 * min, plain.zeroHpAtMs - t0)
        assertEquals(80 * min, guarded.zeroHpAtMs - t0)
    }

    @Test
    fun `reaching the cap mid-way only starves for the time after it`() {
        // 90 → 100 takes 4 h 48 min (28.8 minutes a point); then 60 more minutes of starving (3 ticks).
        val r = HungerRules.advance(HungerState(90, t0), t0 + 4 * hour + 48 * min + 60 * min, 1)
        assertEquals(100, r.state.hunger)
        assertEquals(30, r.hpLoss)
    }

    @Test
    fun `a higher level can go longer before starving`() {
        // Lv1 is full after 48 h, Lv5 after 49.2 h (its cap is bigger, but it fills faster too).
        val at = t0 + 48 * hour + 40 * min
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
        val after = HungerRules.advance(resting.state, restEnd + 40 * min, 1, restUntilMs = restEnd)
        assertEquals(20, after.hpLoss)
    }

    @Test
    fun `members get hungry half as fast`() {
        val normal = HungerRules.advance(HungerState(0, t0), t0 + 8 * hour, 1)
        val slow = HungerRules.advance(HungerState(0, t0), t0 + 8 * hour, 1, slow = true)
        assertEquals(normal.state.hunger / 2, slow.state.hunger)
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
        // Lv1: 100 hunger = 48 h from empty; 50 HP = 5 ticks of 20 minutes.
        val o = HungerRules.outlook(HungerState(0, t0), 50, t0, 1)
        assertEquals(t0 + 48 * hour, o.fullAtMs)
        assertEquals(t0 + 48 * hour + 100 * min, o.zeroHpAtMs)
        // Half-way there, nothing changes: same moments.
        val later = HungerRules.outlook(HungerState(0, t0), 50, t0 + 7 * hour, 1)
        assertEquals(o, later)
        // Members get hungry at half the rate.
        assertEquals(t0 + 96 * hour, HungerRules.outlook(HungerState(0, t0), 50, t0, 1, slow = true).fullAtMs)
    }

    @Test
    fun `outlook counts a rest day and an island already starving`() {
        val rest = t0 + 5 * hour
        assertEquals(rest + 48 * hour, HungerRules.outlook(HungerState(0, t0), 50, t0, 1, restUntilMs = rest).fullAtMs)
        // Starving for 25 minutes already: one tick taken (HP 50 → 40), 5 minutes into the next.
        val now = t0 + 25 * min
        val o = HungerRules.outlook(HungerState(100, t0), 50, now, 1)
        assertEquals(now, o.fullAtMs)
        assertEquals(now + 75 * min, o.zeroHpAtMs) // 40 HP = 4 ticks = 80 min, minus the 5 already spent
        assertEquals(now, HungerRules.outlook(HungerState(100, t0), 0, now, 1).zeroHpAtMs)
    }

    @Test
    fun `hunger, feeding and food grow with the level but keep their share of the cap`() {
        assertEquals(1_728_000L, HungerRules.msPerPoint(1)) // 28.8 minutes a point, 48 h to full
        assertEquals(1_090, HungerRules.max(100))
        assertEquals(78.0, HungerRules.hoursToFull(100), 0.001)
        // Lv100: full after about 78 hours (before the level-up gifts' extra cap).
        val full = HungerRules.advance(HungerState(0, t0), t0 + 78 * hour + min, 100)
        assertTrue(HungerRules.starving(full.state, 100))
        assertFalse(HungerRules.starving(HungerRules.advance(HungerState(0, t0), t0 + 77 * hour, 100).state, 100))
        // 25 focused minutes clear 50 at Lv1 (half the cap) and 545 at Lv100 (half of 1,090).
        assertEquals(50, HungerRules.feed(HungerState(100, t0), 25, 1).hunger)
        assertEquals(545, HungerRules.feed(HungerState(1_090, t0), 25, 100).hunger)
        // A rice ball (30 at Lv1) clears 327 at Lv100.
        assertEquals(1_090 - 327, HungerRules.eat(HungerState(1_090, t0), 30, 100).hunger)
    }

    @Test
    fun `with the level-up gifts' extra cap a full stomach lasts about 2 to 4 days`() {
        fun days(level: Int): Double {
            val bonus = (2..level).sumOf { LevelRewards.hungerCap(it) }
            return HungerRules.msPerPoint(level) * (HungerRules.max(level) + bonus) / (24.0 * hour)
        }
        assertEquals(2.0, days(1), 0.01)
        assertEquals(3.0, days(50), 0.1)
        assertEquals(4.0, days(100), 0.1)
        // Longer at every level up.
        assertTrue((2..100).all { days(it) > days(it - 1) })
    }

    @Test
    fun `on vacation hunger stops, and after it carries on from the end`() {
        val p = PlayerState.new(t0).copy(hunger = HungerState(40, t0), restUntilMs = VacationRules.ON)
        assertTrue(p.onVacation)
        // A week away: nothing.
        val away = HungerRules.advance(p.hunger, t0 + 7 * 24 * hour, 1, p.restUntilMs)
        assertEquals(40, away.state.hunger)
        assertEquals(0, away.hpLoss)
        // Back: the vacation ends now, and hunger counts only from here.
        val back = VacationRules.end(p, t0 + 7 * 24 * hour)
        assertFalse(back.onVacation)
        assertEquals(40, back.hunger.hunger)
        val dayLater = HungerRules.advance(back.hunger, t0 + 8 * 24 * hour, 1, back.restUntilMs)
        assertEquals(90, dayLater.state.hunger) // +50 in the day after, nothing for the week before
        // The reminders' outlook sees no starving coming while away.
        assertTrue(HungerRules.outlook(p.hunger, 50, t0, 1, p.restUntilMs).fullAtMs >= VacationRules.ON)
    }
}
