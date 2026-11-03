package com.islandrebirth.app.platform

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.islandrebirth.app.data.FocusEventEntity
import com.islandrebirth.app.data.GameDatabase
import com.islandrebirth.app.domain.BlockPolicy
import com.islandrebirth.app.domain.BlockState
import com.islandrebirth.app.ui.BlockActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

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
        )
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

/**
 * Blocks sealed apps while a focus session is running.
 *
 * Listens only to TYPE_WINDOW_STATE_CHANGED and reads only the package/class name of the
 * window that came to the front (canRetrieveWindowContent=false): no screen content is read.
 */
class AppBlockerService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store by lazy { BlockStateStore(this) }
    private val time by lazy { AndroidTimeSource(this) }
    private var lastPkg: String? = null
    private var lastBlockElapsed = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()
        val state = store.read()
        val now = time.now()
        if (!BlockPolicy.shouldBlock(state, pkg, event.className?.toString(), packageName, now)) return
        state!!
        pkg!!

        // One sealed app often fires several window events in a row; handle them once.
        val repeat = pkg == lastPkg && now.elapsedMs - lastBlockElapsed < 1_500
        lastPkg = pkg
        lastBlockElapsed = now.elapsedMs

        performGlobalAction(GLOBAL_ACTION_HOME)
        startActivity(
            Intent(this, BlockActivity::class.java)
                .putExtra(BlockActivity.EXTRA_PACKAGE, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
        if (!repeat) {
            val ctx = applicationContext
            scope.launch {
                runCatching {
                    GameDatabase.get(ctx).dao().insertEvent(
                        FocusEventEntity(
                            sessionId = state.sessionId, type = "BLOCKED", packageName = pkg,
                            startMs = now.wallMs, endMs = now.wallMs, confidence = "HIGH",
                        ),
                    )
                }
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
