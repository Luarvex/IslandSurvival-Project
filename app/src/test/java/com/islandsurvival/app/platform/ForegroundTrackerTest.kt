package com.islandsurvival.app.platform

import com.islandsurvival.app.platform.ForegroundTracker.Resumed
import org.junit.Assert.assertEquals
import org.junit.Test

/** The foreground tracker on its own, fed a fake usage-event log. */
class ForegroundTrackerTest {
    private val ig = "com.instagram.android"
    private val home = "com.android.launcher"

    /** Usage events as the system would hand them out; [written] is when each became readable. */
    private class FakeLog {
        val events = mutableListOf<Pair<Resumed, Long>>()
        fun add(pkg: String, atMs: Long, writtenMs: Long = atMs) { events += Resumed(pkg, atMs) to writtenMs }
        var now = 0L
        val source = ForegroundTracker.EventSource { from, to ->
            events.filter { (e, written) -> written <= now && e.timeMs in from..to }.map { it.first }.sortedBy { it.timeMs }
        }
    }

    @Test
    fun followsTheNewestResumedApp() {
        val log = FakeLog()
        val t = ForegroundTracker(log.source)
        log.add(ig, 1_000); log.now = 1_500
        assertEquals(ig, t.poll(1_500))
        log.add(home, 2_000); log.now = 2_500
        assertEquals(home, t.poll(2_500))
    }

    /** ColorOS: going home and straight back, with the "back" event written seconds late. */
    @Test
    fun aLateEventIsStillSeen() {
        val log = FakeLog()
        val t = ForegroundTracker(log.source)
        log.add(ig, 1_000); log.now = 1_200
        assertEquals(ig, t.poll(1_200))
        log.add(home, 2_000); log.now = 2_100
        assertEquals(home, t.poll(2_100))
        // The sealed app comes back at 2.3 s, but its event only shows up at 9 s.
        log.add(ig, 2_300, writtenMs = 9_000)
        var now = 2_100L
        while (now < 9_000) { now += 500; log.now = now; t.poll(now) }
        assertEquals(ig, t.current)
    }

    @Test
    fun keepsTheLastAppWhenNothingHappens() {
        val log = FakeLog()
        val t = ForegroundTracker(log.source)
        log.add(ig, 1_000); log.now = 1_000
        t.poll(1_000)
        log.now = 3_600_000
        assertEquals(ig, t.poll(3_600_000))
    }

    @Test
    fun unreadableEventsKeepTheLastAnswer() {
        val log = FakeLog()
        var fail = false
        val t = ForegroundTracker { from, to -> if (fail) null else log.source.resumed(from, to) }
        log.add(ig, 1_000); log.now = 1_000
        t.poll(1_000)
        fail = true
        assertEquals(ig, t.poll(2_000))
    }
}
