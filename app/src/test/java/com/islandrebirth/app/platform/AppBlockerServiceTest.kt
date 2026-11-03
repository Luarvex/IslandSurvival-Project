package com.islandrebirth.app.platform

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.islandrebirth.app.data.GameDatabase
import com.islandrebirth.app.domain.BlockState
import com.islandrebirth.app.domain.FocusEngine
import com.islandrebirth.app.ui.IslandTheme
import com.islandrebirth.app.ui.ShieldScreen
import com.islandrebirth.app.ui.ShieldUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AppBlockerServiceTest {
    private val ig = "com.instagram.android"
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        GameDatabase.resetForTests()
        ctx.deleteDatabase("island.db")
        BlockStateStore(ctx).write(null)
    }

    private fun event(pkg: String, cls: String = "$pkg.MainActivity") =
        AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
            packageName = pkg
            className = cls
        }

    private fun startSession(): Long {
        val now = AndroidTimeSource(ctx).now()
        val s = FocusEngine.start(25, now).copy(id = 7)
        BlockStateStore(ctx).write(BlockState.from(s, setOf(ig), now))
        return s.id
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private val services = mutableListOf<AppBlockerService>()
    private fun newService() = Robolectric.setupService(AppBlockerService::class.java).also { services += it }

    /** Remove shields so their animations don't keep later Compose tests busy. */
    @org.junit.After
    fun tearDown() {
        services.forEach { it.overlay.hide(); it.onDestroy() }
        idle()
    }

    @Test
    fun `sealed app gets a shield on top instead of being closed`() {
        val sessionId = startSession()
        val service = newService()

        service.onAccessibilityEvent(event(ig))
        service.onAccessibilityEvent(event(ig)) // bursts of window events for one app
        idle()
        assertTrue(service.overlay.isShowing)
        assertEquals(ig, service.overlay.shownFor)
        // The app is not sent home and no activity is launched over it.
        assertEquals(null, shadowOf(service).nextStartedActivity)

        Thread.sleep(300)
        idle()
        val events = runBlocking { GameDatabase.get(ctx).dao().events(sessionId) }
        assertEquals(1, events.count { it.type == "BLOCKED" && it.packageName == ig })
    }

    @Test
    fun `shield stays for system windows and leaves when another app comes up`() {
        startSession()
        val service = newService()
        service.onAccessibilityEvent(event(ig))
        idle()

        service.onAccessibilityEvent(event("com.android.systemui", "android.widget.FrameLayout"))
        assertTrue(service.overlay.isShowing)
        service.onAccessibilityEvent(event(ig, "android.widget.Toast\$TN"))
        assertTrue(service.overlay.isShowing)

        service.onAccessibilityEvent(event("com.google.android.apps.nexuslauncher", "com.android.launcher3.Launcher"))
        assertFalse(service.overlay.isShowing)
    }

    @Test
    fun `opening our own app removes the shield`() {
        startSession()
        val service = newService()
        service.onAccessibilityEvent(event(ig))
        idle()
        service.onAccessibilityEvent(event(ctx.packageName, "android.widget.FrameLayout")) // shield's own view
        assertTrue(service.overlay.isShowing)
        service.onAccessibilityEvent(event(ctx.packageName, "${ctx.packageName}.MainActivity"))
        assertFalse(service.overlay.isShowing)
    }

    @Test
    fun `nothing is shielded without a running session`() {
        val service = newService()
        service.onAccessibilityEvent(event(ig))
        assertFalse(service.overlay.isShowing)
    }

    @Test
    fun `shield screen renders`() {
        compose.setContent {
            IslandTheme {
                ShieldScreen(
                    state = ShieldUiState(
                        appLabel = "Instagram", appIcon = null,
                        focusRemainingMs = 18 * 60_000L + 42_000, targetMs = 25 * 60_000L,
                        pausesLeft = 2, pauseBudgetLeftMs = 5 * 60_000L,
                    ),
                    onClose = {}, onPause = {}, onOpenIsland = {},
                )
            }
        }
        val dir = System.getenv("SCREENSHOT_DIR") ?: return
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        val v = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
        File(dir).mkdirs()
        File(dir, "7_shield.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
