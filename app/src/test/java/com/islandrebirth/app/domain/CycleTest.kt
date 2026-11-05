package com.islandrebirth.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CycleTest {
    private val t0 = 1_800_000_000_000L

    @Test
    fun `a cycle alternates focus and breaks until the last round`() {
        assertNull(CycleRules.start(1, 25, 5)) // one round is no cycle
        var c = CycleRules.start(3, 25, 5)!!
        assertEquals(1, c.nextRound)
        assertFalse(c.onBreak)

        c = CycleRules.afterSession(c, completed = true, nowMs = t0)!!
        assertTrue(c.onBreak)
        assertEquals(2, c.nextRound)
        assertEquals(5 * 60_000L, c.breakLeftMs(t0))
        assertEquals(0L, c.breakLeftMs(t0 + 6 * 60_000L))

        c = CycleRules.nextRoundStarted(c)
        assertFalse(c.onBreak)
        c = CycleRules.afterSession(c, completed = true, nowMs = t0)!!
        assertEquals(3, c.nextRound)
        // The last round finishes the cycle.
        assertNull(CycleRules.afterSession(CycleRules.nextRoundStarted(c), completed = true, nowMs = t0))
    }

    @Test
    fun `giving up a round ends the cycle`() {
        val c = CycleRules.start(4, 25, 10)!!
        assertNull(CycleRules.afterSession(c, completed = false, nowMs = t0))
        assertEquals("5:00", CycleRules.formatLeft(300_000))
        assertEquals("0:01", CycleRules.formatLeft(1))
    }

    @Test
    fun `the evening reminder fires at the chosen time and only when the goal is missing`() {
        val zone = ZoneOffset.ofHours(8)
        val day = LocalDate.of(2026, 11, 5)
        val at = { h: Int, m: Int -> day.atTime(h, m).atZone(zone).toInstant().toEpochMilli() }
        assertEquals(at(21, 0), EveningReminder.nextAt(at(9, 0), 21 * 60, zone))
        assertEquals(at(21, 0) + 86_400_000L, EveningReminder.nextAt(at(21, 0), 21 * 60, zone))
        assertEquals("今天還差 20 分鐘就達成目標", EveningReminder.message(40, 60, false))
        assertTrue(EveningReminder.message(0, 60, false)!!.startsWith("今天還沒專注"))
        assertNull(EveningReminder.message(60, 60, false))
        assertNull(EveningReminder.message(10, 60, true))
    }
}
