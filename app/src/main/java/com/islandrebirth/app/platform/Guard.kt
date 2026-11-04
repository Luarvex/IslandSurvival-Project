package com.islandrebirth.app.platform

import android.annotation.SuppressLint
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
import com.islandrebirth.app.MainActivity
import com.islandrebirth.app.R
import com.islandrebirth.app.domain.BlockPolicy
import com.islandrebirth.app.domain.BlockerGrants
import com.islandrebirth.app.domain.BlockerMode
import com.islandrebirth.app.domain.BlockerPlan
import com.islandrebirth.app.domain.BlockerPlanner
import com.islandrebirth.app.domain.BlockerStep
import com.islandrebirth.app.domain.RomFamily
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

/** The blocking method chosen in settings. */
class BlockerPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("blocker", Context.MODE_PRIVATE)
    var mode: BlockerMode
        get() = BlockerMode.fromName(prefs.getString("mode", null))
        set(v) = prefs.edit().putString("mode", v.name).apply()
}

object BlockerSetup {
    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun batteryUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

    fun grants(context: Context) = BlockerGrants(
        accessibility = BlockerStatus.isEnabled(context),
        usageAccess = UsageAccess(context).hasAccess(),
        overlay = canDrawOverlays(context),
        batteryUnrestricted = batteryUnrestricted(context),
    )

    fun plan(context: Context): BlockerPlan = BlockerPlanner.plan(BlockerPrefs(context).mode, DeviceInfo.rom, grants(context))

    private fun appUri(context: Context) = Uri.fromParts("package", context.packageName, null)

    /** Opens the system page for [step], trying the skin's own page first where it has one. */
    @SuppressLint("BatteryLife")
    fun open(context: Context, step: BlockerStep) {
        val pkg = context.packageName
        val tries: List<Intent> = when (step) {
            BlockerStep.ACCESSIBILITY -> listOf(BlockerStatus.settingsIntent())
            BlockerStep.USAGE_ACCESS -> listOf(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, appUri(context)),
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
            )
            BlockerStep.OVERLAY -> buildList {
                if (DeviceInfo.rom == RomFamily.MIUI) add(miuiPermissions(pkg))
                add(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$pkg")))
                add(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            }
            BlockerStep.BATTERY -> listOf(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$pkg")),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            )
            BlockerStep.BACKGROUND -> backgroundPages(pkg)
        } + BlockerStatus.appInfoIntent(context)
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
                    .putExtra("package_name", pkg).putExtra("package_label", "孤島求生"),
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
 * Which app is in front, from usage events (needs usage access). Keeps the last
 * "resumed" package seen, so each poll only reads the events since the previous one.
 */
class ForegroundTracker(context: Context) {
    private val usm = context.getSystemService(UsageStatsManager::class.java)
    private var since = System.currentTimeMillis() - LOOKBACK_MS
    var current: String? = null
        private set

    fun poll(nowMs: Long = System.currentTimeMillis()): String? {
        val events = runCatching { usm.queryEvents(since - OVERLAP_MS, nowMs) }.getOrNull() ?: return current
        val e = UsageEvents.Event()
        var latest = -1L
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            // MOVE_TO_FOREGROUND (API 21) has the same value as ACTIVITY_RESUMED (API 29).
            @Suppress("DEPRECATION")
            val resumed = e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            if (resumed && e.timeStamp >= latest) {
                latest = e.timeStamp
                current = e.packageName
            }
        }
        since = nowMs
        return current
    }

    private companion object {
        const val LOOKBACK_MS = 60_000L
        /** Events are written with a small delay; re-read a little of the previous window. */
        const val OVERLAP_MS = 2_000L
    }
}

/** Starts or stops the overlay guard to match the session and the chosen method. */
object FocusGuard {
    fun shouldRun(context: Context): Boolean = BlockerSetup.plan(context).guardReady

    fun sync(context: Context, sessionActive: Boolean) {
        val intent = Intent(context, FocusGuardService::class.java)
        if (sessionActive && shouldRun(context)) {
            // Started from the app (in front) when a session begins; a start from the background
            // can be refused, in which case the accessibility shield is all there is.
            runCatching { androidx.core.content.ContextCompat.startForegroundService(context, intent) }
        } else {
            runCatching { context.stopService(intent) }
        }
    }
}

/**
 * The overlay guard: during a focus session, looks at the foreground app twice a second and
 * draws the shield (as a "display over other apps" window) over a sealed one. It is the
 * fallback for skins that stop or intercept accessibility services, such as ColorOS.
 */
class FocusGuardService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store by lazy { BlockStateStore(this) }
    private val time by lazy { AndroidTimeSource(this) }
    private val tracker by lazy { ForegroundTracker(this) }
    private val overlay by lazy {
        ShieldOverlay(this, scope, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) {
            runCatching {
                startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
    private var pendingPkg: String? = null
    private var pendingSince = 0L
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        if (!started) {
            started = true
            scope.launch { watch() }
        }
        return START_STICKY
    }

    private fun startInForeground() {
        createChannel(this)
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("專注中：封印守護開啟")
            .setContentText("打開封印的 App 會看到封印畫面")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, n, type) }
            .onFailure { stopSelf() }
    }

    private suspend fun watch() {
        while (scope.isActive) {
            val st = store.read()
            val now = time.now()
            // Keep running through pauses; stop once the session is over.
            if (BlockPolicy.remainingMs(st, now) <= 0) break
            val fg = withContext(Dispatchers.Default) { tracker.poll() }
            handle(fg, now)
            delay(POLL_MS)
        }
        overlay.hide()
        stopSelf()
    }

    private fun handle(fg: String?, now: com.islandrebirth.app.domain.TimeReading) {
        if (fg == null) return
        if (fg == packageName) {
            overlay.hide()
            pendingPkg = null
            return
        }
        val st = store.read()
        val sleep = SleepStore(this)
        val wantSleep = SleepMode.shouldBlock(this, sleep, fg)
        val wantFocus = BlockPolicy.shouldBlock(st, fg, null, packageName, now)
        if (!wantSleep && !wantFocus) {
            pendingPkg = null
            overlay.hide()
            return
        }
        if (overlay.isShowing && overlay.shownFor == fg) return
        if (ShieldOverlay.othersShowing(overlay)) {
            pendingPkg = null // the accessibility shield already covers it
            return
        }
        val grace = BlockerSetup.plan(this).guardGraceMs
        val t = SystemClock.elapsedRealtime()
        if (pendingPkg != fg) {
            pendingPkg = fg
            pendingSince = t
        }
        if (t - pendingSince < grace) return
        if (wantSleep) {
            overlay.showSleep(fg)
        } else {
            BlockLog.blocked(applicationContext, scope, st!!.sessionId, fg, now.wallMs)
            overlay.show(fg)
        }
    }

    override fun onDestroy() {
        overlay.hide()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "guard"
        private const val NOTIFICATION_ID = 1101
        const val POLL_MS = 500L

        fun createChannel(context: Context) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "封印守護", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "懸浮窗守護執行中（只在專注時出現）"
                    setShowBadge(false)
                },
            )
        }
    }
}
