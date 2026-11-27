package com.islandsurvival.app.platform

import android.app.Notification
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.domain.FocusSession
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.TimeReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class FocusLiveTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val t0 = TimeReading(wallMs = 1_800_000_000_000L, elapsedMs = 10_000_000L, bootCount = 1)

    private fun running(minutes: Int) = FocusSession(
        id = 1, targetMinutes = minutes, status = FocusStatus.RUNNING,
        wallStartMs = t0.wallMs, elapsedStartMs = t0.elapsedMs, bootCount = 1,
    )

    private fun later(ms: Long) = t0.copy(wallMs = t0.wallMs + ms, elapsedMs = t0.elapsedMs + ms)

    @Test
    fun `the snapshot counts down to the end and fills the bar`() {
        val snap = FocusLive.Snapshot.of(running(25), later(10 * 60_000L))!!
        assertEquals(15 * 60_000L, snap.focusLeftMs)
        assertEquals(t0.wallMs + 25 * 60_000L, snap.endWallMs)
        assertEquals(40, snap.percent)
        assertNull(FocusLive.Snapshot.of(running(25), later(26 * 60_000L))) // over: nothing to show
        assertNull(FocusLive.Snapshot.of(running(25).copy(status = FocusStatus.COMPLETED), t0))
    }

    @Test
    fun `the label changes exactly when the minutes left change`() {
        // 25 min session: 2:52 left reads 3 minutes (as the chronometer's 02:52 suggests), not 4.
        val at252 = FocusLive.Snapshot.of(running(25), later(25 * 60_000L - 172_000L))!!
        assertEquals(3, at252.minutesLeft)
        // Same label all through one minute, a new one the moment it ticks over.
        val at301 = FocusLive.Snapshot.of(running(25), later(25 * 60_000L - 181_000L))!!
        val at359 = FocusLive.Snapshot.of(running(25), later(25 * 60_000L - 239_000L))!!
        val at300 = FocusLive.Snapshot.of(running(25), later(25 * 60_000L - 180_000L))!!
        assertEquals(4, at301.minutesLeft)
        assertEquals(at301.label, at359.label)
        assertTrue(at300.label != at301.label)
        assertEquals(at252.label, at300.label)
    }

    @Test
    @Config(sdk = [35]) // the newest Robolectric 4.14 runs; the request is stored the same way
    fun `it asks to be a live update with a countdown`() {
        val n = FocusLive.build(ctx, FocusLive.Snapshot.of(running(25), later(5 * 60_000L))!!, timeoutMs = 60_000L)
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(androidx.core.app.NotificationCompat.isRequestPromotedOngoing(n))
        // What Android 16 checks before showing the status-bar chip (its own check only runs on
        // 36): ongoing, a title, not colorized, no custom view.
        assertTrue(n.extras.getCharSequence(Notification.EXTRA_TITLE)?.isNotEmpty() == true)
        assertTrue(!n.extras.getBoolean(Notification.EXTRA_COLORIZED))
        assertNull(n.contentView)
        assertTrue(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(t0.wallMs + 25 * 60_000L, n.`when`)
        assertEquals(20, n.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(60_000L, n.timeoutAfter)
        assertEquals("專注中", n.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(listOf("暫停", "回到島上"), n.actions.map { it.title.toString() })
        // Redrawn every minute by the guard: the title says the minutes left (20 of 25).
        val g = FocusLive.build(ctx, FocusLive.Snapshot.of(running(25), later(5 * 60_000L))!!, refreshed = true)
        assertEquals("專注中・還剩 20 分鐘", g.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
    }

    @Test
    fun `HyperOS gets a short title for its pill, One UI no large icon, and the chip a few characters`() {
        val snap = FocusLive.Snapshot.of(running(60), later(2 * 60_000L))!!
        fun title(n: Notification) = n.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        // 小米 (HyperOS fills the status-bar pill from the title): just the time left.
        val mi = FocusLive.build(ctx, snap, refreshed = true, rom = com.islandsurvival.app.domain.RomFamily.MIUI)
        assertEquals("58 分鐘", title(mi))
        // Others keep the full title (OPPO looked right with it).
        val oppo = FocusLive.build(ctx, snap, refreshed = true, rom = com.islandsurvival.app.domain.RomFamily.COLOROS)
        assertEquals("專注中・還剩 58 分鐘", title(oppo))
        // Android 16's status-bar chip text: a few characters, the same everywhere.
        assertEquals("58 分", androidx.core.app.NotificationCompat.getShortCriticalText(mi))
        assertEquals("58 分", androidx.core.app.NotificationCompat.getShortCriticalText(oppo))
        // Not redrawn every minute: no minutes to promise, the chip shows the chronometer.
        assertNull(androidx.core.app.NotificationCompat.getShortCriticalText(FocusLive.build(ctx, snap, rom = com.islandsurvival.app.domain.RomFamily.MIUI)))
        // Paused, short on 小米 too.
        val paused = com.islandsurvival.app.domain.FocusEngine.pause(running(60), later(60_000L))
        val miPaused = FocusLive.build(ctx, FocusLive.Snapshot.of(paused, later(2 * 60_000L))!!, refreshed = true, rom = com.islandsurvival.app.domain.RomFamily.MIUI)
        assertEquals("暫停中", title(miPaused))
        assertEquals("暫停", androidx.core.app.NotificationCompat.getShortCriticalText(miPaused))
        // 三星 (One UI pins the large icon to the card's corner): none there, the island elsewhere.
        val samsung = FocusLive.build(ctx, snap, refreshed = true, rom = com.islandsurvival.app.domain.RomFamily.SAMSUNG)
        assertNull(samsung.getLargeIcon())
        assertEquals("專注中・還剩 58 分鐘", title(samsung))
    }

    @Test
    fun `no pause button once the pauses are used up, and resume during a pause`() {
        val used = running(25).copy(pauseCount = com.islandsurvival.app.domain.FocusRules.MAX_PAUSES)
        val a = FocusLive.build(ctx, FocusLive.Snapshot.of(used, later(60_000L))!!)
        assertEquals(listOf("回到島上"), a.actions.map { it.title.toString() })
        val paused = com.islandsurvival.app.domain.FocusEngine.pause(running(25), later(60_000L))
        val b = FocusLive.build(ctx, FocusLive.Snapshot.of(paused, later(2 * 60_000L))!!)
        assertEquals(listOf("繼續專注", "回到島上"), b.actions.map { it.title.toString() })
    }
}
