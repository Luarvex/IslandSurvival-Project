package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.tr
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.islandsurvival.app.MainActivity
import com.islandsurvival.app.R
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.toDomain
import com.islandsurvival.app.domain.EveningReminder
import com.islandsurvival.app.domain.HungerOutlook
import com.islandsurvival.app.domain.StreakRules
import java.time.ZoneId
import com.islandsurvival.app.domain.HungerRules
import com.islandsurvival.app.domain.Progression
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Island reminders (their own notification channel, separate from "focus finished"):
 * - hunger: once when the island starts starving, a warning about 3 hours before starvation would
 *   empty its HP (1.0.0), and once more shortly before. Both are computed from the saved state and re-checked when the alarm fires, so a
 *   session or a meal in between silences them. Paused while a focus session runs.
 * - day 2 (1.0.0): once, the evening after the first day, if nothing was focused that day.
 * - evening (off by default): at the chosen time, "today you're N minutes short", only when the
 *   daily goal isn't reached and it isn't a vacation day.
 *
 * Alarms are inexact (no exact-alarm permission); a few minutes late is fine.
 */
object Reminders {
    const val CHANNEL_ID = "reminders"
    internal const val ACTION_HUNGER_FULL = "com.islandsurvival.app.reminder.HUNGER_FULL"
    internal const val ACTION_HUNGER_DANGER = "com.islandsurvival.app.reminder.HUNGER_DANGER"
    private const val NOTIFICATION_HUNGER = 1101
    private const val RC_HUNGER_FULL = 2101
    private const val RC_HUNGER_DANGER = 2102
    internal const val ACTION_EVENING = "com.islandsurvival.app.reminder.EVENING"
    private const val NOTIFICATION_EVENING = 1102
    private const val RC_EVENING = 2103
    internal const val ACTION_HUNGER_WARN = "com.islandsurvival.app.reminder.HUNGER_WARN"
    private const val RC_HUNGER_WARN = 2104
    internal const val ACTION_DAY2 = "com.islandsurvival.app.reminder.DAY2"
    private const val NOTIFICATION_DAY2 = 1103
    private const val RC_DAY2 = 2105
    internal const val ACTION_STUDY_END = "com.islandsurvival.app.reminder.STUDY_END"
    internal const val NOTIFICATION_STUDY_END = 1104
    private const val RC_STUDY_END = 2106
    /** In the prefs "study" (ExpStore): when the last questionnaire is due; 0 = none, or answered. */
    const val KEY_STUDY_END = "post_due"

    internal const val ACTION_STUDY_TOLD = "com.islandsurvival.app.reminder.STUDY_TOLD"
    internal const val NOTIFICATION_STUDY_TOLD = 1105
    private const val RC_STUDY_TOLD = 2107
    /** In the prefs "study": when to say that the study is explained now; 0 = never, or already read. */
    const val KEY_STUDY_TOLD = "told_at"

    /** The second hunger reminder comes this long before HP would run out. */
    const val DANGER_LEAD_MS = 30 * 60_000L
    /** 1.0.0: an earlier warning, this long before HP would run out (one more chance to save it). */
    const val WARN_LEAD_MS = 3 * 3_600_000L
    /** Day-2 reminder: the evening after the first day, when nothing was focused that day. */
    const val DAY2_HOUR = com.islandsurvival.app.domain.Day2Reminder.HOUR
    private const val SLACK_MS = 5 * 60_000L

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            if (com.islandsurvival.app.domain.Exp.on) NotificationChannel(CHANNEL_ID, tr("實驗通知", "Study"), NotificationManager.IMPORTANCE_DEFAULT)
            else NotificationChannel(CHANNEL_ID, tr("島嶼提醒", "Island reminders"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = tr("土地貧瘠、晚間目標的提醒；可以在設定裡關掉", "When the land goes barren, and the evening goal reminder. Can be turned off in Settings")
            },
        )
    }

    private fun pending(context: Context, action: String, rc: Int) = PendingIntent.getBroadcast(
        context, rc, Intent(context, ReminderReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun cancelHunger(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(pending(context, ACTION_HUNGER_FULL, RC_HUNGER_FULL))
        am.cancel(pending(context, ACTION_HUNGER_DANGER, RC_HUNGER_DANGER))
        am.cancel(pending(context, ACTION_HUNGER_WARN, RC_HUNGER_WARN))
    }

    /** Removes a hunger notification already shown (the player is back on the island). */
    fun dismissHunger(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_HUNGER)
    }

    /** The island's hunger outlook from the saved state, or null when no reminder applies now. */
    private suspend fun outlook(context: Context, nowMs: Long): Pair<HungerOutlook, Int>? = withContext(Dispatchers.IO) {
        val dao = GameDatabase.get(context).dao()
        if (dao.activeSession() != null) return@withContext null // hunger is paused while focusing
        val p = dao.player()?.toDomain() ?: return@withContext null
        if (com.islandsurvival.app.domain.VacationRules.on(p.restUntilMs)) return@withContext null // 度假模式: no hunger
        val level = Progression.levelFor(p.xp)
        val defense = com.islandsurvival.app.domain.Defense.percent(
            com.islandsurvival.app.domain.Defense.of(dao.buildings().mapNotNull { it.toDomain()?.type }, dao.tiles().count { it.owned }),
        )
        HungerRules.outlook(p.hunger, p.hp, nowMs, level, p.restUntilMs, p.subscribed(nowMs), p.hungerCapBonus, defense) to p.hp
    }

    /** Re-plans the hunger alarms from the saved state (call after anything that changes hunger). */
    suspend fun rescheduleHunger(context: Context, nowMs: Long = System.currentTimeMillis()) {
        cancelHunger(context)
        if (com.islandsurvival.app.domain.Exp.on || !UiPrefs(context).hungerReminder) return
        val (o, hp) = outlook(context, nowMs) ?: return
        val am = context.getSystemService(AlarmManager::class.java)
        if (o.fullAtMs > nowMs + 60_000L) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, o.fullAtMs, pending(context, ACTION_HUNGER_FULL, RC_HUNGER_FULL))
        }
        val warnAt = o.zeroHpAtMs - WARN_LEAD_MS
        // Only when it comes well after the island starts starving (not on top of that reminder).
        if (hp > 0 && warnAt > nowMs + 60_000L && warnAt > o.fullAtMs + SLACK_MS) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, warnAt, pending(context, ACTION_HUNGER_WARN, RC_HUNGER_WARN))
        }
        val dangerAt = o.zeroHpAtMs - DANGER_LEAD_MS
        if (hp > 0 && dangerAt > nowMs + 60_000L) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dangerAt, pending(context, ACTION_HUNGER_DANGER, RC_HUNGER_DANGER))
        }
    }

    /**
     * The day-2 reminder (1.0.0): once, at [DAY2_HOUR] on the day after the island was made, unless
     * the player already focused that day. Planned at every start until it has fired.
     */
    suspend fun scheduleDay2(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val prefs = UiPrefs(context)
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending(context, ACTION_DAY2, RC_DAY2)
        am.cancel(pi)
        if (com.islandsurvival.app.domain.Exp.on || prefs.day2Done) return
        val created = withContext(Dispatchers.IO) { GameDatabase.get(context).dao().player()?.toDomain()?.createdAtMs } ?: return
        val at = com.islandsurvival.app.domain.Day2Reminder.at(created, ZoneId.systemDefault())
        if (at <= nowMs) { prefs.day2Done = true; return }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    /** The study's last questionnaire: a notification when their 21 days are over, then daily until it's answered. */
    fun scheduleStudyEnd(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending(context, ACTION_STUDY_END, RC_STUDY_END)
        am.cancel(pi)
        val due = if (com.islandsurvival.app.domain.Exp.on) studyEnd(context) else 0L
        if (due == 0L) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_STUDY_END)
            return
        }
        com.islandsurvival.app.domain.Exp.remindAt(due, nowMs)?.let { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it, pi) }
    }

    /** Once everyone has finished, the app explains the whole study: one notification on that day. */
    fun scheduleStudyTold(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending(context, ACTION_STUDY_TOLD, RC_STUDY_TOLD)
        am.cancel(pi)
        val at = if (com.islandsurvival.app.domain.Exp.on) studyTold(context) else 0L
        if (at == 0L) NotificationManagerCompat.from(context).cancel(NOTIFICATION_STUDY_TOLD)
        else if (at > nowMs) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun studyTold(context: Context): Long = context.getSharedPreferences("study", Context.MODE_PRIVATE).getLong(KEY_STUDY_TOLD, 0L)

    private fun onStudyTold(context: Context, nowMs: Long) {
        val at = studyTold(context)
        if (at != 0L && nowMs >= at) show(context, tr("實驗的完整說明出來了", "The study is explained now"), tr("打開 App 看看我們在研究什麼，謝謝你的參加", "Open the app to see what we were studying. Thank you for taking part"), NOTIFICATION_STUDY_TOLD)
    }

    private fun studyEnd(context: Context): Long = context.getSharedPreferences("study", Context.MODE_PRIVATE).getLong(KEY_STUDY_END, 0L)

    private suspend fun onStudyEnd(context: Context, nowMs: Long) {
        val due = studyEnd(context)
        // Not in the middle of a session; the questionnaire opens by itself after it.
        val focusing = withContext(Dispatchers.IO) { GameDatabase.get(context).dao().activeSession() != null }
        if (due != 0L && nowMs >= due && !focusing) {
            show(context, tr("${com.islandsurvival.app.domain.Exp.STUDY_DAYS} 天的實驗結束了", "The ${com.islandsurvival.app.domain.Exp.STUDY_DAYS} days are over"), tr("請點這裡填寫最後一份問卷，大約 5 分鐘", "Tap to fill in the last questionnaire, about 5 minutes"), NOTIFICATION_STUDY_END)
        }
        scheduleStudyEnd(context, nowMs)
    }

    private suspend fun onDay2(context: Context, nowMs: Long) {
        val prefs = UiPrefs(context)
        if (prefs.day2Done) return
        prefs.day2Done = true
        val zone = ZoneId.systemDefault()
        val today = EveningReminder.dayOf(nowMs, zone)
        val focused = withContext(Dispatchers.IO) {
            val dao = GameDatabase.get(context).dao()
            if (dao.activeSession() != null) return@withContext true
            (dao.player()?.toDomain()?.rolledTo(today)?.focusMinutesToday ?: 0) > 0
        }
        if (!focused) show(context, tr("你的小島在等你", "Your island is waiting"), tr("今天專注 15 分鐘，島上就會長出新東西", "Focus for 15 minutes today and something new will grow on your island"), NOTIFICATION_DAY2)
    }

    /** Plans the next evening reminder (or cancels it when switched off). */
    fun rescheduleEvening(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending(context, ACTION_EVENING, RC_EVENING)
        am.cancel(pi)
        val prefs = UiPrefs(context)
        if (com.islandsurvival.app.domain.Exp.on || !prefs.eveningReminder) return
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, EveningReminder.nextAt(nowMs, prefs.eveningMinute, ZoneId.systemDefault()), pi)
    }

    private suspend fun onEvening(context: Context, nowMs: Long) {
        val zone = ZoneId.systemDefault()
        val today = EveningReminder.dayOf(nowMs, zone)
        val text = withContext(Dispatchers.IO) {
            val dao = GameDatabase.get(context).dao()
            if (dao.activeSession() != null) return@withContext null
            val p = dao.player()?.toDomain()?.rolledTo(today) ?: return@withContext null
            if (com.islandsurvival.app.domain.VacationRules.on(p.restUntilMs)) return@withContext null // on vacation: no nagging
            EveningReminder.message(p.focusMinutesToday, p.dailyGoalMinutes, dao.ledgerKeyCount(StreakRules.vacationKey(today)) > 0)
        }
        if (text != null) show(context, tr("今天的目標", "Today’s goal"), text, NOTIFICATION_EVENING)
        rescheduleEvening(context, nowMs + 60_000L)
    }

    internal suspend fun onAlarm(context: Context, action: String?) {
        val now = System.currentTimeMillis()
        if (com.islandsurvival.app.domain.Exp.on) { // the same for every group: only the last questionnaire
            if (action == ACTION_STUDY_END) onStudyEnd(context, now)
            if (action == ACTION_STUDY_TOLD) onStudyTold(context, now)
            return
        }
        when (action) {
            ACTION_EVENING -> {
                if (UiPrefs(context).eveningReminder) onEvening(context, now)
                return
            }
            ACTION_DAY2 -> {
                onDay2(context, now)
                return
            }
        }
        if (!UiPrefs(context).hungerReminder) return
        val (o, hp) = outlook(context, now) ?: return
        when (action) {
            ACTION_HUNGER_FULL ->
                if (o.fullAtMs <= now + SLACK_MS && hp > 0) {
                    show(context, tr("土地貧瘠了", "Your land is going barren"), tr("完成一場專注就能補充土地養分", "Finish a focus session to feed the soil"), NOTIFICATION_HUNGER)
                }
            ACTION_HUNGER_WARN ->
                if (hp > 0 && o.zeroHpAtMs - now <= WARN_LEAD_MS + SLACK_MS && o.zeroHpAtMs - now > DANGER_LEAD_MS) {
                    val hours = ((o.zeroHpAtMs - now + 1_800_000L) / 3_600_000L).coerceAtLeast(1)
                    show(context, tr("HP 快見底了", "HP is running low"), tr("大約 $hours 小時後 HP 會歸零，專注一下就能救回來", "HP hits 0 in about $hours h; a short focus session saves it"), NOTIFICATION_HUNGER)
                }
            ACTION_HUNGER_DANGER ->
                if (hp > 0 && o.zeroHpAtMs - now <= DANGER_LEAD_MS + SLACK_MS) {
                    show(context, tr("島嶼快撐不住了", "Your island can’t hold on much longer"), tr("再不專注，大火就要燒起來了", "Focus soon, or a fire will break out"), NOTIFICATION_HUNGER)
                }
        }
    }

    private fun show(context: Context, title: String, text: String, id: Int) {
        if (!FocusNotifications.canNotify(context)) return
        val open = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, n)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call.
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext
        val done = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                when (intent?.action) {
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        Reminders.rescheduleHunger(app)
                        Reminders.rescheduleEvening(app)
                        Reminders.scheduleDay2(app)
                        Reminders.scheduleStudyEnd(app)
                        Reminders.scheduleStudyTold(app)
                        IslandWidget.updateAll(app)
                    }
                    else -> Reminders.onAlarm(app, intent?.action)
                }
            } finally {
                done.finish()
            }
        }
    }
}
