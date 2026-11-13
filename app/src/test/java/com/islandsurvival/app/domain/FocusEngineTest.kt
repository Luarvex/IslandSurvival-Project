package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusEngineTest {
    private val min = 60_000L
    private val wall0 = 1_800_000_000_000L
    private val el0 = 10_000_000L

    /** Clock where wall and monotonic advance together. */
    private fun at(offsetMs: Long, boot: Int = 7, wallSkew: Long = 0) =
        TimeReading(wallMs = wall0 + offsetMs + wallSkew, elapsedMs = el0 + offsetMs, bootCount = boot)

    private fun started(minutes: Int = 15) = FocusEngine.start(minutes, at(0))

    @Test
    fun `remaining time derives from monotonic clock`() {
        val s = started()
        assertEquals(15 * min, FocusEngine.remainingMs(s, at(0)))
        assertEquals(10 * min, FocusEngine.remainingMs(s, at(5 * min)))
    }

    @Test
    fun `session completes when target reached and records exact end`() {
        val s = FocusEngine.normalize(started(), at(16 * min))
        assertEquals(FocusStatus.COMPLETED, s.status)
        assertEquals(15 * min, s.activeMsAtEnd)
        assertEquals(wall0 + 15 * min, s.endWallMs)
    }

    @Test
    fun `normalize before target keeps running`() {
        val s = FocusEngine.normalize(started(), at(14 * min))
        assertEquals(FocusStatus.RUNNING, s.status)
    }

    @Test
    fun `wall clock jump forward does not finish session early`() {
        // User moves system clock 2 hours ahead after 1 minute.
        val s = FocusEngine.normalize(started(), at(1 * min, wallSkew = 120 * min))
        assertEquals(FocusStatus.RUNNING, s.status)
        assertTrue(s.clockChanged)
        assertEquals(14 * min, FocusEngine.remainingMs(s, at(1 * min, wallSkew = 120 * min)))
    }

    @Test
    fun `reboot switches to wall time and marks unverified on completion`() {
        val s = started()
        // After reboot: boot count changes, elapsed restarts near zero.
        val afterReboot = TimeReading(wallMs = wall0 + 20 * min, elapsedMs = 30_000, bootCount = 8)
        val n = FocusEngine.normalize(s, afterReboot)
        assertTrue(n.crossedReboot)
        assertEquals(FocusStatus.UNVERIFIED, n.status)
    }

    @Test
    fun `reboot mid session keeps running on wall time`() {
        val s = started()
        val afterReboot = TimeReading(wallMs = wall0 + 5 * min, elapsedMs = 30_000, bootCount = 8)
        val n = FocusEngine.normalize(s, afterReboot)
        assertEquals(FocusStatus.RUNNING, n.status)
        assertTrue(n.crossedReboot)
        assertEquals(10 * min, FocusEngine.remainingMs(n, afterReboot))
    }

    @Test
    fun `pause stops the timer and resume continues`() {
        var s = FocusEngine.pause(started(), at(2 * min))
        assertEquals(FocusStatus.PAUSED, s.status)
        assertEquals(13 * min, FocusEngine.remainingMs(s, at(4 * min)))
        s = FocusEngine.resume(s, at(4 * min))
        assertEquals(FocusStatus.RUNNING, s.status)
        assertEquals(2 * min, s.pausedTotalMs)
        assertEquals(listOf(PauseInterval(wall0 + 2 * min, wall0 + 4 * min)), s.pauses)
        assertEquals(12 * min, FocusEngine.remainingMs(s, at(5 * min)))
    }

    @Test
    fun `pause auto resumes when the budget is exhausted`() {
        val s = FocusEngine.pause(started(), at(1 * min))
        val n = FocusEngine.normalize(s, at(20 * min))
        // 1 min active + 5 min max pause; the rest counts as focus time again.
        assertEquals(FocusStatus.COMPLETED, n.status)
        assertEquals(FocusRules.PAUSE_BUDGET_MS, n.pausedTotalMs)
        val mid = FocusEngine.normalize(s, at(8 * min))
        assertEquals(FocusStatus.RUNNING, mid.status)
        assertEquals(15 * min - 3 * min, FocusEngine.remainingMs(mid, at(8 * min)))
    }

    @Test
    fun `pause count is limited`() {
        var s = started(30)
        repeat(FocusRules.MAX_PAUSES) { i ->
            s = FocusEngine.pause(s, at((i * 2 + 1) * min / 10))
            s = FocusEngine.resume(s, at((i * 2 + 2) * min / 10))
        }
        assertFalse(FocusEngine.canPause(s))
        val after = FocusEngine.pause(s, at(1 * min))
        assertEquals(FocusStatus.RUNNING, after.status)
    }

    @Test
    fun `abandon records active time and closes open pause`() {
        var s = FocusEngine.pause(started(), at(3 * min))
        s = FocusEngine.abandon(s, at(4 * min))
        assertEquals(FocusStatus.ABANDONED, s.status)
        assertEquals(3 * min, s.activeMsAtEnd)
        assertEquals(1, s.pauses.size)
    }

    @Test
    fun `a stopwatch run stopped early is done with the time so far`() {
        val s = FocusEngine.finish(started(180), at(47 * min + 20_000))
        assertEquals(FocusStatus.COMPLETED, s.status)
        assertEquals(47 * min + 20_000, s.activeMsAtEnd)
        // After a reboot it can't be fully verified.
        val r = FocusEngine.finish(started(180), at(30 * min, boot = 8))
        assertEquals(FocusStatus.UNVERIFIED, r.status)
    }

    @Test
    fun `emergency exit after target reached is a completion instead`() {
        val s = FocusEngine.emergencyExit(started(), at(16 * min), "家人")
        assertEquals(FocusStatus.COMPLETED, s.status)
    }

    @Test
    fun `emergency exit keeps reason`() {
        val s = FocusEngine.emergencyExit(started(), at(2 * min), "家人")
        assertEquals(FocusStatus.EMERGENCY, s.status)
        assertEquals("家人", s.emergencyReason)
    }

    @Test
    fun `terminal sessions are not changed by normalize`() {
        val done = FocusEngine.abandon(started(), at(2 * min))
        assertEquals(done, FocusEngine.normalize(done, at(60 * min)))
        assertEquals(2 * min, FocusEngine.activeMs(done, at(60 * min)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid target rejected`() {
        FocusEngine.start(0, at(0))
    }
}
