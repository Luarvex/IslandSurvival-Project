package com.islandsurvival.app.platform

import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowSettings

/**
 * 0.80.11: with sleep mode on, the seal guard no longer waits all day (with its notification);
 * it runs in the sleep hours and an alarm brings it up before them.
 */
@RunWith(RobolectricTestRunner::class)
class BedtimeAlarmTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val sleep get() = SleepStore(ctx)

    @Before
    fun setUp() {
        // The guard is set up: usage access and "display over other apps".
        shadowOf(ctx.getSystemService(AppOpsManager::class.java))
            .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName, AppOpsManager.MODE_ALLOWED)
        ShadowSettings.setCanDrawOverlays(true)
        BlockStateStore(ctx).write(null)
        // Sleep hours that start two hours from now: it is daytime.
        val nowMin = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
        sleep.enabled = true
        sleep.startMin = (nowMin + 120) % 1440
        sleep.endMin = (nowMin + 600) % 1440
    }

    @After
    fun tearDown() {
        sleep.enabled = false
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
    }

    private fun bedtimeAlarm() = shadowOf(ctx.getSystemService(AlarmManager::class.java)).scheduledAlarms
        .firstOrNull { shadowOf(it.operation).savedIntent.action == BedtimeAlarm.ACTION }

    @Test
    @Config(sdk = [34])
    fun `in the day the guard is off and an alarm is set for just before bedtime`() {
        assertTrue(BlockerSetup.plan(ctx).ready)
        assertFalse(FocusGuard.wanted(ctx))
        FocusGuard.sync(ctx)
        assertNotNull(bedtimeAlarm())
        val alarm = bedtimeAlarm()!!
        val minutesAway = (alarm.triggerAtTime - System.currentTimeMillis()) / 60_000.0
        assertEquals(110.0, minutesAway, 1.5) // 2 h to bedtime, 10 min ahead of it
        assertFalse(BedtimeAlarm.needsExactPermission(ctx))
    }

    @Test
    @Config(sdk = [34])
    fun `in the ten minutes before bedtime and at night the guard runs`() {
        val nowMin = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
        sleep.startMin = (nowMin + 5) % 1440
        assertTrue(FocusGuard.wanted(ctx))
        sleep.startMin = (nowMin - 30 + 1440) % 1440
        assertTrue(FocusGuard.wanted(ctx))
    }

    @Test
    @Config(sdk = [35])
    fun `on Android 15 it needs alarms and reminders, else it waits on standby as before`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertTrue(BedtimeAlarm.needsExactPermission(ctx))
        assertTrue(FocusGuard.wanted(ctx)) // can't be woken at bedtime: keeps waiting
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        assertFalse(BedtimeAlarm.needsExactPermission(ctx))
        assertFalse(FocusGuard.wanted(ctx))
    }

    @Test
    @Config(sdk = [34])
    fun `turning sleep mode off clears the alarm`() {
        FocusGuard.sync(ctx)
        assertNotNull(bedtimeAlarm())
        sleep.enabled = false
        FocusGuard.sync(ctx)
        assertEquals(null, bedtimeAlarm())
    }
}
