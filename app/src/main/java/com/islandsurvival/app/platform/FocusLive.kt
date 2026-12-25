package com.islandsurvival.app.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.islandsurvival.app.MainActivity
import com.islandsurvival.app.R
import com.islandsurvival.app.domain.BlockPolicy
import com.islandsurvival.app.domain.BlockState
import com.islandsurvival.app.domain.FocusEngine
import com.islandsurvival.app.domain.FocusSession
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.TimeReading
import com.islandsurvival.app.domain.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * A running focus session as an ongoing notification (0.71.0). On Android 16 it asks to be a
 * Live Update: a countdown chip in the status bar and a progress bar on the lock screen. Older
 * versions show the same countdown and bar in the shade.
 *
 * The countdown is the system's own chronometer, so it ticks without the app. The bar is
 * redrawn when the session changes and, while the seal guard runs, by the guard each time the
 * minutes left change ([Snapshot.label], 0.80.7; it used to be every 60 s from the last redraw,
 * so the title could lag the chronometer by up to a minute). The guard then shows this
 * notification as its own instead of posting a second one.
 */
object FocusLive {
    const val CHANNEL_ID = "focus_live"
    private const val AMBER = 0xFFE8A33D.toInt()
    private const val NOTIFICATION_ID = 1003

    /** What the notification needs, from either the session or the guard's snapshot. */
    const val ACTION_PAUSE = "com.islandsurvival.app.action.FOCUS_PAUSE"
    const val ACTION_RESUME = "com.islandsurvival.app.action.FOCUS_RESUME"

    data class Snapshot(
        val targetMs: Long,
        /** Focus time still to go (pauses not counted). */
        val focusLeftMs: Long,
        /** Wall time the session ends, the rest of a pause included. */
        val endWallMs: Long,
        /** Wall time a pause runs out and focus goes on; 0 while running. */
        val pausedUntilWallMs: Long,
        /** A pause is still allowed (shows the 暫停 button). */
        val canPause: Boolean = false,
    ) {
        val paused: Boolean get() = pausedUntilWallMs > 0
        val percent: Int get() = if (targetMs <= 0) 0 else (100 * (targetMs - focusLeftMs) / targetMs).toInt().coerceIn(0, 100)
        /** Whole minutes of focus left, rounded up: what the title says (02:52 → 3). */
        val minutesLeft: Int get() = ((focusLeftMs + 59_999) / 60_000).toInt()
        /**
         * Changes exactly when the notification would read differently: the minutes in the
         * title, paused or not, the buttons, and the clock times in the text. The guard redraws
         * on every change, so the status-bar pill (which some skins, e.g. HyperOS's Super Island, fill from
         * the title) is never a minute behind the countdown.
         */
        val label: List<Any> get() = listOf(paused, minutesLeft, canPause, endWallMs / 60_000, pausedUntilWallMs / 60_000)

        companion object {
            fun of(s: FocusSession?, now: TimeReading): Snapshot? {
                if (s == null || !s.status.isActive) return null
                val left = FocusEngine.remainingMs(s, now)
                if (left <= 0) return null
                val pauseLeft = if (s.status == FocusStatus.PAUSED) FocusEngine.pauseLeftNowMs(s, now) else 0
                return Snapshot(
                    targetMs = s.targetMs,
                    focusLeftMs = left,
                    endWallMs = now.wallMs + pauseLeft + left,
                    pausedUntilWallMs = if (pauseLeft > 0) now.wallMs + pauseLeft else 0,
                    canPause = FocusEngine.canPause(FocusEngine.normalize(s, now)),
                )
            }

            fun of(state: BlockState?, now: TimeReading): Snapshot? {
                if (state == null || BlockPolicy.remainingMs(state, now) <= 0) return null
                val pauseLeft = BlockPolicy.pauseLeftMs(state, now)
                return Snapshot(
                    targetMs = state.targetMs,
                    focusLeftMs = BlockPolicy.focusRemainingMs(state, now),
                    endWallMs = now.wallMs + BlockPolicy.remainingMs(state, now),
                    pausedUntilWallMs = if (pauseLeft > 0) now.wallMs + pauseLeft else 0,
                    canPause = pauseLeft == 0L && state.canPause,
                )
            }
        }
    }

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, tr("專注進行中", "Focus in progress"), NotificationManager.IMPORTANCE_LOW).apply {
                description = tr("專注時顯示倒數和進度（Android 16 會顯示在狀態列）", "Shows the countdown and progress while you focus (in the status bar on Android 16)")
                setShowBadge(false)
            },
        )
    }

    /**
     * The notification for [snap]; [channel] lets the guard keep its own channel, and
     * [timeoutMs] (when above 0) removes it by itself that long from now. [refreshed]: someone
     * (the guard) redraws it every minute, so the title can say how many minutes are left.
     * [rom]: the phone's skin, which changes a few things (0.83.2): HyperOS fills its status-bar
     * pill (Super Island) from the title and cuts a long one, so there the title is just the time
     * left; One UI pins the large icon to the card's corner away from the text, so it gets none.
     */
    fun build(
        context: Context,
        snap: Snapshot,
        channel: String = CHANNEL_ID,
        timeoutMs: Long = 0,
        refreshed: Boolean = false,
        rom: com.islandsurvival.app.domain.RomFamily = DeviceInfo.rom,
    ): Notification {
        if (channel == CHANNEL_ID) createChannel(context)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val clock = SimpleDateFormat("HH:mm", Locale.getDefault())
        val b = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open)
            .setRequestPromotedOngoing(true)
            .setColor(AMBER)
        // The island as it looks now (the widgets' picture), else just the app icon. Not on One UI,
        // which shows it stuck in the card's top corner, apart from the text.
        if (!com.islandsurvival.app.domain.Exp.on && rom != com.islandsurvival.app.domain.RomFamily.SAMSUNG) {
            b.setLargeIcon(runCatching { WidgetSnapshot.badge(context) }.getOrNull())
        }
        // 暫停 while a pause is left, 繼續專注 during one, and always 回到島上.
        when {
            snap.paused -> b.addAction(0, tr("繼續專注", "Resume focus"), action(context, ACTION_RESUME))
            snap.canPause -> b.addAction(0, tr("暫停", "Pause"), action(context, ACTION_PAUSE))
        }
        b.addAction(0, if (com.islandsurvival.app.domain.Exp.on) tr("打開 App", "Open the app") else tr("回到島上", "Back to the island"), open)
        if (timeoutMs > 0) b.setTimeoutAfter(timeoutMs)
        // Always a countdown to the end (a pause's rest included), so it stays right even when
        // a pause runs out on its own while nothing redraws the notification.
        val end = clock.format(Date(snap.endWallMs))
        val minutes = snap.minutesLeft
        val compact = rom == com.islandsurvival.app.domain.RomFamily.MIUI
        b.setContentTitle(
            when {
                snap.paused -> if (compact) tr("暫停中", "Paused") else tr("專注暫停中", "Focus paused")
                // HyperOS's pill shows the title: just the time, so it fits (「58 分鐘」).
                refreshed && compact -> tr("$minutes 分鐘", "$minutes min")
                refreshed -> tr("專注中・還剩 $minutes 分鐘", "Focusing · $minutes min left")
                else -> tr("專注中", "Focusing")
            },
        )
            .setContentText(
                if (snap.paused) {
                    val back = clock.format(Date(snap.pausedUntilWallMs))
                    tr("$back 自動繼續，$end 完成", "Goes on at $back, done at $end")
                } else {
                    tr("$end 完成，放下手機吧", "Done at $end. Put the phone down")
                },
            )
            .setWhen(snap.endWallMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
        // Android 16's status-bar chip: a few characters at most. Without it the chip shows the
        // chronometer, which is fine when nothing redraws the minutes.
        if (snap.paused) {
            b.setShortCriticalText(tr("暫停", "Paused"))
        } else if (refreshed) {
            b.setShortCriticalText(tr("$minutes 分", "${minutes}m"))
        }
        if (Build.VERSION.SDK_INT >= 36) {
            b.setStyle(
                NotificationCompat.ProgressStyle()
                    .addProgressSegment(NotificationCompat.ProgressStyle.Segment(100).setColor(AMBER))
                    .setStyledByProgress(true)
                    // A little pixel boat sails along the bar towards the end.
                    .setProgressTrackerIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(context, R.drawable.notif_boat))
                    .setProgress(snap.percent),
            )
        } else {
            b.setProgress(100, snap.percent, false)
        }
        return b.build()
    }

    /**
     * Shows, refreshes or removes the notification after the session changed. While the guard
     * runs it shows this notification itself, so nothing is posted here then.
     */
    fun update(context: Context, session: FocusSession?, now: TimeReading) {
        val nm = NotificationManagerCompat.from(context)
        val snap = Snapshot.of(session, now)
        // The guard shows the countdown only when it is guarding this session; with sleep mode on
        // it also runs for a session with no sealed apps, and then the countdown is ours to show.
        val guardShowsIt = FocusGuard.wanted(context) && BlockPolicy.remainingMs(BlockStateStore(context).read(), now) > 0
        if (snap == null || guardShowsIt || !FocusNotifications.canNotify(context)) {
            nm.cancel(NOTIFICATION_ID)
            return
        }
        try {
            // Gone by itself when the session ends, even if the app isn't running then.
            nm.notify(NOTIFICATION_ID, build(context, snap, timeoutMs = (snap.endWallMs - now.wallMs).coerceAtLeast(1)))
        } catch (_: SecurityException) {
            // Notifications turned off between the check and the call.
        }
    }

    private fun action(context: Context, what: String): PendingIntent = PendingIntent.getBroadcast(
        context, what.hashCode(),
        Intent(context, FocusActionReceiver::class.java).setAction(what),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** 暫停 and 繼續專注 on the focus notification ([FocusLive]). */
class FocusActionReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext
        // Null when onReceive is called directly (tests), not through a broadcast.
        val pending: PendingResult? = goAsync()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            try {
                when (intent?.action) {
                    FocusLive.ACTION_PAUSE -> {
                        val ok = FocusSync.pauseFromShield(app)
                        android.widget.Toast.makeText(
                            app,
                            if (ok) tr("已暫停專注，時間到會自動繼續", "Focus paused. It goes on by itself when the pause ends.")
                            else tr("這場專注的暫停次數用完了", "No pauses left in this session"),
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    }
                    FocusLive.ACTION_RESUME -> FocusSync.resumeFromNotification(app)
                }
            } finally {
                pending?.finish()
            }
        }
    }
}
