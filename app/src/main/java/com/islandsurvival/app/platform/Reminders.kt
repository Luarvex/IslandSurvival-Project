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
 * - hunger: once when the island starts starving, once more shortly before starvation would empty
 *   its HP. Both are computed from the saved state and re-checked when the alarm fires, so a
 *   session or a meal in between silences them. Paused while a focus session runs.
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

    /** The second hunger reminder comes this long before HP would run out. */
    const val DANGER_LEAD_MS = 30 * 60_000L
    private const val SLACK_MS = 5 * 60_000L

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, tr("島嶼提醒", "Island reminders"), NotificationManager.IMPORTANCE_DEFAULT).apply {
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
        HungerRules.outlook(p.hunger, p.hp, nowMs, level, p.restUntilMs, p.subscribed(nowMs), p.hungerCapBonus) to p.hp
    }

    /** Re-plans the hunger alarms from the saved state (call after anything that changes hunger). */
    suspend fun rescheduleHunger(context: Context, nowMs: Long = System.currentTimeMillis()) {
        cancelHunger(context)
        if (!UiPrefs(context).hungerReminder) return
        val (o, hp) = outlook(context, nowMs) ?: return
        val am = context.getSystemService(AlarmManager::class.java)
        if (o.fullAtMs > nowMs + 60_000L) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, o.fullAtMs, pending(context, ACTION_HUNGER_FULL, RC_HUNGER_FULL))
        }
        val dangerAt = o.zeroHpAtMs - DANGER_LEAD_MS
        if (hp > 0 && dangerAt > nowMs + 60_000L) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dangerAt, pending(context, ACTION_HUNGER_DANGER, RC_HUNGER_DANGER))
        }
    }

    /** Plans the next evening reminder (or cancels it when switched off). */
    fun rescheduleEvening(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending(context, ACTION_EVENING, RC_EVENING)
        am.cancel(pi)
        val prefs = UiPrefs(context)
        if (!prefs.eveningReminder) return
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
        when (action) {
            ACTION_EVENING -> {
                if (UiPrefs(context).eveningReminder) onEvening(context, now)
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
