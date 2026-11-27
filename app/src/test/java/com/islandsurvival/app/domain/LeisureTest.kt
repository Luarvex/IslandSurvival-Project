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

}
