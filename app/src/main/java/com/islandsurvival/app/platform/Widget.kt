package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.tr
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.islandsurvival.app.MainActivity
import com.islandsurvival.app.R
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.toDomain
import com.islandsurvival.app.domain.FocusEngine
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.HpRules
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.StreakRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/*
 * Home-screen widgets (0.60.18): ① 我的島 (2×2, 4×2, 4×3, a layout each), ② 今日進度 (a ring
 * over the island that fills its space; 0.71.5) and ③ 專注按鈕 (2×1; no island badge when narrow). Each shows today's minutes against the goal; during a focus session a
 * countdown instead, and its button goes back to the app (a widget can't pause a session).
 * The island is a picture of the player's island saved while they look at it in the app.
 */

/** ① 我的島. (The class name is the 0.43.0 widget's, so widgets already placed carry on.) */
class IslandWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) =
        IslandWidget.renderAsync(this, context, manager, appWidgetIds, IslandWidget.Kind.ISLAND_WIDE)

    /** Older Android picks the layout for the size itself: draw again when the size changes. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle?) =
        IslandWidget.renderAsync(this, context, manager, intArrayOf(appWidgetId), IslandWidget.Kind.ISLAND_WIDE)
}

/** ② 今日進度. */
class ProgressWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) =
        IslandWidget.renderAsync(this, context, manager, appWidgetIds, IslandWidget.Kind.PROGRESS)
}

/** ③ 專注按鈕. */
class FocusButtonWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) =
        IslandWidget.renderAsync(this, context, manager, appWidgetIds, IslandWidget.Kind.BUTTON)
}

object IslandWidget {
    /** Extra on the launch intent: open the focus page. */
    const val EXTRA_OPEN = "open"
    const val OPEN_FOCUS = "focus"

    enum class Kind(val layout: Int) {
        ISLAND_SMALL(R.layout.widget_island_small),
        ISLAND_WIDE(R.layout.widget_island_wide),
        ISLAND_LARGE(R.layout.widget_island_large),
        PROGRESS(R.layout.widget_progress_ring),
        BUTTON(R.layout.widget_focus_button),
    }

    /** A focus session under way, as the widgets show it. */
    data class Focus(val remainingMs: Long, val targetMs: Long, val paused: Boolean)

    /** What every widget shows. */
    data class State(
        val islandName: String,
        val level: Int,
        val minutes: Int,
        val goal: Int,
        val streak: Int,
        val hp: Int,
        val maxHp: Int,
        val focus: Focus? = null,
    )

    /** ① 我的島 by size (dp), smallest first: the system uses the largest one that fits. */
    private val islandSizes = listOf(
        SizeF(110f, 110f) to Kind.ISLAND_SMALL,
        SizeF(250f, 110f) to Kind.ISLAND_WIDE,
        SizeF(250f, 260f) to Kind.ISLAND_LARGE,
    )

    /** 專注按鈕 narrower than this (dp) leaves out the island badge. */
    private const val BUTTON_FULL_DP = 170f

    /** The same choice from a width and height in dp (older Android). */
    fun islandKindFor(widthDp: Int, heightDp: Int): Kind =
        islandSizes.lastOrNull { (s, _) -> widthDp >= s.width && heightDp >= s.height }?.second ?: Kind.ISLAND_SMALL

    /** Redraws every placed widget of all three kinds (call when the day's numbers change). */
    fun updateAll(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return
        val providers = listOf(
            IslandWidgetProvider::class.java to Kind.ISLAND_WIDE,
            ProgressWidgetProvider::class.java to Kind.PROGRESS,
            FocusButtonWidgetProvider::class.java to Kind.BUTTON,
        )
        val placed = providers.mapNotNull { (cls, kind) ->
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(app, cls)) }.getOrNull()
            if (ids == null || ids.isEmpty()) null else ids to kind
        }
        if (placed.isEmpty()) return
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            val state = load(app)
            placed.forEach { (ids, kind) -> render(app, manager, ids, kind, state) }
        }
    }

    internal fun renderAsync(provider: AppWidgetProvider, context: Context, manager: AppWidgetManager, ids: IntArray, kind: Kind) {
        val done = provider.goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                render(context.applicationContext, manager, ids, kind, load(context.applicationContext))
            } finally {
                done.finish()
            }
        }
    }

    /** Today's numbers and any session under way, from the game's database. */
    internal suspend fun load(context: Context): State = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val dao = GameDatabase.get(context).dao()
        val p = dao.player()?.toDomain()?.rolledTo(today)
        val name = UiPrefs(context).islandName.ifBlank { tr("孤島求生", "Island Survival") }
        val focus = runCatching { dao.activeSession()?.toDomain() }.getOrNull()?.let { s ->
            val now = AndroidTimeSource(context).now()
            Focus(FocusEngine.remainingMs(s, now), s.targetMs, s.status == FocusStatus.PAUSED)
        }
        if (p == null) return@withContext State(name, 1, 0, 1, 0, 0, 0, focus)
        val level = Progression.levelFor(p.xp)
        State(
            islandName = name,
            level = level,
            minutes = p.focusMinutesToday,
            goal = p.dailyGoalMinutes.coerceAtLeast(1),
            streak = StreakRules.rollover(p.streak, today).streak.count,
            hp = p.hp,
            maxHp = HpRules.max(level),
            focus = focus,
        )
    }

    private fun render(context: Context, manager: AppWidgetManager, ids: IntArray, kind: Kind, state: State) {
        val island = WidgetSnapshot.island(context)
        val badge = if (kind == Kind.BUTTON) WidgetSnapshot.badge(context) else null
        for (id in ids) {
            val views = if (kind == Kind.ISLAND_WIDE || kind == Kind.ISLAND_SMALL || kind == Kind.ISLAND_LARGE) {
                if (Build.VERSION.SDK_INT >= 31) {
                    RemoteViews(islandSizes.associate { (size, k) -> size to views(context, k, state, island, null) })
                } else {
                    val o = manager.getAppWidgetOptions(id)
                    val k = islandKindFor(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
                    views(context, k, state, island, null)
                }
            } else if (kind == Kind.BUTTON) {
                // Narrow (under 170 dp, as on many phones' 2×1): no island badge, so the countdown fits.
                if (Build.VERSION.SDK_INT >= 31) {
                    RemoteViews(
                        mapOf(
                            SizeF(110f, 40f) to views(context, kind, state, island, badge, compact = true),
                            SizeF(BUTTON_FULL_DP, 40f) to views(context, kind, state, island, badge),
                        ),
                    )
                } else {
                    val o = manager.getAppWidgetOptions(id)
                    views(context, kind, state, island, badge, compact = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) in 1 until BUTTON_FULL_DP.toInt())
                }
            } else {
                views(context, kind, state, island, badge)
            }
            runCatching { manager.updateAppWidget(id, views) }
        }
    }

    /** One widget drawn from [state]; [island] / [badge] null keep the layout's sample picture. */
    fun views(context: Context, kind: Kind, state: State, island: Bitmap?, badge: Bitmap?, elapsedNow: Long = SystemClock.elapsedRealtime(), compact: Boolean = false): RemoteViews {
        val v = RemoteViews(context.packageName, kind.layout)
        if (compact) v.setViewVisibility(R.id.widget_image, View.GONE)
        val button = kind == Kind.BUTTON
        when {
            kind == Kind.BUTTON -> badge?.let { v.setImageViewBitmap(R.id.widget_image, it) }
            else -> island?.let { v.setImageViewBitmap(R.id.widget_image, it) }
        }
        v.setTextViewText(R.id.widget_name, if (kind == Kind.ISLAND_LARGE) "${state.islandName}・Lv ${state.level}" else state.islandName)
        v.setTextViewText(R.id.widget_hp, "${state.hp}/${state.maxHp}")
        v.setTextViewText(R.id.widget_streak, if (state.streak > 0) tr("連續 ${state.streak} 天", "${state.streak}-day streak") else tr("今天開始連續", "Start a streak today"))

        val open = launch(context, 10, focusPage = false)
        val f = state.focus
        if (f == null) {
            val done = state.minutes >= state.goal
            v.setViewVisibility(R.id.widget_minutes, View.VISIBLE)
            v.setViewVisibility(R.id.widget_timer, View.GONE)
            v.setTextViewText(R.id.widget_minutes, if (button) "${state.minutes}/${state.goal}" else "${state.minutes}")
            v.setTextViewText(
                R.id.widget_goal,
                when {
                    button -> if (done) tr("今天・已達成", "Today・goal met") else tr("今天・分", "Today・min")
                    done -> tr("/ ${state.goal} 分・達成", "/ ${state.goal} min・done")
                    else -> tr("/ ${state.goal} 分", "/ ${state.goal} min")
                },
            )
            v.setTextViewText(R.id.widget_label, tr("Lv ${state.level}・今天", "Lv ${state.level}・today"))
            v.setProgressBar(R.id.widget_progress, 100, (state.minutes * 100 / state.goal).coerceIn(0, 100), false)
            if (kind == Kind.PROGRESS) v.setImageViewBitmap(R.id.widget_ring, ring(state.minutes.toFloat() / state.goal))
            startButton(context, v, focusing = false)
            val start = launch(context, 11, focusPage = true)
            v.setOnClickPendingIntent(R.id.widget_start, start)
            v.setOnClickPendingIntent(R.id.widget_play, start)
        } else {
            val finished = f.remainingMs <= 0
            if (finished) {
                // The time is up: the app finishes the session and gives out the rewards.
                v.setViewVisibility(R.id.widget_minutes, View.VISIBLE)
                v.setViewVisibility(R.id.widget_timer, View.GONE)
                v.setTextViewText(R.id.widget_minutes, tr("完成！", "Done!"))
                v.setTextViewText(R.id.widget_goal, tr("回到 App 領獎", "Open the app for rewards"))
                v.setTextViewText(R.id.widget_label, tr("專注完成", "Focus complete"))
            } else {
                v.setViewVisibility(R.id.widget_minutes, View.GONE)
                v.setViewVisibility(R.id.widget_timer, View.VISIBLE)
                v.setChronometer(R.id.widget_timer, elapsedNow + f.remainingMs, null, !f.paused)
                v.setChronometerCountDown(R.id.widget_timer, true)
                val what = if (f.paused) tr("暫停中", "Paused") else tr("專注中", "Focusing")
                v.setTextViewText(R.id.widget_goal, what)
                v.setTextViewText(R.id.widget_label, tr("Lv ${state.level}・剩下", "Lv ${state.level}・left"))
            }
            val doneShare = if (f.targetMs > 0) ((f.targetMs - f.remainingMs) * 100 / f.targetMs).toInt() else 100
            v.setProgressBar(R.id.widget_progress, 100, doneShare.coerceIn(0, 100), false)
            if (kind == Kind.PROGRESS) {
                v.setImageViewBitmap(R.id.widget_ring, ring(doneShare / 100f))
                // An hour or more reads "1:23:45": smaller, so it stays inside the ring.
                v.setTextViewTextSize(R.id.widget_timer, android.util.TypedValue.COMPLEX_UNIT_SP, if (f.remainingMs >= 3_600_000L) 17f else 22f)
            }
            startButton(context, v, focusing = true)
            v.setOnClickPendingIntent(R.id.widget_start, open)
            v.setOnClickPendingIntent(R.id.widget_play, open)
        }
        v.setOnClickPendingIntent(R.id.widget_root, open)
        return v
    }

    /**
     * 今日進度's ring as a picture (a widget's own ProgressBar ring can't have round ends): a faint
     * full circle and, over it from the top, a gold arc with round ends. [fraction] 0..1.
     */
    fun ring(fraction: Float, sizePx: Int = 360): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val stroke = sizePx * 0.085f
        val inset = stroke / 2f + 1f
        val box = android.graphics.RectF(inset, inset, sizePx - inset, sizePx - inset)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = android.graphics.Paint.Cap.ROUND
        }
        paint.color = 0x40FFFFFF
        c.drawArc(box, 0f, 360f, false, paint)
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            paint.color = 0xFFFFC83D.toInt() // the widgets' gold
            // A sliver still shows as a dot, so the ring never looks empty once focus has begun.
            c.drawArc(box, -90f, (360f * f).coerceAtLeast(1f), false, paint)
        }
        return bmp
    }

    /** 開始專注 (filled, ▶) or, during a session, 回到專注 (outlined, back into the app). */
    private fun startButton(context: Context, v: RemoteViews, focusing: Boolean) {
        v.setTextViewText(R.id.widget_start, if (focusing) tr("回到專注", "Back to focus") else tr("開始專注", "Start focus"))
        v.setInt(R.id.widget_start, "setBackgroundResource", if (focusing) R.drawable.widget_button_outline else R.drawable.widget_button)
        v.setTextColor(R.id.widget_start, context.getColor(if (focusing) R.color.widget_text else R.color.widget_on_accent))
        v.setImageViewResource(R.id.widget_play, if (focusing) R.drawable.widget_ic_open else R.drawable.widget_ic_play)
        v.setContentDescription(R.id.widget_play, if (focusing) tr("回到專注", "Back to focus") else tr("開始專注", "Start focus"))
    }

    private fun launch(context: Context, code: Int, focusPage: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (focusPage) intent.putExtra(EXTRA_OPEN, OPEN_FOCUS)
        return PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

/**
 * The picture of the player's island the widgets show: saved from the island screen while the
 * player looks at it (IslandTab), at most once a minute. Until there is one, the layouts show
 * a starter island.
 */
object WidgetSnapshot {
    private const val MAX_WIDTH = 720
    private const val BADGE = 160
    private var lastSaveMs = 0L

    private fun file(context: Context) = File(context.filesDir, "widget/island.png")

    fun due(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs - lastSaveMs >= 60_000

    /** Saves [bitmap] (the map as drawn) and redraws the widgets. */
    fun save(context: Context, bitmap: Bitmap) {
        lastSaveMs = System.currentTimeMillis()
        val scaled = if (bitmap.width > MAX_WIDTH) {
            Bitmap.createScaledBitmap(bitmap, MAX_WIDTH, bitmap.height * MAX_WIDTH / bitmap.width, true)
        } else bitmap
        val f = file(context)
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, "island.tmp")
        tmp.outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
        tmp.renameTo(f)
        IslandWidget.updateAll(context)
    }

    /** The island picture, or null before the first one (the layout's starter island shows). */
    fun island(context: Context): Bitmap? = runCatching { BitmapFactory.decodeFile(file(context).path) }.getOrNull()

    /** The middle of the island picture, round, for ③ 專注按鈕. */
    fun badge(context: Context): Bitmap? = island(context)?.let(::roundBadge)

    fun roundBadge(src: Bitmap): Bitmap {
        // The island sits in the middle of the map; a little under half its width frames it.
        val side = (minOf(src.width, src.height) * 0.6f).toInt().coerceAtLeast(1)
        val left = (src.width - side) / 2
        val top = ((src.height - side) / 2).coerceAtLeast(0)
        val square = Bitmap.createScaledBitmap(Bitmap.createBitmap(src, left, top, side, minOf(side, src.height - top)), BADGE, BADGE, true)
        val out = Bitmap.createBitmap(BADGE, BADGE, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        Canvas(out).drawCircle(BADGE / 2f, BADGE / 2f, BADGE / 2f, paint)
        return out
    }
}
