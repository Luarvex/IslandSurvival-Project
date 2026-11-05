package com.islandsurvival.app.platform

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.domain.BlockState
import com.islandsurvival.app.domain.FocusEngine
import com.islandsurvival.app.ui.IslandTheme
import com.islandsurvival.app.ui.ShieldScreen
import com.islandsurvival.app.ui.ShieldUiState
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
class FocusGuardServiceTest {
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

    private fun startSession(): Long {
        val now = AndroidTimeSource(ctx).now()
        val s = FocusEngine.start(25, now).copy(id = 7)
        BlockStateStore(ctx).write(BlockState.from(s, setOf(ig), now))
        return s.id
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private val services = mutableListOf<FocusGuardService>()
    private fun newService() = Robolectric.setupService(FocusGuardService::class.java).also { services += it }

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

        service.onForeground(ig)
        service.onForeground(ig) // polls keep seeing the same app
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
    fun `shield stays for the notification shade and leaves when another app comes up`() {
        startSession()
        val service = newService()
        service.onForeground(ig)
        idle()

        service.onForeground("com.android.systemui")
        assertTrue(service.overlay.isShowing)
        service.onForeground("com.google.android.apps.nexuslauncher")
        assertFalse(service.overlay.isShowing)
    }

    @Test
    fun `opening our own app removes the shield`() {
        startSession()
        val service = newService()
        service.onForeground(ig)
        idle()
        service.onForeground(ctx.packageName)
        assertFalse(service.overlay.isShowing)
    }

    @Test
    fun `a revive alarm brings the guard back after the app is swiped away`() {
        GuardBootReceiver.scheduleRevive(ctx, 1_000)
        val am = shadowOf(ctx.getSystemService(android.app.AlarmManager::class.java))
        val alarm = am.scheduledAlarms.single()
        val pending = shadowOf(alarm.operation)
        assertTrue(pending.isBroadcastIntent)
        assertEquals(GuardBootReceiver::class.java.name, pending.savedIntent.component?.className)
    }

    @Test
    fun `nothing is shielded without a running session or sleep hours`() {
        val service = newService()
        service.onForeground(ig)
        assertFalse(service.overlay.isShowing)
    }

    @Test
    fun `during the sleep hours every app gets the sleep shield`() {
        val sleep = SleepStore(ctx)
        sleep.enabled = true
        val nowMin = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
        sleep.startMin = (nowMin - 60 + 1440) % 1440 // asleep since an hour ago...
        sleep.endMin = (nowMin + 60) % 1440 // ...until an hour from now
        try {
            val service = newService()
            service.onForeground("com.example.game")
            idle()
            assertTrue(service.overlay.isShowing)
            assertEquals("com.example.game", service.overlay.shownFor)
        } finally {
            sleep.enabled = false
        }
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
                    onClose = {}, onUseAnyway = {}, onOpenIsland = {},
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
