package com.islandrebirth.app.platform

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.islandrebirth.app.data.GameDatabase
import com.islandrebirth.app.domain.BlockState
import com.islandrebirth.app.domain.FocusEngine
import com.islandrebirth.app.ui.BlockActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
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

    @Before
    fun setUp() {
        GameDatabase.resetForTests()
        ctx.deleteDatabase("island.db")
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

    @Test
    fun `opening a sealed app during focus shows the block screen and logs it once`() {
        val sessionId = startSession()
        val service = Robolectric.setupService(AppBlockerService::class.java)

        service.onAccessibilityEvent(event(ig))
        service.onAccessibilityEvent(event(ig)) // same app, burst of window events

        val started = shadowOf(service).nextStartedActivity
        assertEquals(BlockActivity::class.java.name, started.component?.className)
        assertEquals(ig, started.getStringExtra(BlockActivity.EXTRA_PACKAGE))

        Thread.sleep(500) // the event is written on an IO coroutine
        val events = runBlocking { GameDatabase.get(ctx).dao().events(sessionId) }
        assertEquals(1, events.count { it.type == "BLOCKED" && it.packageName == ig })
    }

    @Test
    fun `other apps and idle state are never blocked`() {
        val service = Robolectric.setupService(AppBlockerService::class.java)
        service.onAccessibilityEvent(event(ig)) // no session
        assertNull(shadowOf(service).nextStartedActivity)

        startSession()
        service.onAccessibilityEvent(event("com.android.chrome"))
        assertNull(shadowOf(service).nextStartedActivity)

        BlockStateStore(ctx).write(null) // paused or finished
        service.onAccessibilityEvent(event(ig))
        assertNull(shadowOf(service).nextStartedActivity)
    }

    @Test
    fun `block screen renders`() {
        startSession()
        val intent = Intent(ctx, BlockActivity::class.java).putExtra(BlockActivity.EXTRA_PACKAGE, ig)
        ActivityScenario.launch<BlockActivity>(intent).use { sc ->
            sc.onActivity { a ->
                val dir = System.getenv("SCREENSHOT_DIR") ?: return@onActivity
                shadowOf(android.os.Looper.getMainLooper()).idle()
                val v = a.window.decorView
                val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                v.draw(android.graphics.Canvas(bmp))
                File(dir).mkdirs()
                File(dir, "7_blocked.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
