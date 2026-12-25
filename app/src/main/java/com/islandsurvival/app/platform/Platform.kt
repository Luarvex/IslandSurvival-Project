package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.tr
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
import com.islandsurvival.app.MainActivity
import com.islandsurvival.app.R
import com.islandsurvival.app.domain.TimeReading
import com.islandsurvival.app.domain.TimeSource
import com.islandsurvival.app.domain.UsageEventType
import com.islandsurvival.app.domain.UsageSample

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

    /**
     * 1.0.0: each app's time on screen in [startMs, endMs] (封印加成's most-used apps). Null when
     * access is missing. Only package names and totals are read.
     */
    fun foregroundTotals(startMs: Long, endMs: Long): Map<String, Long>? {
        if (!hasAccess()) return null
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            usm.queryAndAggregateUsageStats(startMs, endMs)
                .mapValues { it.value.totalTimeInForeground }
                .filterValues { it > 0 }
        } catch (_: SecurityException) {
            null
        }
    }

    /** Human-readable dump of what the OS reported for a window, for debugging on real devices. */
    fun diagnose(packages: Set<String>, startMs: Long, endMs: Long): List<String> {
        val fmt = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
        val out = mutableListOf<String>()
        out += tr("使用情況存取：", "Usage access: ") + if (hasAccess()) tr("已授權", "granted") else tr("未授權", "not granted")
        out += tr("查詢時間：${fmt.format(java.util.Date(startMs))} – ${fmt.format(java.util.Date(endMs))}", "Window: ${fmt.format(java.util.Date(startMs))} – ${fmt.format(java.util.Date(endMs))}")
        if (!hasAccess()) return out
        try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val events = usm.queryEvents(startMs, endMs)
            if (events == null) {
                out += tr("系統回傳 null", "The system returned null")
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
            out += tr("系統回報前景／背景事件共 $total 筆", "$total foreground/background events from the system")
            if (packages.isEmpty()) out += tr("黑名單是空的", "The sealed list is empty")
            packages.forEach { p -> out += tr("封印 $p：前景 ${fg[p] ?: 0} 次、背景 ${bg[p] ?: 0} 次", "Sealed $p: foreground ${fg[p] ?: 0}, background ${bg[p] ?: 0}") }
            out += tr("這段時間到過前景的 App：", "Apps in the foreground in this window:")
            firstSeen.entries.take(12).forEach { (p, t) -> out += "  ${fmt.format(java.util.Date(t))}  $p" }
        } catch (ex: SecurityException) {
            out += tr("查詢被拒絕：${ex.message}", "Query refused: ${ex.message}")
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
            // System apps can't be sealed, so they aren't offered (SystemAppRules).
            .filter { it.packageName != context.packageName && !SystemApps.isSystem(context, it.packageName) }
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
            NotificationChannel(CHANNEL_ID, tr("專注完成提醒", "Focus complete"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = if (com.islandsurvival.app.domain.Exp.on) tr("專注時間結束時提醒你", "Tells you when a focus session ends") else tr("專注時間結束時提醒你回島上結算（只有這一種通知）", "Tells you when a focus session ends so you can collect the rewards (the only notification of this kind)")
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
            .setContentTitle(tr("專注完成！", "Focus complete!"))
            .setContentText(if (com.islandsurvival.app.domain.Exp.on) tr("打開 App 看這次的結果", "Open the app to see how it went") else tr("回到島上領取這次的獎勵吧", "Head back to your island for this session’s rewards"))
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
        // The widgets' countdown says 完成！ until the app hands out the rewards.
        IslandWidget.updateAll(context)
    }
}

class DevPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("dev", Context.MODE_PRIVATE)

    /** UI tests only: start without the sign-in page. */
    val skipLogin: Boolean
        get() = prefs.getBoolean("skip_login", false)

    /** UI tests only: show the test tools without an Admin account (競賽版: admins only). */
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
        get() = prefs.getBoolean("dynamic_color", false) // amber unless the player turns Material You on (0.60.20)
        set(v) = prefs.edit().putBoolean("dynamic_color", v).apply()
    /** 語言: "system", "zh" or "en" ([com.islandsurvival.app.domain.LanguageChoice]). */
    var language: String
        get() = prefs.getString("language", "system") ?: "system"
        set(v) = prefs.edit().putString("language", v).apply()
    /** [com.islandsurvival.app.ui.ThemePalette] name used when dynamic colour is off. */
    var palette: String
        get() = prefs.getString("palette", "AMBER") ?: "AMBER"
        set(v) = prefs.edit().putString("palette", v).apply()

    /** 1.0.0: when 之後再說 hid the sign-in reminder on 今日 (0 = never; GuestBackupRules). */
    var guestBackupSnoozedMs: Long
        get() = prefs.getLong("guest_backup_snoozed", 0L)
        set(v) = prefs.edit().putLong("guest_backup_snoozed", v).apply()

    /** 1.0.0: the 島主月卡 subscription renews by itself (Google Play says so); false once cancelled. */
    var memberAutoRenew: Boolean
        get() = prefs.getBoolean("member_auto_renew", false)
        set(v) = prefs.edit().putBoolean("member_auto_renew", v).apply()

    /** 1.0.0: when the app last asked Google Play about the subscription (renewals). */
    var subscriptionSyncMs: Long
        get() = prefs.getLong("subscription_sync", 0L)
        set(v) = prefs.edit().putLong("subscription_sync", v).apply()

    /** 1.0.0: this player is in a 讀書室 (the app checks in while it is open). */
    var inStudyRoom: Boolean
        get() = prefs.getBoolean("in_study_room", false)
        set(v) = prefs.edit().putBoolean("in_study_room", v).apply()

    /** 1.0.0: this player is in a 團隊 (finished sessions go to its 副本). */
    var inTeam: Boolean
        get() = prefs.getBoolean("in_team", false)
        set(v) = prefs.edit().putBoolean("in_team", v).apply()

    /** 1.0.0: finished sessions still to send to the team's 副本: "startMs:minutes;…". */
    var raidQueue: String
        get() = prefs.getString("raid_queue", "") ?: ""
        set(v) = prefs.edit().putString("raid_queue", v).apply()

    /** 1.0.0: 群島月卡 purchases not started on the server yet ("token;token"). */
    var teamCardQueue: String
        get() = prefs.getString("team_card_queue", "") ?: ""
        set(v) = prefs.edit().putString("team_card_queue", v).apply()

    /** 1.0.0: raids whose opening story was already shown ("id;id;…", the last 30). */
    var raidStorySeen: String
        get() = prefs.getString("raid_story_seen", "") ?: ""
        set(v) = prefs.edit().putString("raid_story_seen", v).apply()

    /** 1.0.0: the limited raid a 副本券 is being bought for (provided right after the purchase). */
    var raidIntent: String
        get() = prefs.getString("raid_intent", "") ?: ""
        set(v) = prefs.edit().putString("raid_intent", v).apply()

    /** 1.0.0: 封印加成 fixed when a session started: "sessionId:percent|allHeavy|count". */
    var sealBoost: String
        get() = prefs.getString("seal_boost", "") ?: ""
        set(v) = prefs.edit().putString("seal_boost", v).apply()

    /** 1.0.0: the holiday greeting put away on 今日 ([com.islandsurvival.app.domain.Holiday.key]). */
    var holidayDismissed: String
        get() = prefs.getString("holiday_dismissed", "") ?: ""
        set(v) = prefs.edit().putString("holiday_dismissed", v).apply()

    /** 1.0.15: the 2027 new-year animation has been on screen ([com.islandsurvival.app.domain.NewYear2027]). */
    var newYear2027Seen: Boolean
        get() = prefs.getBoolean("new_year_2027_seen", false)
        set(v) = prefs.edit().putBoolean("new_year_2027_seen", v).apply()

    /** 1.0.0: the Monday (yyyy-mm-dd) of the week whose recap card was put away on 今日. */
    var recapDismissedWeek: String
        get() = prefs.getString("recap_dismissed", "") ?: ""
        set(v) = prefs.edit().putString("recap_dismissed", v).apply()

    /** 1.0.0: when the Google Play rating card was last asked for (0 = never; [com.islandsurvival.app.domain.ReviewRules]). */
    var reviewAskedMs: Long
        get() = prefs.getLong("review_asked", 0L)
        set(v) = prefs.edit().putLong("review_asked", v).apply()

    var sound: Boolean
        get() = prefs.getBoolean("sound", true)
        set(v) = prefs.edit().putBoolean("sound", v).apply()

    /** When 度假模式 was turned on here (0 = off, or turned on on another phone). */
    var vacationSinceMs: Long
        get() = prefs.getLong("vacation_since", 0L)
        set(v) = prefs.edit().putLong("vacation_since", v).apply()

    /** The 8-bit background music ([Music]). */
    var music: Boolean
        get() = prefs.getBoolean("music", true)
        set(v) = prefs.edit().putBoolean("music", v).apply()

    /** The island's name, chosen by the player ("" = not named yet). */
    var islandName: String
        get() = prefs.getString("island_name", "") ?: ""
        set(v) = prefs.edit().putString("island_name", v).apply()

    /** Story chapters already shown ([com.islandsurvival.app.domain.StoryChapter] names). */
    var storySeen: Set<String>
        get() = prefs.getStringSet("story_seen", emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet("story_seen", v).apply()

    /** The 信箱 ([com.islandsurvival.app.domain.InboxMessage] list as JSON). */
    var inbox: List<com.islandsurvival.app.domain.InboxMessage>
        get() = runCatching {
            val a = org.json.JSONArray(prefs.getString("inbox", "[]") ?: "[]")
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                val kind = runCatching { com.islandsurvival.app.domain.InboxKind.valueOf(o.optString("kind")) }.getOrNull() ?: return@mapNotNull null
                com.islandsurvival.app.domain.InboxMessage(o.optString("id"), kind, o.optString("title"), o.optString("body"), o.optLong("at"), o.optBoolean("read"))
            }
        }.getOrDefault(emptyList())
        set(v) {
            val a = org.json.JSONArray()
            v.forEach { m ->
                a.put(org.json.JSONObject().put("id", m.id).put("kind", m.kind.name).put("title", m.title).put("body", m.body).put("at", m.atMs).put("read", m.read))
            }
            prefs.edit().putString("inbox", a.toString()).apply()
        }

    /** Announcements already confirmed in their pop-up (ids). */
    var announcementsSeen: Set<String>
        get() = prefs.getStringSet("announcements_seen", emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet("announcements_seen", v).apply()

    /** Announcements confirmed here but not yet counted on the server (sent at the next sync). */
    /** 0.81.8: social notices already put in the 信箱 (friend requests, board messages...), so each comes once. */
    var noticeSeen: Set<String>
        get() = prefs.getStringSet("notice_seen", emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet("notice_seen", v).apply()

    /** 0.81.8: the first look at friends and the board was taken (what was there then isn't news). */
    var socialSeeded: Boolean
        get() = prefs.getBoolean("social_seeded", false)
        set(v) = prefs.edit().putBoolean("social_seeded", v).apply()

    var announcementConfirmsUnsent: Set<String>
        get() = prefs.getStringSet("announcement_confirms_unsent", emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet("announcement_confirms_unsent", v).apply()

    /** 信箱 messages the player deleted (ids), so an announcement doesn't come back on the next sync. */
    var inboxDeleted: Set<String>
        get() = prefs.getStringSet("inbox_deleted", emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet("inbox_deleted", v).apply()

    /**
     * Send crashes anonymously the next time the app starts. The first-launch setup asks
     * (0.70.1) and nothing is sent before the player agrees there; it can be changed in
     * 設定 → 關於. Players who set the app up before it asked keep the old default, on.
     */
    var crashUpload: Boolean
        get() = prefs.getBoolean("crash_upload", onboarded)
        set(v) = prefs.edit().putBoolean("crash_upload", v).apply()

    /** Crash files already sent. */
    var crashesSent: Set<String>
        get() = prefs.getStringSet("crashes_sent", emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet("crashes_sent", v).apply()

    /** The friend a paid gift is being bought for ("friendId|KIND|name"), until it is granted. */
    var giftIntent: String
        get() = prefs.getString("gift_intent", "") ?: ""
        set(v) = prefs.edit().putString("gift_intent", v).apply()

    /** The island owner's look ([com.islandsurvival.app.domain.Avatar.encode]); "" = default. */
    var avatar: String
        get() = prefs.getString("avatar", "") ?: ""
        set(v) = prefs.edit().putString("avatar", v).apply()

    /** Paid gifts bought but not yet on the server ("friendId|KIND|token"); sent again until they go through. */
    var pendingGifts: Set<String>
        get() = prefs.getStringSet("pending_gifts", emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet("pending_gifts", v).apply()
    /** The session that is a 星期一礦坑 run (0.80.21), so the running screen shows it as one; 0 = none. */
    var mineSessionId: Long
        get() = prefs.getLong("mine_session_id", 0L)
        set(v) = prefs.edit().putLong("mine_session_id", v).apply()

    /** The highest friendship level among the player's friends, as last read (0.80.20: 友誼加成 offline too). */
    var bestBondLevel: Int
        get() = prefs.getInt("best_bond_level", 0)
        set(v) = prefs.edit().putInt("best_bond_level", v).apply()

    /** The player's own focus subcategories, JSON {"STUDY":["數學","英文"]} (0.80.3). */
    var focusSubs: String
        get() = prefs.getString("focus_subs", "") ?: ""
        set(v) = prefs.edit().putString("focus_subs", v).apply()

    /** The tag picked for the next focus session ([com.islandsurvival.app.domain.FocusTag] name); "" = none. */
    var focusTag: String
        get() = prefs.getString("focus_tag", "") ?: ""
        set(v) = prefs.edit().putString("focus_tag", v).apply()

    /** Evening reminder ("今天還差 N 分鐘"); off by default. */
    var eveningReminder: Boolean
        get() = prefs.getBoolean("evening_reminder", false)
        set(v) = prefs.edit().putBoolean("evening_reminder", v).apply()

    /** When the evening reminder fires, in minutes after midnight. */
    var eveningMinute: Int
        get() = prefs.getInt("evening_minute", com.islandsurvival.app.domain.EveningReminder.DEFAULT_MINUTE)
        set(v) = prefs.edit().putInt("evening_minute", v).apply()


    /** Hunger reminders (島嶼提醒 channel); on by default. */
    var hungerReminder: Boolean
        get() = prefs.getBoolean("hunger_reminder", true)
        set(v) = prefs.edit().putBoolean("hunger_reminder", v).apply()

    /** The first-time tour has been seen (or skipped). */
    /** 0.80.11: already asked for 「鬧鐘與提醒」 for sleep mode (asked once, then only on request). */
    var sleepAlarmAsked: Boolean
        get() = prefs.getBoolean("sleep_alarm_asked", false)
        set(v) = prefs.edit().putBoolean("sleep_alarm_asked", v).apply()

    var tutorialDone: Boolean
        get() = prefs.getBoolean("tutorial_done", false)
        set(v) = prefs.edit().putBoolean("tutorial_done", v).apply()

    /** The server's tutorial generation last played here (docs/supabase/tutorial.sql). */
    var tutorialGeneration: Int
        get() = prefs.getInt("tutorial_generation", 0)
        set(v) = prefs.edit().putInt("tutorial_generation", v).apply()

    /**
     * 0.85.2: the furthest tutorial step reached (TutorialStep's order; −1: none). It travels in
     * the cloud save, so the admins can see where new players stop (admin_tutorial_funnel).
     */
    var tutorialReached: Int
        get() = prefs.getInt("tutorial_reached", -1)
        set(v) = prefs.edit().putInt("tutorial_reached", v).apply()

    // 0.85.2: kept on this phone only (not in the cloud save): the admins' events and this
    // account's ban, as last read from the server, so they still hold offline.
    private val ops = context.applicationContext.getSharedPreferences("ops", Context.MODE_PRIVATE)

    var liveEventsJson: String
        get() = ops.getString("live_events", "[]") ?: "[]"
        set(v) = ops.edit().putString("live_events", v).apply()

    /** 1.0.0: the day-2 reminder has fired (or its time has passed). */
    var day2Done: Boolean
        get() = prefs.getBoolean("day2_done", false)
        set(v) = prefs.edit().putBoolean("day2_done", v).apply()

    /** 1.0.0: the last day the app was opened (回歸獎勵's fallback when the server can't say). */
    var lastOpenDay: String?
        get() = prefs.getString("last_open_day", null)
        set(v) = prefs.edit().putString("last_open_day", v).apply()

    /** 1.0.0: the pass themes this month and next, as last read from the server. */
    var passThemesJson: String
        get() = ops.getString("pass_themes", "[]") ?: "[]"
        set(v) = ops.edit().putString("pass_themes", v).apply()

    /** 1.0.0: the passes set on the admin site (this month, next, special ones), as last read from the server. */
    var passSeasonsJson: String
        get() = ops.getString("pass_seasons", "[]") ?: "[]"
        set(v) = ops.edit().putString("pass_seasons", v).apply()

    /** The special pass 豪華版 is being bought for, until it is granted. */
    var specialPassIntent: String
        get() = prefs.getString("special_pass_intent", "") ?: ""
        set(v) = prefs.edit().putString("special_pass_intent", v).apply()

    var banJson: String
        get() = ops.getString("ban", "") ?: ""
        set(v) = ops.edit().putString("ban", v).apply()

    /** 無限資源 is on for this admin account (管理後台 → App 設定), as last read. */
    var unlimited: Boolean
        get() = ops.getBoolean("unlimited", false)
        set(v) = ops.edit().putBoolean("unlimited", v).apply()

    /** The balances from before 無限資源 was switched on ([com.islandsurvival.app.domain.UnlimitedSnapshot]); travels with the save. */
    var unlimitedSnapshot: String
        get() = prefs.getString("unlimited_snapshot", "") ?: ""
        set(v) = prefs.edit().putString("unlimited_snapshot", v).apply()

    /** The tutorial generation whose practice focus has been paid (−1: none yet). */
    var tutorialFocusGeneration: Int
        get() = prefs.getInt("tutorial_focus_generation", -1)
        set(v) = prefs.edit().putInt("tutorial_focus_generation", v).apply()

    /** The player's messages on 阿潮's board and his replies (JSON, [com.islandsurvival.app.domain.NpcBoard]). */
    var npcBoard: String
        get() = prefs.getString("npc_board", "[]") ?: "[]"
        set(v) = prefs.edit().putString("npc_board", v).apply()

    /** Buildings the player put on 阿潮's island. */
    var npcHelped: String
        get() = prefs.getString("npc_helped", "") ?: ""
        set(v) = prefs.edit().putString("npc_helped", v).apply()

    /** 天氣 (0.82.4): the city whose weather the island shows ([com.islandsurvival.app.domain.TwCity] name; "" = off). */
    var weatherCity: String
        get() = prefs.getString("weather_city", "") ?: ""
        set(v) = prefs.edit().putString("weather_city", v).apply()

    /** The player has answered the one-time 「選城市」 question (picked a city or said no). */
    var weatherAsked: Boolean
        get() = prefs.getBoolean("weather_asked", false)
        set(v) = prefs.edit().putBoolean("weather_asked", v).apply()

    /** The last reading: what it was ([com.islandsurvival.app.domain.Weather] name; "" = none), when, and for which city. */
    var weatherKind: String
        get() = prefs.getString("weather_kind", "") ?: ""
        set(v) = prefs.edit().putString("weather_kind", v).apply()
    var weatherAtMs: Long
        get() = prefs.getLong("weather_at", 0L)
        set(v) = prefs.edit().putLong("weather_at", v).apply()
    var weatherCodeCity: String
        get() = prefs.getString("weather_code_city", "") ?: ""
        set(v) = prefs.edit().putString("weather_code_city", v).apply()

    /** False until the first-launch permission setup has been finished or skipped. */
    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(v) = prefs.edit().putBoolean("onboarded", v).apply()
}
