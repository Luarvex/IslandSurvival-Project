package com.islandsurvival.app.platform

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CrashLogTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `crashes are kept on the phone, the last three, and go into the report`() {
        CrashLog.clear(ctx)
        repeat(5) { i -> CrashLog.write(ctx, Thread.currentThread(), IllegalStateException("boom $i"), 1_800_000_000_000L + i) }
        val saved = CrashLog.recent(ctx)
        assertEquals(3, saved.size)
        assertTrue(saved.first().contains("boom 4")) // newest first
        val report = CrashLog.report(ctx, "建造時閃退")
        assertTrue(report.contains("建造時閃退"))
        assertTrue(report.contains("Android"))
        assertTrue(report.contains("boom 4"))
        CrashLog.clear(ctx)
        assertTrue(!CrashLog.report(ctx, "").contains("閃退紀錄"))
    }

    @Test
    fun `each crash is sent once, oldest first`() {
        CrashLog.clear(ctx)
        repeat(2) { i -> CrashLog.write(ctx, Thread.currentThread(), IllegalStateException("send $i"), 1_800_000_000_000L + i) }
        val first = CrashLog.pending(ctx, emptySet())
        assertEquals(2, first.size)
        assertTrue(first[0].second.contains("send 0"))
        val left = CrashLog.pending(ctx, setOf(first[0].first))
        assertEquals(listOf(first[1].first), left.map { it.first })
        assertTrue(CrashLog.pending(ctx, first.map { it.first }.toSet()).isEmpty())
        CrashLog.clear(ctx)
    }

    @Test
    fun `crash reports wait for the player's answer on the setup page`() {
        ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().clear().commit()
        val prefs = UiPrefs(ctx)
        prefs.onboarded = false
        assertFalse(prefs.crashUpload) // a new install: nothing is sent before the player agrees
        prefs.onboarded = true
        assertTrue(prefs.crashUpload) // set up before the app asked: the old default
        prefs.crashUpload = false
        assertFalse(prefs.crashUpload)
    }
}
