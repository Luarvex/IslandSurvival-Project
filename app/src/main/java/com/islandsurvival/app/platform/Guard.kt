package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.tr
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.islandsurvival.app.MainActivity
import com.islandsurvival.app.R
import com.islandsurvival.app.domain.BlockPolicy
import com.islandsurvival.app.domain.BlockerGrants
import com.islandsurvival.app.domain.BlockerPlan
import com.islandsurvival.app.domain.BlockerPlanner
import com.islandsurvival.app.domain.BlockerStep
import com.islandsurvival.app.domain.RomFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which Android skin this phone runs, read once. */
object DeviceInfo {
    private val PROPS = listOf(
        "ro.build.version.opporom", "ro.build.version.oplusrom", "ro.oplus.version",
        "ro.miui.ui.version.name", "ro.mi.os.version.name",
        "ro.build.version.emui", "ro.build.version.magic", "hw_sc.build.platform.version",
        "ro.vivo.os.version", "ro.vivo.os.build.display.id",
    )

    val rom: RomFamily by lazy {
        val props = PROPS.associateWith { systemProperty(it) }.filterValues { it.isNotBlank() }
        RomFamily.detect(Build.MANUFACTURER.orEmpty(), Build.BRAND.orEmpty(), props)
    }

    /** android.os.SystemProperties is hidden; read it reflectively, "" when unavailable. */
    @SuppressLint("PrivateApi")
    private fun systemProperty(key: String): String = runCatching {
        Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, key) as String
    }.getOrDefault("")
}

object BlockerSetup {
    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun batteryUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

    fun grants(context: Context) = BlockerGrants(
        usageAccess = UsageAccess(context).hasAccess(),
        overlay = canDrawOverlays(context),
        batteryUnrestricted = batteryUnrestricted(context),
    )

    fun plan(context: Context): BlockerPlan = BlockerPlanner.plan(DeviceInfo.rom, grants(context))

    fun appInfoIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri(context)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun appUri(context: Context) = Uri.fromParts("package", context.packageName, null)

    /** Opens the system page for [step], trying the skin's own page first where it has one. */
    @SuppressLint("BatteryLife")
    fun open(context: Context, step: BlockerStep) {
        val pkg = context.packageName
        val tries: List<Intent> = when (step) {
            BlockerStep.USAGE_ACCESS -> listOf(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, appUri(context)),
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
            )
            BlockerStep.OVERLAY -> buildList {
                if (DeviceInfo.rom == RomFamily.MIUI) add(miuiPermissions(pkg))
                add(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$pkg")))
                add(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            }
            // The battery-optimization list (the direct per-app prompt needs a permission Google
            // Play restricts, so the player picks the app in this list instead).
            BlockerStep.BATTERY -> listOf(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            BlockerStep.BACKGROUND -> backgroundPages(pkg)
        } + appInfoIntent(context)
        for (intent in tries) {
            val ok = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            if (ok) return
        }
    }

    private fun miuiPermissions(pkg: String) = Intent("miui.intent.action.APP_PERM_EDITOR")
        .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
        .putExtra("extra_pkgname", pkg)

    /** Each skin's autostart / background-running page (they move between versions, so several). */
    private fun backgroundPages(pkg: String): List<Intent> {
        fun page(p: String, c: String) = Intent().setComponent(ComponentName(p, c))
        return when (DeviceInfo.rom) {
            RomFamily.COLOROS -> listOf(
                page("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                page("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                page("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"),
                page("com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"),
                page("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            )
            RomFamily.MIUI -> listOf(
                page("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                miuiPermissions(pkg),
                page("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
                    .putExtra("package_name", pkg).putExtra("package_label", tr("孤島求生", "Island Survival")),
            )
            RomFamily.EMUI -> listOf(
                page("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                page("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
                page("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            )
            RomFamily.VIVO -> listOf(
                page("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                page("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
                page("com.vivo.abe", "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity"),
            )
            RomFamily.SAMSUNG -> listOf(page("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"))
            RomFamily.STOCK -> emptyList()
        }
    }
}

/**
 * Which app is in front, from usage events (needs usage access). Keeps the newest "resumed"
 * event seen and reads again from just before it on every poll.
 *
 * The read window is anchored on the newest event's own timestamp, not on the clock: some skins
 * (ColorOS) write events a few seconds late, and a window that moved on with the clock skipped a
 * late "the sealed app came back" event for good, so going home and straight back slipped past
 * the shield.
 */
class ForegroundTracker(private val source: EventSource) {
    constructor(context: Context) : this(UsageEventSource(context))

    /** One "an activity came to the front" event. */
    data class Resumed(val packageName: String, val timeMs: Long)

    fun interface EventSource {
        /** Resumed events in [fromMs, toMs], oldest first; null when they can't be read. */
        fun resumed(fromMs: Long, toMs: Long): List<Resumed>?
    }

    private var latestMs = Long.MIN_VALUE
    var current: String? = null
        private set

    fun poll(nowMs: Long = System.currentTimeMillis()): String? {
        val from = if (latestMs == Long.MIN_VALUE) nowMs - LOOKBACK_MS else maxOf(latestMs - OVERLAP_MS, nowMs - MAX_WINDOW_MS)
        val events = source.resumed(from, nowMs) ?: return current
        for (e in events) {
            if (e.timeMs >= latestMs) {
                latestMs = e.timeMs
                current = e.packageName
            }
        }
        return current
    }

    private class UsageEventSource(context: Context) : EventSource {
        private val usm = context.getSystemService(UsageStatsManager::class.java)

        override fun resumed(fromMs: Long, toMs: Long): List<Resumed>? {
            val events = runCatching { usm.queryEvents(fromMs, toMs) }.getOrNull() ?: return null
            val e = UsageEvents.Event()
            val out = ArrayList<Resumed>()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                // MOVE_TO_FOREGROUND (API 21) has the same value as ACTIVITY_RESUMED (API 29).
                @Suppress("DEPRECATION")
                if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) out += Resumed(e.packageName, e.timeStamp)
            }
            return out
        }
    }

    companion object {
        const val LOOKBACK_MS = 60_000L
        /** Re-read a little before the newest event, for events stamped at nearly the same moment. */
        const val OVERLAP_MS = 5_000L
        /** Never read further back than this, however long the same app has stayed in front. */
        const val MAX_WINDOW_MS = 10 * 60_000L
    }
}

/**
 * Starts or stops the overlay guard. It runs while a focus session is on, and keeps running on
 * standby while sleep mode is enabled so it can seal apps at bedtime without being started from
 * the background (which Android refuses). Called when a session starts or ends, when sleep mode
 * or a permission changes, and after the phone boots.
 */
object FocusGuard {
    fun wanted(context: Context): Boolean {
        if (!BlockerSetup.plan(context).ready) return false
        val focus = BlockPolicy.remainingMs(BlockStateStore(context).read(), AndroidTimeSource(context).now()) > 0
        return focus || SleepStore(context).enabled
    }

    fun sync(context: Context) {
        val intent = Intent(context, FocusGuardService::class.java)
        if (wanted(context)) {
            runCatching { androidx.core.content.ContextCompat.startForegroundService(context, intent) }
        } else {
            runCatching { context.stopService(intent) }
        }
    }
}

/**
 * Restarts the guard after a reboot or an app update when sleep mode or a session needs it, and
 * after the app was swiped out of recents (some skins kill the guard with it; see
 * [FocusGuardService.onTaskRemoved]).
 */
class GuardBootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        FocusGuard.sync(context)
    }

    companion object {
        private const val ACTION_REVIVE = "com.islandsurvival.app.action.REVIVE_GUARD"

        /** Brings the guard back [afterMs] from now, in case the process is killed meanwhile. */
        fun scheduleRevive(context: Context, afterMs: Long) {
            val pi = PendingIntent.getBroadcast(
                context, 0,
                Intent(context, GuardBootReceiver::class.java).setAction(ACTION_REVIVE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            runCatching {
                context.getSystemService(AlarmManager::class.java)
                    .setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + afterMs, pi)
            }
        }
    }
}

/**
 * While the shield is armed (a focus session or the sleep hours), keeps the app's own task out
 * of the recents screen. ColorOS kills the whole app, guard included, when its card is swiped
 * away there, and no permission stops that; with no card there is nothing to swipe. The app
 * still opens from its icon or the guard's notification.
 */
object RecentsGuard {
    fun hide(context: Context, hidden: Boolean) {
        runCatching {
            context.getSystemService(ActivityManager::class.java)?.appTasks?.forEach { task ->
                runCatching { task.setExcludeFromRecents(hidden) }
            }
        }
    }
}

/**
 * The overlay guard: looks at the foreground app twice a second while a focus session or the
 * sleep hours are on, and draws the shield (a "display over other apps" window) over a sealed
 * app. Outside those times it waits, checking once every half minute whether bedtime has come.
 */
class FocusGuardService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store by lazy { BlockStateStore(this) }
    private val time by lazy { AndroidTimeSource(this) }
    private val tracker by lazy { ForegroundTracker(this) }
    internal val overlay by lazy {
        ShieldOverlay(this, scope, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) {
            runCatching {
                startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
    private var started = false
    private var shownState: GuardState? = null
    private var polls = 0

    private enum class GuardState { FOCUS, SLEEP, STANDBY }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground(currentState())
        if (!started) {
            started = true
            scope.launch { watch() }
        }
        return START_STICKY
    }

    private fun currentState(): GuardState {
        val focus = BlockPolicy.remainingMs(store.read(), time.now()) > 0
        return when {
            focus -> GuardState.FOCUS
            SleepMode.asleepNow(SleepStore(this)) -> GuardState.SLEEP
            else -> GuardState.STANDBY
        }
    }

    private fun notification(state: GuardState): Notification {
        createChannel(this)
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val sleep = SleepStore(this)
        val window = "${com.islandsurvival.app.domain.SleepRules.format(sleep.startMin)}–${com.islandsurvival.app.domain.SleepRules.format(sleep.endMin)}"
        val (title, text) = when (state) {
            GuardState.FOCUS -> tr("專注中：封印守護開啟", "Focusing: the seal guard is on") to tr("打開封印的 App 會看到封印畫面", "Sealed apps show the seal screen")
            GuardState.SLEEP -> tr("睡眠時間：封印守護開啟", "Bedtime: the seal guard is on") to tr("好好休息，明天起床再用手機", "Get some rest; the phone can wait until morning")
            GuardState.STANDBY -> tr("睡眠模式待命中", "Sleep mode on standby") to tr("$window 會封鎖 App", "Apps are sealed $window")
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open)
            .build()
    }

    private fun startInForeground(state: GuardState) {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(state), type) }
            .onSuccess { shownState = state }
            .onFailure { stopSelf() }
    }

    private suspend fun watch() {
        while (scope.isActive) {
            if (!FocusGuard.wanted(this)) break
            val state = currentState()
            if (state != shownState) {
                runCatching { getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(state)) }
                shownState = state
            }
            // Re-applied now and then: opening the app from its icon may start a fresh task.
            if (polls++ % RECENTS_EVERY == 0) RecentsGuard.hide(this, state != GuardState.STANDBY)
            if (state == GuardState.STANDBY) {
                overlay.hide()
                polls = 0
                delay(STANDBY_POLL_MS)
                continue
            }
            val fg = withContext(Dispatchers.Default) { tracker.poll() }
            onForeground(fg)
            delay(POLL_MS)
        }
        overlay.hide()
        RecentsGuard.hide(this, false)
        stopSelf()
    }

    /** Decides the shield for the app now in front (also called directly by tests). */
    internal fun onForeground(fg: String?) {
        if (fg == null || isTransient(fg)) return
        // The game itself and system apps (the share sheet, permission dialogs, settings...) are never sealed.
        if (fg == packageName || SystemApps.isSystem(this, fg)) {
            overlay.hide()
            return
        }
        val st = store.read()
        val now = time.now()
        val wantSleep = SleepMode.shouldBlock(this, SleepStore(this), fg)
        val wantFocus = BlockPolicy.shouldBlock(st, fg, null, packageName, now)
        if (!wantSleep && !wantFocus) {
            overlay.hide()
            return
        }
        if (overlay.isShowing && overlay.shownFor == fg) return
        if (wantSleep) {
            overlay.showSleep(fg)
        } else {
            BlockLog.blocked(applicationContext, scope, st!!.sessionId, fg, now.wallMs)
            overlay.show(fg)
        }
    }

    /** The notification shade and keyboards don't mean the sealed app has left. */
    private fun isTransient(pkg: String): Boolean {
        if (pkg == "com.android.systemui") return true
        val ime = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        return ime != null && ime.substringBefore('/') == pkg
    }

    /**
     * The app was swiped out of recents. Stock Android keeps this service running, but some
     * skins kill the process right after; an alarm brings the guard back if that happens.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (FocusGuard.wanted(this)) GuardBootReceiver.scheduleRevive(this, REVIVE_AFTER_MS)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        overlay.hide()
        scope.cancel()
        if (FocusGuard.wanted(this)) {
            // Killed while still wanted: ask to be started again.
            GuardBootReceiver.scheduleRevive(this, REVIVE_AFTER_MS)
        } else {
            RecentsGuard.hide(this, false)
        }
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "guard"
        private const val NOTIFICATION_ID = 1101
        const val POLL_MS = 500L
        const val STANDBY_POLL_MS = 30_000L
        private const val RECENTS_EVERY = 10
        private const val REVIVE_AFTER_MS = 1_000L

        fun createChannel(context: Context) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, tr("封印守護", "Seal guard"), NotificationManager.IMPORTANCE_LOW).apply {
                    description = tr("專注時與睡眠模式開啟時的封印守護", "Seals apps during focus sessions and sleep mode")
                    setShowBadge(false)
                },
            )
        }
    }
}
