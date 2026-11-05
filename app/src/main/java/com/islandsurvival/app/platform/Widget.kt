package com.islandsurvival.app.platform

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.islandsurvival.app.MainActivity
import com.islandsurvival.app.R
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.toDomain
import com.islandsurvival.app.domain.StreakRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Home-screen widget: today's focus against the goal, the streak, and a button to start focusing. */
class IslandWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val done = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                IslandWidget.render(context.applicationContext, manager, appWidgetIds)
            } finally {
                done.finish()
            }
        }
    }
}

object IslandWidget {
    /** Extra on the launch intent: open the focus page. */
    const val EXTRA_OPEN = "open"
    const val OPEN_FOCUS = "focus"

    /** Redraws every placed widget (call after the day's numbers change). */
    fun updateAll(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return
        val ids = runCatching { manager.getAppWidgetIds(ComponentName(app, IslandWidgetProvider::class.java)) }.getOrNull()
        if (ids == null || ids.isEmpty()) return
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { render(app, manager, ids) }
    }

    internal suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val today = LocalDate.now()
        val p = withContext(Dispatchers.IO) { GameDatabase.get(context).dao().player()?.toDomain()?.rolledTo(today) }
        val views = RemoteViews(context.packageName, R.layout.widget_island)
        views.setTextViewText(R.id.widget_title, UiPrefs(context).islandName.ifBlank { context.getString(R.string.app_name) })
        if (p != null) {
            val minutes = p.focusMinutesToday
            val goal = p.dailyGoalMinutes.coerceAtLeast(1)
            views.setTextViewText(
                R.id.widget_minutes,
                if (minutes >= goal) "今天 $minutes 分・已達成" else "今天 $minutes / $goal 分",
            )
            views.setProgressBar(R.id.widget_progress, 100, (minutes * 100 / goal).coerceAtMost(100), false)
            val streak = StreakRules.rollover(p.streak, today).streak.count
            views.setTextViewText(R.id.widget_streak, if (streak > 0) "連續 $streak 天" else "今天做完一個每日任務，開始連續天數")
        }
        val open = PendingIntent.getActivity(
            context, 10,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val focus = PendingIntent.getActivity(
            context, 11,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN, OPEN_FOCUS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)
        views.setOnClickPendingIntent(R.id.widget_start, focus)
        manager.updateAppWidget(ids, views)
    }
}
