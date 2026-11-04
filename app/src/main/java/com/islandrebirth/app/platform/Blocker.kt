package com.islandrebirth.app.platform

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.islandrebirth.app.MainActivity
import com.islandrebirth.app.data.FocusEventEntity
import com.islandrebirth.app.data.GameDatabase
import com.islandrebirth.app.data.GameRepository
import com.islandrebirth.app.domain.BlockPolicy
import com.islandrebirth.app.domain.BlockState
import com.islandrebirth.app.domain.FocusEngine
import com.islandrebirth.app.domain.FocusRules
import com.islandrebirth.app.domain.FocusSession
import com.islandrebirth.app.domain.FocusStatus
import com.islandrebirth.app.domain.SleepRules
import com.islandrebirth.app.domain.TimeReading
import com.islandrebirth.app.ui.IslandTheme
import com.islandrebirth.app.ui.ShieldScreen
import com.islandrebirth.app.ui.ShieldUiState
import com.islandrebirth.app.ui.SleepShieldScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Persists the [BlockState] so the accessibility service can read it instantly. */
class BlockStateStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("block_state", Context.MODE_PRIVATE)

    fun write(state: BlockState?) {
        val e = prefs.edit().clear()
        if (state != null) {
            e.putLong("sessionId", state.sessionId)
                .putStringSet("blocked", state.blocked)
                .putLong("elapsedEnd", state.elapsedEndMs)
                .putLong("wallEnd", state.wallEndMs)
                .putInt("boot", state.bootCount)
                .putLong("target", state.targetMs)
                .putLong("pausedUntilElapsed", state.pausedUntilElapsedMs)
                .putLong("pausedUntilWall", state.pausedUntilWallMs)
        }
        e.apply()
    }

    fun read(): BlockState? {
        if (!prefs.contains("sessionId")) return null
        return BlockState(
            sessionId = prefs.getLong("sessionId", 0),
            blocked = prefs.getStringSet("blocked", emptySet()).orEmpty().toSet(),
            elapsedEndMs = prefs.getLong("elapsedEnd", 0),
            wallEndMs = prefs.getLong("wallEnd", 0),
            bootCount = prefs.getInt("boot", -1),
            targetMs = prefs.getLong("target", 0),
            pausedUntilElapsedMs = prefs.getLong("pausedUntilElapsed", 0),
            pausedUntilWallMs = prefs.getLong("pausedUntilWall", 0),
        )
    }
}

/** Keeps the completion alarm and the blocker snapshot in line with the session. */
object FocusSync {
    fun apply(context: Context, session: FocusSession?, blocked: Set<String>, now: TimeReading) {
        if (session != null && session.status.isActive) {
            FocusNotifications.scheduleCompletion(context, now.wallMs + FocusEngine.projectedEndInMs(session, now))
        } else {
            FocusNotifications.cancelCompletion(context)
        }
        val state = BlockState.from(session, blocked, now)
        BlockStateStore(context).write(state)
        FocusGuard.sync(context, state != null)
    }

    /** Pause requested from the shield. Returns false when no pause is left. */
    suspend fun pauseFromShield(context: Context): Boolean = withContext(Dispatchers.IO) {
        val repo = GameRepository(GameDatabase.get(context))
        val s = repo.activeSession() ?: return@withContext false
        val now = AndroidTimeSource(context).now()
        val n = FocusEngine.pause(s, now)
        if (n.status != FocusStatus.PAUSED) return@withContext false
        repo.saveSession(n)
        apply(context, n, repo.blockedPackages(), now)
        true
    }

    suspend fun pauseInfo(context: Context): Pair<Int, Long> = withContext(Dispatchers.IO) {
        val s = GameRepository(GameDatabase.get(context)).activeSession() ?: return@withContext 0 to 0L
        val left = if (FocusEngine.canPause(s)) FocusRules.MAX_PAUSES - s.pauseCount else 0
        left to FocusEngine.pauseBudgetLeftMs(s)
    }
}

object BlockerStatus {
    fun isEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val me = ComponentName(context, AppBlockerService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    fun settingsIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** App info page, where Android 13+ hides "Allow restricted settings" for sideloaded apps. */
    fun appInfoIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

/** Minimal lifecycle so a ComposeView can live in a window owned by a service. */
private class OverlayOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    fun start() {
        savedState.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun stop() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}

/**
 * Full-screen shield drawn over a sealed app. It never closes the app by itself.
 *
 * The accessibility service draws it as TYPE_ACCESSIBILITY_OVERLAY (no extra permission); the
 * overlay guard ([FocusGuardService]) draws it as TYPE_APPLICATION_OVERLAY, which needs the
 * "display over other apps" permission. [goHome] leaves the sealed app the way each one can.
 */
class ShieldOverlay(
    private val service: Context,
    private val scope: CoroutineScope,
    private val windowType: Int = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
    private val goHome: () -> Unit,
) {
    companion object {
        private val showing = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<ShieldOverlay, Boolean>())

        /** Some other shield (the accessibility one, or the guard's) is on screen right now. */
        fun othersShowing(me: ShieldOverlay): Boolean = showing.any { it !== me }
    }

    private val wm = service.getSystemService(WindowManager::class.java)
    private var root: FrameLayout? = null
    private var owner: OverlayOwner? = null
    private var uiState by mutableStateOf<ShieldUiState?>(null)
    /** Showing the sleep-mode shield instead of the focus one. */
    private var sleepMode by mutableStateOf(false)

    var shownFor: String? = null
        private set

    val isShowing: Boolean get() = root != null

    /** Sleep mode: any app opened during the sleep hours gets this shield. */
    fun showSleep(pkg: String) {
        sleepMode = true
        uiState = baseState(pkg)
        shownFor = pkg
        if (root == null) attach()
    }

    fun show(pkg: String) {
        sleepMode = false
        uiState = baseState(pkg)
        shownFor = pkg
        if (root == null) attach()
        scope.launch {
            val (pauses, budget) = FocusSync.pauseInfo(service)
            uiState = uiState?.copy(pausesLeft = pauses, pauseBudgetLeftMs = budget)
        }
    }

    fun hide() {
        val r = root ?: return
        runCatching { wm.removeView(r) }
        owner?.stop()
        root = null
        owner = null
        shownFor = null
        showing.remove(this)
    }

    private fun baseState(pkg: String): ShieldUiState {
        val pm = service.packageManager
        val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
        val icon = runCatching { pm.getApplicationIcon(pkg).toBitmap(192, 192).asImageBitmap() }.getOrNull()
        val st = BlockStateStore(service).read()
        val now = AndroidTimeSource(service).now()
        return ShieldUiState(
            appLabel = label,
            appIcon = icon,
            focusRemainingMs = BlockPolicy.focusRemainingMs(st, now),
            targetMs = st?.targetMs ?: 0,
            pausesLeft = uiState?.pausesLeft ?: 0,
            pauseBudgetLeftMs = uiState?.pauseBudgetLeftMs ?: 0,
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attach() {
        val o = OverlayOwner().also { it.start() }
        val frame = object : FrameLayout(service) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) closeApp()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        frame.setViewTreeLifecycleOwner(o)
        frame.setViewTreeSavedStateRegistryOwner(o)
        val compose = ComposeView(service).apply {
            setContent {
                IslandTheme {
                    val s = uiState
                    val asleep = sleepMode
                    LaunchedEffect(asleep) {
                        while (true) {
                            if (asleep) {
                                val sleep = SleepStore(service)
                                if (!SleepMode.asleepNow(sleep) || sleep.bypassUntilMs > System.currentTimeMillis()) {
                                    hide()
                                    break
                                }
                            } else {
                                val st = BlockStateStore(service).read()
                                val now = AndroidTimeSource(service).now()
                                if (!BlockPolicy.isActive(st, now)) {
                                    hide()
                                    break
                                }
                                uiState = uiState?.copy(focusRemainingMs = BlockPolicy.focusRemainingMs(st, now))
                            }
                            delay(500)
                        }
                    }
                    if (s != null && asleep) {
                        val sleep = SleepStore(service)
                        SleepShieldScreen(
                            appLabel = s.appLabel,
                            window = "${SleepRules.format(sleep.startMin)}–${SleepRules.format(sleep.endMin)}",
                            reward = SleepMode.claimableNight(sleep).let { SleepRules.reward(sleep.startMin, sleep.endMin, it.streakBefore) },
                            onHome = ::closeApp,
                            onUseAnyway = ::sleepBypass,
                        )
                    } else if (s != null) {
                        ShieldScreen(
                            state = s,
                            onClose = ::closeApp,
                            onPause = ::pauseAndUse,
                            onOpenIsland = ::openIsland,
                        )
                    }
                }
            }
        }
        frame.addView(compose)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        try {
            wm.addView(frame, params)
            root = frame
            owner = o
            showing.add(this)
        } catch (_: RuntimeException) {
            o.stop()
        }
    }

    private fun sleepBypass() {
        SleepMode.bypass(SleepStore(service))
        hide()
        Toast.makeText(service, "今晚的睡眠獎勵取消了，${SleepRules.BYPASS_MINUTES} 分鐘內可以使用手機", Toast.LENGTH_SHORT).show()
    }

    private fun closeApp() {
        hide()
        goHome()
    }

    private fun openIsland() {
        hide()
        service.startActivity(
            Intent(service, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    private fun pauseAndUse() {
        scope.launch {
            val ok = FocusSync.pauseFromShield(service)
            withContext(Dispatchers.Main) {
                if (ok) {
                    hide()
                    Toast.makeText(service, "已暫停專注，時間到會自動恢復封印", Toast.LENGTH_SHORT).show()
                } else {
                    uiState = uiState?.copy(pausesLeft = 0)
                }
            }
        }
    }
}

/**
 * Shields sealed apps while a focus session is running.
 *
 * Listens only to TYPE_WINDOW_STATE_CHANGED and reads only the package/class name of the
 * window that came to the front (canRetrieveWindowContent=false): no screen content is read.
 */
class AppBlockerService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store by lazy { BlockStateStore(this) }
    private val time by lazy { AndroidTimeSource(this) }
    internal val overlay by lazy { ShieldOverlay(this, scope) { performGlobalAction(GLOBAL_ACTION_HOME) } }

    companion object {
        /** The system has this service bound right now (ColorOS and others may silently unbind it). */
        @Volatile var connected = false
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString()

        if (pkg == packageName) {
            // Our own activity came to the front → drop the shield. Events from the
            // shield's own views (not activities) are ignored.
            if (cls != null && cls.startsWith("$packageName.")) overlay.hide()
            return
        }
        if (isTransientSystemWindow(pkg)) return

        // Sleep mode first: during the sleep hours every app (except phone, clock, home, settings) is shielded.
        val sleep = SleepStore(this)
        if (SleepMode.shouldBlock(this, sleep, pkg)) {
            overlay.showSleep(pkg)
            return
        }

        val state = store.read()
        val now = time.now()
        if (BlockPolicy.shouldBlock(state, pkg, cls, packageName, now)) {
            if (overlay.shownFor != pkg) logBlocked(state!!.sessionId, pkg, now.wallMs)
            overlay.show(pkg)
        } else if (cls == null || !cls.contains("Toast")) {
            // Another (non-sealed) app is in front now.
            overlay.hide()
        }
    }

    /** Notification shade, keyboards and similar don't mean the sealed app has left. */
    private fun isTransientSystemWindow(pkg: String): Boolean {
        if (pkg == "com.android.systemui") return true
        val ime = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        return ime != null && ime.substringBefore('/') == pkg
    }

    private fun logBlocked(sessionId: Long, pkg: String, atMs: Long) = BlockLog.blocked(applicationContext, scope, sessionId, pkg, atMs)

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        connected = false
        overlay.hide()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        connected = false
        overlay.hide()
        scope.cancel()
        super.onDestroy()
    }
}

/** Records "the shield stopped a sealed app" for the session report (both shields use it). */
object BlockLog {
    fun blocked(context: Context, scope: CoroutineScope, sessionId: Long, pkg: String, atMs: Long) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                GameDatabase.get(context).dao().insertEvent(
                    FocusEventEntity(
                        sessionId = sessionId, type = "BLOCKED", packageName = pkg,
                        startMs = atMs, endMs = atMs, confidence = "HIGH",
                    ),
                )
            }
        }
    }
}
