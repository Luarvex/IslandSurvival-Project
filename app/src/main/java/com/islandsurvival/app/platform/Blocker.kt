package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.tr
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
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
import com.islandsurvival.app.MainActivity
import com.islandsurvival.app.data.FocusEventEntity
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.GameRepository
import com.islandsurvival.app.domain.BlockPolicy
import com.islandsurvival.app.domain.BlockState
import com.islandsurvival.app.domain.FocusEngine
import com.islandsurvival.app.domain.FocusRules
import com.islandsurvival.app.domain.FocusSession
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.SleepRules
import com.islandsurvival.app.domain.TimeReading
import com.islandsurvival.app.ui.IslandTheme
import com.islandsurvival.app.ui.ShieldScreen
import com.islandsurvival.app.ui.ShieldUiState
import com.islandsurvival.app.ui.SleepShieldScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Persists the [BlockState] so the overlay guard can read it instantly. */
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
                .putBoolean("canPause", state.canPause)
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
            canPause = prefs.getBoolean("canPause", false),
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
        FocusGuard.sync(context)
        FocusLive.update(context, session, now)
        // Paused, resumed or ended outside the app (the shield, the notification): the widgets
        // would otherwise keep their old countdown.
        IslandWidget.updateAll(context)
    }

    /** Pause requested from the shield. Returns false when no pause is left. */
    suspend fun pauseFromShield(context: Context): Boolean = withContext(Dispatchers.IO) {
        val repo = GameRepository(GameDatabase.get(context))
        val s = repo.activeSession() ?: return@withContext false
        val now = AndroidTimeSource(context).now()
        // A 星期一礦坑 run doesn't pause: it ends with the diamonds dug so far (0.80.22). The app
        // settles it the next time it opens.
        if (repo.isMineSession(s.id)) {
            val done = FocusEngine.finish(s, now)
            repo.saveSession(done)
            apply(context, done, repo.blockedPackages(), now)
            return@withContext true
        }
        val n = FocusEngine.pause(s, now)
        if (n.status != FocusStatus.PAUSED) return@withContext false
        repo.saveSession(n)
        apply(context, n, repo.blockedPackages(), now)
        true
    }

    /** 繼續專注 from the focus notification. Returns false when there was no pause to end. */
    suspend fun resumeFromNotification(context: Context): Boolean = withContext(Dispatchers.IO) {
        val repo = GameRepository(GameDatabase.get(context))
        val s = repo.activeSession() ?: return@withContext false
        val now = AndroidTimeSource(context).now()
        if (s.status != FocusStatus.PAUSED) return@withContext false
        val n = FocusEngine.resume(s, now)
        repo.saveSession(n)
        apply(context, n, repo.blockedPackages(), now)
        true
    }

    /** "一定要使用" on the shield: the running session fails (settled the next time the app opens). */
    suspend fun failFromShield(context: Context, appLabel: String): Boolean = withContext(Dispatchers.IO) {
        val repo = GameRepository(GameDatabase.get(context))
        val s = repo.activeSession() ?: return@withContext false
        val now = AndroidTimeSource(context).now()
        val n = FocusEngine.failForSealedApp(s, now, appLabel)
        if (n.status != FocusStatus.ABANDONED) return@withContext false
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
 * Full-screen shield drawn over a sealed app by the overlay guard ([FocusGuardService]) as a
 * TYPE_APPLICATION_OVERLAY window ("display over other apps"). It never closes the app by itself;
 * [goHome] opens the home screen.
 */
class ShieldOverlay(
    private val service: Context,
    private val scope: CoroutineScope,
    private val windowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    private val goHome: () -> Unit,
) {
    companion object {
        private val showing = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<ShieldOverlay, Boolean>())

        /** Some other shield is on screen right now. */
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
                            onUseAnyway = ::failAndUse,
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
            // Over the camera cutout too. SHORT_EDGES is deprecated since Android 15; ALWAYS (30+)
            // also covers cutouts on the long edges, which is what a full-screen shield wants.
            if (Build.VERSION.SDK_INT >= 30) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= 28) {
                @Suppress("DEPRECATION")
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
        Toast.makeText(service, tr("今晚的睡眠獎勵取消了，${SleepRules.BYPASS_MINUTES} 分鐘內可以使用手機", "Tonight’s sleep reward is cancelled. You can use your phone for ${SleepRules.BYPASS_MINUTES} minutes."), Toast.LENGTH_SHORT).show()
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

    /** The player insists on the sealed app: the session fails and the shield steps aside. */
    private fun failAndUse() {
        val label = uiState?.appLabel ?: shownFor ?: ""
        scope.launch {
            val ok = FocusSync.failFromShield(service, label)
            withContext(Dispatchers.Main) {
                hide()
                if (ok) Toast.makeText(service, tr("這場專注失敗了，回到孤島求生看結算", "This focus session failed. Back in Island Survival to see the result."), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun pauseAndUse() {
        scope.launch {
            val ok = FocusSync.pauseFromShield(service)
            withContext(Dispatchers.Main) {
                if (ok) {
                    hide()
                    Toast.makeText(service, tr("已暫停專注，時間到會自動恢復封印", "Focus paused. Sealing comes back when the pause ends."), Toast.LENGTH_SHORT).show()
                } else {
                    uiState = uiState?.copy(pausesLeft = 0)
                }
            }
        }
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
