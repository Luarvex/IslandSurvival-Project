package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `three to five events a day at different times, the same for everyone`() {
        assertEquals(EventSchedule.slots(day), EventSchedule.slots(day))
        val year = (0 until 365).map { EventSchedule.slots(day.plusDays(it.toLong())) }
        for (slots in year) {
            assertTrue(slots.size in EventSchedule.MIN..EventSchedule.MAX)
            assertEquals(slots.size, slots.map { it.event }.toSet().size) // all different
            assertEquals(0, slots.first().atMinute) // the first is out at midnight
            slots.drop(1).forEach { assertTrue(it.atMinute in 9 * 60 until 22 * 60) }
            slots.zipWithNext().forEach { (a, b) -> assertTrue(b.atMinute - a.atMinute >= 60) }
            assertEquals(slots.indices.toList(), slots.map { it.n })
        }
        assertEquals((EventSchedule.MIN..EventSchedule.MAX).toSet(), year.map { it.size }.toSet())
        assertEquals(IslandEvent.entries.toSet(), year.flatten().map { it.event }.toSet()) // every kind turns up
        // Out by the minute, waiting until played; the next one ahead.
        val slots = EventSchedule.slots(day)
        assertEquals(listOf(slots[0]), EventSchedule.waiting(day, 60, emptySet()))
        assertTrue(EventSchedule.waiting(day, 60, setOf(0)).isEmpty())
        assertEquals(slots[1], EventSchedule.next(day, 60))
        // 0.81.6: one at a time — each is out until the next comes out, then it's gone.
        assertEquals(listOf(slots[1]), EventSchedule.waiting(day, slots[1].atMinute, emptySet()))
        assertEquals(listOf(slots[1]), EventSchedule.waiting(day, slots[2].atMinute - 1, emptySet()))
        assertTrue(EventSchedule.waiting(day, slots[1].atMinute, setOf(1)).isEmpty()) // played: nothing left now
        assertEquals(listOf(slots.last()), EventSchedule.waiting(day, 24 * 60 - 1, emptySet()))
        assertEquals(slots[2].atMinute, EventSchedule.endsAt(day, slots[1]))
        assertEquals(24 * 60, EventSchedule.endsAt(day, slots.last()))
        for (m in 0 until 24 * 60) assertTrue(EventSchedule.waiting(day, m, emptySet()).size == 1)
        assertEquals("event:$day:2", EventSchedule.key(day, 2))
        assertEquals("09:05", EventSchedule.clock(545))
    }

    @Test
    fun `every event gives something, and playing better gives more`() {
        for (e in IslandEvent.entries) {
            when (e.play) {
                EventPlay.TAP -> {
                    // 0.81.2: enough taps to need a quick finger in the time (3–4.5 a second).
                    assertTrue(e.taps * 1000L in IslandEvent.TAP_MS * 2..IslandEvent.TAP_MS * 9 / 2)
                    assertTrue(e.base.label().isNotEmpty())
                    assertEquals(e.base, e.reward(day, e.taps))
                    // Out of time: a little for the taps made, coins only.
                    val half = e.reward(day, e.taps / 2)
                    assertTrue(half.coins in 5 until e.base.coins.coerceAtLeast(6))
                    assertEquals(0, half.diamonds)
                    assertNull(half.item)
                    assertTrue(e.reward(day, e.taps - 1).coins >= half.coins)
                    assertEquals(5, e.reward(day, 0).coins)
                }
                EventPlay.PICK -> {
                    assertEquals(3, e.prizes.size)
                    // The same three prizes every day, in a different order now and then.
                    assertEquals(e.prizes.toSet(), e.prizesOn(day).toSet())
                    assertEquals(e.prizesOn(day), e.prizesOn(day))
                    assertTrue((0 until 30).map { e.prizesOn(day.plusDays(it.toLong())) }.toSet().size > 1)
                    assertEquals(e.prizesOn(day)[2], e.reward(day, 2))
                }
                else -> {
                    val none = e.reward(day, 0)
                    val some = e.reward(day, 2)
                    val lots = e.reward(day, e.bonusAt)
                    assertTrue(none.coins > 0) // something even for a slow round
                    assertTrue(some.coins > none.coins)
                    assertTrue(lots.label().length > some.label().length || lots.coins > some.coins) // the bonus
                    assertEquals(e.reward(day, e.maxScore), e.reward(day, 999)) // capped
                }
            }
        }
        assertEquals(EventPlay.entries.toSet(), IslandEvent.entries.map { it.play }.toSet())
        assertTrue(IslandEvent.entries.filter { it.play == EventPlay.MEMORY }.all { it.cards.size >= IslandEvent.ROUNDS })
        assertEquals("金幣 ×30、鑽石 ×2", EventReward(coins = 30, diamonds = 2).label())
        assertEquals(EventReward(coins = LevelScale.coins(40, 30)), EventReward(coins = 40).scaled(30))
    }

    @Test
    fun `hold gauge fills faster and the band narrows and never reaches full`() {
        val rnd = kotlin.random.Random(5)
        repeat(IslandEvent.ROUNDS) { r ->
            if (r > 0) {
                assertTrue(HoldGauge.fillMs(r) < HoldGauge.fillMs(r - 1))
                assertTrue(HoldGauge.width(r) < HoldGauge.width(r - 1))
            }
            repeat(200) {
                val start = HoldGauge.bandStart(r, rnd)
                assertTrue(start >= 0.40f && start + HoldGauge.width(r) <= 0.92f + 1e-6f)
                // Let go in the middle of the band: a hit; too early: a miss; held until full: overshoot.
                assertTrue(HoldGauge.hit(start + HoldGauge.width(r) / 2, start, r))
                assertFalse(HoldGauge.hit(start - 0.01f, start, r))
                assertFalse(HoldGauge.hit(HoldGauge.level(HoldGauge.fillMs(r), r), start, r))
            }
        }
        assertEquals(0.5f, HoldGauge.level(750, 0), 1e-6f)
        assertEquals(1f, HoldGauge.level(99_999, 2), 1e-6f)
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

    // ---- 0.80.2: the cast meter, casting far, reeling in --------------------------------

    @Test
    fun `the cast meter rises and falls`() {
        assertEquals(0f, FishingRules.power(0), 0.001f)
        assertEquals(1f, FishingRules.power(FishingRules.POWER_PERIOD_MS / 2), 0.001f)
        assertEquals(0.5f, FishingRules.power(FishingRules.POWER_PERIOD_MS / 4), 0.01f)
        assertEquals(0.5f, FishingRules.power(FishingRules.POWER_PERIOD_MS * 3 / 4), 0.01f)
        assertEquals(FishingRules.power(100), FishingRules.power(100 + FishingRules.POWER_PERIOD_MS), 0.001f)
    }

    @Test
    fun `casting far makes rare fish likelier and boots rarer`() {
        assertTrue(FishingRules.weight(Fish.DIAMOND_CRAB, 1f) > 2.5f * FishingRules.weight(Fish.DIAMOND_CRAB, 0f))
        assertTrue(FishingRules.weight(Fish.OLD_BOOT, 1f) < FishingRules.weight(Fish.OLD_BOOT, 0f))
        val near = (0 until 365).flatMap { d -> (0 until 5).map { n -> FishingRules.bite(day.plusDays(d.toLong()), n, power = 0f) } }
        val far = (0 until 365).flatMap { d -> (0 until 5).map { n -> FishingRules.bite(day.plusDays(d.toLong()), n, power = 1f) } }
        assertTrue(far.count { it.rare } > near.count { it.rare })
        assertTrue(far.count { it == Fish.OLD_BOOT } < near.count { it == Fish.OLD_BOOT })
    }

    /**
     * A player tapping [perSecond] times a second: [careful] ones stop while the fish struggles,
     * noticing the warning (or the struggle) [reactMs] late and starting again as late.
     */
    private fun play(fish: Fish, seed: Long, careful: Boolean?, perSecond: Int = 7, reactMs: Long = 0): Pair<CatchResult, Long> {
        val fight = FishFight(fish, kotlin.random.Random(seed))
        var t = 0L
        val every = 1000L / perSecond
        val seen = ArrayDeque<Pair<Long, Boolean>>() // (when, whether to hold off), as the player sees it
        var holdOff = false
        while (fight.result == null && t < 120_000) {
            fight.step(16)
            t += 16
            seen.addLast(t to (fight.warning || fight.struggling))
            while (seen.isNotEmpty() && seen.first().first <= t - reactMs) holdOff = seen.removeFirst().second
            val tapNow = t % every < 16
            if (careful != null && tapNow && !(careful && holdOff)) fight.tap()
        }
        return (fight.result ?: CatchResult.ESCAPED) to t
    }

    @Test
    fun `a real player reacting a third of a second late still lands nearly everything`() {
        for (fish in Fish.entries) {
            val human = (1L..40L).map { play(fish, it, careful = true, perSecond = 6, reactMs = 330) }
            assertTrue("${fish.name} human ${human.count { it.first == CatchResult.CAUGHT }}", human.count { it.first == CatchResult.CAUGHT } >= 38)
            val slow = (1L..40L).map { play(fish, it, careful = true, perSecond = 4, reactMs = 450) }
            assertTrue("${fish.name} slow ${slow.count { it.first == CatchResult.CAUGHT }}", slow.count { it.first == CatchResult.CAUGHT } >= 34)
        }
    }

    @Test
    fun `bites last long enough to notice, and still shorter for rarer fish`() {
        assertTrue(Fish.entries.all { it.windowMs >= 900 })
        assertTrue(Fish.entries.zipWithNext().all { (a, b) -> a.windowMs > b.windowMs })
    }

    @Test
    fun `reeling in rewards tapping only while the fish is calm`() {
        for (fish in Fish.entries) {
            val careful = (1L..20L).map { play(fish, it, careful = true) }
            val reckless = (1L..20L).map { play(fish, it, careful = false) }
            val idle = (1L..20L).map { play(fish, it, careful = null) }
            // Careful tapping lands nearly everything...
            assertTrue("${fish.name} careful", careful.count { it.first == CatchResult.CAUGHT } >= 19)
            // ...doing nothing never does...
            assertTrue("${fish.name} idle", idle.all { it.first == CatchResult.ESCAPED })
            // ...and a few seconds is enough.
            val avg = careful.filter { it.first == CatchResult.CAUGHT }.map { it.second }.average()
            assertTrue("${fish.name}: ${avg}ms", avg in 500.0..12_000.0)
            // Tapping through the struggles snaps the line on the fighters.
            if (fish.difficulty >= 0.5f) assertTrue("${fish.name} reckless", reckless.count { it.first == CatchResult.ESCAPED } >= 10)
        }
    }

    @Test
    fun `a seeded fight plays the same way, and rare fish take more taps`() {
        assertEquals(play(Fish.TUNA, 7, careful = true), play(Fish.TUNA, 7, careful = true))
        assertTrue(FishFight(Fish.DIAMOND_CRAB, kotlin.random.Random(1)).pull < FishFight(Fish.SARDINE, kotlin.random.Random(1)).pull)
    }
}
