package com.islandrebirth.app.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.islandrebirth.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration

/**
 * End-to-end flow on Robolectric: home → setup → 1-minute focus → completion → result → build.
 * Screenshots go to build/screenshots when SCREENSHOT_DIR is set.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@org.junit.FixMethodOrder(org.junit.runners.MethodSorters.NAME_ASCENDING)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AppFlowTest {

    /** Runs before the activity launches: fresh database and the 1-minute test option enabled. */
    private val freshInstall = object : org.junit.rules.ExternalResource() {
        override fun before() {
            val ctx = ApplicationProvider.getApplicationContext<Context>()
            com.islandrebirth.app.data.GameDatabase.resetForTests()
            ctx.deleteDatabase("island.db")
            ctx.getSharedPreferences("dev", Context.MODE_PRIVATE).edit().clear().putBoolean("short_sessions", true).commit()
        }
    }

    val rule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: org.junit.rules.RuleChain = org.junit.rules.RuleChain.outerRule(freshInstall).around(rule)

    private fun shot(name: String) {
        val dir = System.getenv("SCREENSHOT_DIR") ?: return
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        File(dir).mkdirs()
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitText(text: String, timeoutMs: Long = 10_000) =
        rule.waitUntilAtLeastOneExists(hasText(text, substring = true), timeoutMs)

    @Test
    fun a_fullFocusLoopFromFreshInstall() {
        waitText("開始專注")
        waitText("100/100")
        shot("1_home")

        rule.onNodeWithText("開始專注").performClick()
        waitText("設定專注")
        rule.onNodeWithText("1 分（測試）").performClick()
        shot("2_setup")

        rule.onNodeWithText("開始專注 1 分鐘").performClick()
        waitText("專注中")
        ShadowSystemClock.advanceBy(Duration.ofSeconds(20))
        rule.mainClock.advanceTimeBy(1_000)
        shot("3_running")

        ShadowSystemClock.advanceBy(Duration.ofSeconds(45))
        rule.mainClock.advanceTimeBy(1_000)
        waitText("專注完成")
        waitText("本場結算")
        shot("4_result")

        rule.onNodeWithText("回到島嶼").performClick()
        waitText("今日目標")
        rule.onNodeWithText("今日任務").performScrollTo()
        shot("4b_today")
        waitText("建造")
        rule.onNodeWithText("🚩 開拓").performScrollTo().performClick()
        waitText("開拓領土")
        shot("5a_expand")
        rule.onNodeWithText("完成").performScrollTo().performClick()
        rule.onNodeWithText("🔨 建造").performScrollTo().performClick()
        waitText("選一個建築")
        shot("5_build")

        rule.onNodeWithText("完成").performScrollTo().performClick()
        rule.onNodeWithText("⚙ 設定").performScrollTo().performClick()
        waitText("最近紀錄")
        shot("6_settings")
    }

    @Test
    fun b_abandonFlowShowsPenalty() {
        waitText("開始專注")
        rule.onNodeWithText("開始專注").performClick()
        waitText("設定專注")
        rule.onNodeWithText("開始專注 25 分鐘").performClick()
        waitText("專注中")
        ShadowSystemClock.advanceBy(Duration.ofMinutes(3))
        rule.onNodeWithText("放棄").performClick()
        waitText("確定要放棄嗎")
        rule.onAllNodesWithTextFirst("放棄")
        waitText("已放棄")
        waitText("HP -10")
    }

    /** The dialog has a "放棄" confirm button next to the screen's own "放棄" button. */
    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTextFirst(text: String) {
        val nodes = onAllNodes(hasText(text) and androidx.compose.ui.test.hasClickAction())
        nodes.fetchSemanticsNodes().size
        nodes[nodes.fetchSemanticsNodes().size - 1].performClick()
    }
}
