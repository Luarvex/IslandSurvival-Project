package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockPolicyTest {
    private val ig = "com.instagram.android"
    private val own = "com.islandsurvival.app"
    private val min = 60_000L
    private val t0 = TimeReading(wallMs = 1_800_000_000_000L, elapsedMs = 10_000_000L, bootCount = 4)
    private fun at(ms: Long, boot: Int = 4, wallSkew: Long = 0) =
        TimeReading(t0.wallMs + ms + wallSkew, t0.elapsedMs + ms, boot)

    private val running = FocusEngine.start(25, t0).copy(id = 9)
    private val state = BlockState.from(running, setOf(ig), t0)!!

    @Test
    fun `blocks a sealed app while the session runs`() {
        assertTrue(BlockPolicy.shouldBlock(state, ig, "com.instagram.mainactivity.MainActivity", own, at(5 * min)))
    }

    @Test
    fun `does not block other apps, own app or toasts`() {
        assertFalse(BlockPolicy.shouldBlock(state, "com.android.chrome", null, own, at(1 * min)))
        assertFalse(BlockPolicy.shouldBlock(state, own, null, own, at(1 * min)))
        assertFalse(BlockPolicy.shouldBlock(state, ig, "android.widget.Toast\$TN", own, at(1 * min)))
        assertFalse(BlockPolicy.shouldBlock(state, null, null, own, at(1 * min)))
    }

    @Test
    fun `stops blocking when the session time is up`() {
        assertFalse(BlockPolicy.shouldBlock(state, ig, null, own, at(25 * min)))
        assertEquals(0, BlockPolicy.remainingMs(state, at(30 * min)))
    }

    @Test
    fun `changing the wall clock does not end blocking early`() {
        assertTrue(BlockPolicy.shouldBlock(state, ig, null, own, at(2 * min, wallSkew = 600 * min)))
    }

    @Test
    fun `after a reboot the wall clock is used`() {
        val afterReboot = TimeReading(t0.wallMs + 10 * min, 5_000, 5)
        assertTrue(BlockPolicy.shouldBlock(state, ig, null, own, afterReboot))
        val late = TimeReading(t0.wallMs + 26 * min, 5_000, 5)
        assertFalse(BlockPolicy.shouldBlock(state, ig, null, own, late))
    }

    @Test
    fun `no block state when finished, idle or without a blacklist`() {
        assertNull(BlockState.from(FocusEngine.abandon(running, at(1 * min)), setOf(ig), at(2 * min)))
        assertNull(BlockState.from(running, emptySet(), at(1 * min)))
        assertNull(BlockState.from(null, setOf(ig), at(1 * min)))
    }

    @Test
    fun `a pause lifts the block until the pause budget runs out`() {
        val paused = FocusEngine.pause(running, at(5 * min))
        val st = BlockState.from(paused, setOf(ig), at(5 * min))!!
        // 5 min pause budget: free until 10 min, then blocked again; session ends at 30 min.
        assertFalse(BlockPolicy.shouldBlock(st, ig, null, own, at(9 * min)))
        assertTrue(BlockPolicy.shouldBlock(st, ig, null, own, at(10 * min)))
        assertTrue(BlockPolicy.isActive(st, at(29 * min)))
        assertFalse(BlockPolicy.isActive(st, at(30 * min)))
        assertEquals(20 * min, BlockPolicy.focusRemainingMs(st, at(6 * min)))
    }

    @Test
    fun `block window follows remaining time after a pause`() {
        var s = FocusEngine.pause(running, at(5 * min))
        s = FocusEngine.resume(s, at(8 * min))
        val st = BlockState.from(s, setOf(ig), at(8 * min))!!
        // 5 min focused, 20 left → ends at 28 min.
        assertTrue(BlockPolicy.isActive(st, at(27 * min)))
        assertFalse(BlockPolicy.isActive(st, at(28 * min)))
    }
}
