package com.islandrebirth.app.platform

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.islandrebirth.app.MainActivity
import com.islandrebirth.app.R
import com.islandrebirth.app.domain.TimeReading
import com.islandrebirth.app.domain.TimeSource
import com.islandrebirth.app.domain.UsageEventType
import com.islandrebirth.app.domain.UsageSample

class AndroidTimeSource(private val context: Context) : TimeSource {
    override fun now(): TimeReading = TimeReading(
        wallMs = System.currentTimeMillis(),
        elapsedMs = SystemClock.elapsedRealtime(),
        bootCount = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1),
    )
}

/** Wraps UsageStatsManager. Every call degrades gracefully when access is missing. */
class UsageAccess(private val context: Context) {

    fun hasAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    fun settingsIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Foreground/background events for [packages] in [startMs, endMs]. Returns null when access
     * is unavailable. Only package names and timestamps are read — never content.
     */
    fun query(packages: Set<String>, startMs: Long, endMs: Long): List<UsageSample>? {
        if (!hasAccess()) return null
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val events = usm.queryEvents(startMs, endMs) ?: return null
            val out = mutableListOf<UsageSample>()
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                if (e.packageName !in packages) continue
                when (e.eventType) {
                    EVENT_RESUMED -> out += UsageSample(e.packageName, UsageEventType.FOREGROUND, e.timeStamp)
                    EVENT_PAUSED -> out += UsageSample(e.packageName, UsageEventType.BACKGROUND, e.timeStamp)
                }
            }
            out
        } catch (_: SecurityException) {
            null
        }
    }

    /** Human-readable dump of what the OS reported for a window, for debugging on real devices. */
    fun diagnose(packages: Set<String>, startMs: Long, endMs: Long): List<String> {
        val fmt = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
        val out = mutableListOf<String>()
        out += "使用情況存取：" + if (hasAccess()) "已授權" else "未授權"
        out += "查詢時間：${fmt.format(java.util.Date(startMs))} – ${fmt.format(java.util.Date(endMs))}"
        if (!hasAccess()) return out
        try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val events = usm.queryEvents(startMs, endMs)
            if (events == null) {
                out += "系統回傳 null"
                return out
            }
            val e = UsageEvents.Event()
            var total = 0
            val fg = HashMap<String, Int>()
            val bg = HashMap<String, Int>()
            val firstSeen = LinkedHashMap<String, Long>()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                when (e.eventType) {
                    EVENT_RESUMED -> {
                        total++
                        fg[e.packageName] = (fg[e.packageName] ?: 0) + 1
                        firstSeen.putIfAbsent(e.packageName, e.timeStamp)
                    }
                    EVENT_PAUSED -> {
                        total++
                        bg[e.packageName] = (bg[e.packageName] ?: 0) + 1
                    }
                }
            }
            out += "系統回報前景／背景事件共 $total 筆"
            if (packages.isEmpty()) out += "黑名單是空的"
            packages.forEach { p -> out += "封印 $p：前景 ${fg[p] ?: 0} 次、背景 ${bg[p] ?: 0} 次" }
            out += "這段時間到過前景的 App："
            firstSeen.entries.take(12).forEach { (p, t) -> out += "  ${fmt.format(java.util.Date(t))}  $p" }
        } catch (ex: SecurityException) {
            out += "查詢被拒絕：${ex.message}"
        }
        return out
    }

    private companion object {
        // ACTIVITY_RESUMED / ACTIVITY_PAUSED (same values as the older MOVE_TO_* constants).
        const val EVENT_RESUMED = 1
        const val EVENT_PAUSED = 2
    }
}

data class InstalledApp(val packageName: String, val label: String, val icon: Bitmap?, val suggested: Boolean)

object InstalledApps {
    /** Commonly distracting apps, shown first as suggestions. */
    val SUGGESTED = setOf(
        "com.instagram.android",
        "com.instagram.barcelona", // Threads
        "com.facebook.katana",
        "com.zhiliaoapp.musically", // TikTok
        "com.ss.android.ugc.trill",
        "com.google.android.youtube",
        "com.twitter.android",
        "com.reddit.frontpage",
        "com.netflix.mediaclient",
        "tv.twitch.android.app",
        "com.dcard.freedom",
        "com.snapchat.android",
        "com.pinterest",
    )

    /** Readable names for common apps, used when the app itself can't be looked up. */
    private val KNOWN_NAMES = mapOf(
        "com.instagram.android" to "Instagram",
        "com.instagram.barcelona" to "Threads",
        "com.facebook.katana" to "Facebook",
        "com.facebook.orca" to "Messenger",
        "com.zhiliaoapp.musically" to "TikTok",
        "com.ss.android.ugc.trill" to "TikTok",
        "com.google.android.youtube" to "YouTube",
        "com.twitter.android" to "X",
        "com.reddit.frontpage" to "Reddit",
        "com.netflix.mediaclient" to "Netflix",
        "tv.twitch.android.app" to "Twitch",
        "com.dcard.freedom" to "Dcard",
        "com.snapchat.android" to "Snapchat",
        "com.pinterest" to "Pinterest",
        "jp.naver.line.android" to "LINE",
        "com.discord" to "Discord",
        "com.whatsapp" to "WhatsApp",
        "com.android.chrome" to "Chrome",
    )

    /**
     * The name the user sees for an app, never the package name: the installed app's label,
     * else a known name, else the last part of the package made readable ("youtube" → "Youtube").
     */
    fun labelOf(context: Context, packageName: String): String {
        val pm = context.packageManager
        val installed = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString() }.getOrNull()
        if (!installed.isNullOrBlank() && installed != packageName) return installed
        KNOWN_NAMES[packageName]?.let { return it }
        val part = packageName.split('.').lastOrNull { it.isNotBlank() && it !in setOf("android", "app", "mobile") }
            ?: packageName.substringAfterLast('.')
        return part.replaceFirstChar { it.uppercase() }
    }

    fun load(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val sizePx = (40 * context.resources.displayMetrics.density).toInt()
        return pm.queryIntentActivities(intent, 0)
            .asSequence()
            .map { it.activityInfo }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { info ->
                InstalledApp(
                    packageName = info.packageName,
                    label = info.loadLabel(pm).toString(),
                    icon = runCatching { info.loadIcon(pm).toBitmap(sizePx, sizePx) }.getOrNull(),
                    suggested = info.packageName in SUGGESTED,
                )
            }
            .sortedWith(compareBy({ !it.suggested }, { it.label.lowercase() }))
            .toList()
    }
}

object FocusNotifications {
    const val CHANNEL_ID = "focus"
    private const val NOTIFICATION_ID = 1001
    private const val REQUEST_CODE = 2001

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "專注完成提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "專注時間結束時提醒你回島上結算（只有這一種通知）"
            },
        )
    }

    fun canNotify(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED)

    private fun alarmIntent(context: Context) = PendingIntent.getBroadcast(
        context, REQUEST_CODE, Intent(context, FocusAlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /**
     * Inexact-while-idle alarm: needs no exact-alarm permission, may be delayed a few minutes
     * by Doze. The timer itself never depends on it.
     */
    fun scheduleCompletion(context: Context, atWallMs: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atWallMs, alarmIntent(context))
    }

    fun cancelCompletion(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context))
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun showCompleted(context: Context) {
        if (!canNotify(context)) return
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("專注完成！")
            .setContentText("回到島上領取這次的獎勵吧")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call — ignore.
        }
    }
}

class FocusAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        FocusNotifications.showCompleted(context)
    }
}

class DevPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("dev", Context.MODE_PRIVATE)

    /** The test tools card in settings is hidden until the version line is tapped seven times. */
    var toolsVisible: Boolean
        get() = prefs.getBoolean("tools_visible", false)
        set(v) = prefs.edit().putBoolean("tools_visible", v).apply()
    var shortSessions: Boolean
        get() = prefs.getBoolean("short_sessions", false)
        set(v) = prefs.edit().putBoolean("short_sessions", v).apply()

    fun clear() = prefs.edit().clear().apply()
}

/** Appearance, sound and first-launch settings. Kept apart from [DevPrefs] so "clear all data" does not reset them. */
class UiPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ui", Context.MODE_PRIVATE)
    var dynamicColor: Boolean
        get() = prefs.getBoolean("dynamic_color", true)
        set(v) = prefs.edit().putBoolean("dynamic_color", v).apply()
    /** [com.islandrebirth.app.ui.ThemePalette] name used when dynamic colour is off. */
    var palette: String
        get() = prefs.getString("palette", "AMBER") ?: "AMBER"
        set(v) = prefs.edit().putString("palette", v).apply()

    var sound: Boolean
        get() = prefs.getBoolean("sound", true)
        set(v) = prefs.edit().putBoolean("sound", v).apply()

    /** The tag picked for the next focus session ([com.islandrebirth.app.domain.FocusTag] name); "" = none. */
    var focusTag: String
        get() = prefs.getString("focus_tag", "") ?: ""
        set(v) = prefs.edit().putString("focus_tag", v).apply()

    /** Evening reminder ("今天還差 N 分鐘"); off by default. */
    var eveningReminder: Boolean
        get() = prefs.getBoolean("evening_reminder", false)
        set(v) = prefs.edit().putBoolean("evening_reminder", v).apply()

    /** When the evening reminder fires, in minutes after midnight. */
    var eveningMinute: Int
        get() = prefs.getInt("evening_minute", com.islandrebirth.app.domain.EveningReminder.DEFAULT_MINUTE)
        set(v) = prefs.edit().putInt("evening_minute", v).apply()

    /** Focus cycle settings for the next start: rounds (1 = off) and break minutes. */
    var cycleRounds: Int
        get() = prefs.getInt("cycle_rounds", 1)
        set(v) = prefs.edit().putInt("cycle_rounds", v).apply()
    var cycleBreak: Int
        get() = prefs.getInt("cycle_break", com.islandrebirth.app.domain.CycleRules.DEFAULT_BREAK)
        set(v) = prefs.edit().putInt("cycle_break", v).apply()

    /** The cycle in progress ("rounds,minutes,break,done,breakUntilMs"), or null. */
    var cycle: com.islandrebirth.app.domain.FocusCycle?
        get() = prefs.getString("cycle_state", null)?.split(',')?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 5 }?.let {
            com.islandrebirth.app.domain.FocusCycle(it[0].toInt(), it[1].toInt(), it[2].toInt(), it[3].toInt(), it[4])
        }
        set(c) = prefs.edit().apply {
            if (c == null) remove("cycle_state")
            else putString("cycle_state", "${c.rounds},${c.minutes},${c.breakMinutes},${c.done},${c.breakUntilMs}")
        }.apply()

    /** Hunger reminders (島嶼提醒 channel); on by default. */
    var hungerReminder: Boolean
        get() = prefs.getBoolean("hunger_reminder", true)
        set(v) = prefs.edit().putBoolean("hunger_reminder", v).apply()

    /** The first-time tour has been seen (or skipped). */
    var tutorialDone: Boolean
        get() = prefs.getBoolean("tutorial_done", false)
        set(v) = prefs.edit().putBoolean("tutorial_done", v).apply()

    /** False until the first-launch permission setup has been finished or skipped. */
    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(v) = prefs.edit().putBoolean("onboarded", v).apply()
}
