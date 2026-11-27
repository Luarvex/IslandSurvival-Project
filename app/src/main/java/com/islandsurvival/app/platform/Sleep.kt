package com.islandsurvival.app.platform

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager
import com.islandsurvival.app.domain.SleepRules
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Sleep-mode settings and per-night state, readable instantly by the overlay guard. */
class SleepStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sleep", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(v) { prefs.edit().putBoolean("enabled", v).putLong("enabledAt", System.currentTimeMillis()).apply() }

    var startMin: Int
        get() = prefs.getInt("start", 23 * 60)
        set(v) { prefs.edit().putInt("start", v).putLong("enabledAt", System.currentTimeMillis()).apply() }

    var endMin: Int
        get() = prefs.getInt("end", 7 * 60)
        set(v) { prefs.edit().putInt("end", v).putLong("enabledAt", System.currentTimeMillis()).apply() }

    /** Last time sleep mode was turned on or its hours changed; a night only counts if it began after this. */
    val enabledAtMs: Long get() = prefs.getLong("enabledAt", 0)

    var bypassUntilMs: Long
        get() = prefs.getLong("bypassUntil", 0)
        set(v) { prefs.edit().putLong("bypassUntil", v).apply() }

    fun isBroken(night: LocalDate): Boolean = night.toString() in prefs.getStringSet("broken", emptySet()).orEmpty()

    fun markBroken(night: LocalDate) {
        val keep = prefs.getStringSet("broken", emptySet()).orEmpty()
            .filter { runCatching { LocalDate.parse(it) }.getOrNull()?.isAfter(night.minusDays(14)) == true }
        prefs.edit().putStringSet("broken", (keep + night.toString()).toSet()).apply()
    }

    val streak: Int get() = prefs.getInt("streak", 0)
    val lastRewardNight: LocalDate? get() = prefs.getString("lastReward", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun recordReward(night: LocalDate, streak: Int) {
        prefs.edit().putInt("streak", streak).putString("lastReward", night.toString()).apply()
    }
}

/** What the Today tab shows about last night. */
data class SleepNight(val night: LocalDate, val eligible: Boolean, val broken: Boolean, val reward: Int, val streakBefore: Int)

object SleepMode {
    private val CLOCKS = setOf(
        "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock", "com.coloros.alarmclock", "com.android.alarmclock", "com.miui.clock",
    )
    private val PHONE = setOf(
        "com.android.phone", "com.android.server.telecom", "com.android.dialer", "com.google.android.dialer",
        "com.samsung.android.dialer", "com.android.emergency", "com.android.settings", "com.android.permissioncontroller",
    )

    fun now(zone: ZoneId = ZoneId.systemDefault()): LocalDateTime = LocalDateTime.now(zone)

    fun asleepNow(store: SleepStore, t: LocalDateTime = now()): Boolean =
        store.enabled && SleepRules.isAsleep(t.hour * 60 + t.minute, store.startMin, store.endMin)

    fun currentNight(store: SleepStore, t: LocalDateTime = now()): LocalDate = SleepRules.nightOf(t, store.startMin, store.endMin)

    /** The home screen, phone, clock/alarms, settings and every system app stay usable during sleep. */
    fun isAllowed(context: Context, pkg: String): Boolean {
        if (pkg == context.packageName || pkg in CLOCKS || pkg in PHONE) return true
        if (SystemApps.isSystem(context, pkg)) return true
        val pm = context.packageManager
        val homes = runCatching {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0).map { it.activityInfo.packageName }
        }.getOrDefault(emptyList())
        if (pkg in homes) return true
        val dialer = runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()
        return pkg == dialer
    }

    fun shouldBlock(context: Context, store: SleepStore, pkg: String): Boolean =
        asleepNow(store) && store.bypassUntilMs < System.currentTimeMillis() && !isAllowed(context, pkg)

    /** "Use anyway" on the sleep shield: tonight's reward is gone, the phone is free for a while. No penalty. */
    fun bypass(store: SleepStore) {
        store.markBroken(currentNight(store))
        store.bypassUntilMs = System.currentTimeMillis() + SleepRules.BYPASS_MINUTES * 60_000L
    }

    /** The night that can be claimed now: last night once its wake time has passed. */
    fun claimableNight(store: SleepStore, t: LocalDateTime = now(), zone: ZoneId = ZoneId.systemDefault()): SleepNight {
        val todayEnd = SleepRules.nightEnd(t.toLocalDate(), store.endMin)
        val night = if (!t.isBefore(todayEnd)) t.toLocalDate() else t.toLocalDate().minusDays(1)
        val began = SleepRules.nightStart(night, store.startMin, store.endMin).atZone(zone).toInstant().toEpochMilli()
        val streakBefore = if (store.lastRewardNight == night.minusDays(1)) store.streak else 0
        val eligible = store.enabled && store.enabledAtMs in 1..began && !store.isBroken(night) && !asleepNow(store, t)
        return SleepNight(night, eligible, store.isBroken(night), SleepRules.reward(store.startMin, store.endMin, streakBefore), streakBefore)
    }
}

/**
 * Brings the seal guard up just before bedtime (0.80.11). Before, the guard waited all day on
 * standby with sleep mode on, and a foreground service has to show a notification, so players
 * saw 「睡眠模式待命中」 all day long. Now it is off outside the sleep hours and this alarm
 * starts it [LEAD_MIN] minutes before them.
 *
 * Starting it from an alarm is allowed below Android 12, on 12–14 because the guard already has
 * "display over other apps", and on 15+ only from an exact alarm (「鬧鐘與提醒」, which players
 * grant in the system settings). Without that on 15+ the guard keeps waiting on standby as before.
 */
object BedtimeAlarm {
    const val LEAD_MIN = 10
    const val ACTION = "com.islandsurvival.app.action.BEDTIME_GUARD"
    private const val MISSED_ID = 1102

    fun exactAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    /** An alarm can start the guard at bedtime on this phone. */
    fun canWake(context: Context): Boolean = Build.VERSION.SDK_INT < 35 || exactAllowed(context)

    /** Android 15+ without 「鬧鐘與提醒」: the guard has to wait all day (with its notification). */
    fun needsExactPermission(context: Context): Boolean = Build.VERSION.SDK_INT >= 35 && !exactAllowed(context)

    /** The system page where the player allows 「鬧鐘與提醒」 for this app. */
    fun permissionIntent(context: Context): Intent =
        (if (Build.VERSION.SDK_INT >= 31) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 2,
        Intent(context, GuardBootReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Sets (or clears) the alarm for the next bedtime. Safe to call any time. */
    @SuppressLint("ScheduleExactAlarm") // exactAllowed() checks it
    fun schedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(context)
        val sleep = SleepStore(context)
        if (!sleep.enabled || !BlockerSetup.plan(context).ready) {
            am.cancel(pi)
            return
        }
        val zone = ZoneId.systemDefault()
        val at = SleepRules.nextGuardStart(LocalDateTime.now(zone), sleep.startMin, LEAD_MIN).atZone(zone).toInstant().toEpochMilli()
        runCatching {
            if (exactAllowed(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** The phone wouldn't let the alarm start the guard: one tap on this opens the app, which starts it. */
    fun notifyMissed(context: Context) {
        if (!FocusNotifications.canNotify(context)) return
        FocusGuardService.createChannel(context)
        val open = PendingIntent.getActivity(
            context, 3,
            Intent(context, com.islandsurvival.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = androidx.core.app.NotificationCompat.Builder(context, FocusGuardService.CHANNEL_ID)
            .setSmallIcon(com.islandsurvival.app.R.drawable.ic_notification)
            .setContentTitle(com.islandsurvival.app.domain.tr("睡眠時間快到了", "Bedtime is coming"))
            .setContentText(com.islandsurvival.app.domain.tr("點一下打開孤島求生，睡眠模式就會開始守護", "Tap to open Island Survival and sleep mode starts guarding"))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java).notify(MISSED_ID, n) }
    }
}
