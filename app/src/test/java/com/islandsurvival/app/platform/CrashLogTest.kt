package com.islandsurvival.app.platform

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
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
}
