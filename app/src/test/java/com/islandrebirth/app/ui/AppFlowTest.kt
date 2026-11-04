package com.islandrebirth.app.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToNode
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

/** Shared helpers for the end-to-end flows (light and dark theme). */
@OptIn(ExperimentalTestApi::class)
abstract class FlowTestBase(private val prefix: String, private val fontScale: Float = 1f) {
    private val freshInstall = object : org.junit.rules.ExternalResource() {
        override fun before() {
            val ctx = ApplicationProvider.getApplicationContext<Context>()
            com.islandrebirth.app.data.GameDatabase.resetForTests()
            ctx.deleteDatabase("island.db")
            ctx.getSharedPreferences("dev", Context.MODE_PRIVATE).edit().clear().putBoolean("short_sessions", true).commit()
            org.robolectric.RuntimeEnvironment.setFontScale(fontScale)
        }
    }

    val rule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: org.junit.rules.RuleChain = org.junit.rules.RuleChain.outerRule(freshInstall).around(rule)

    protected fun shot(name: String) {
        val dir = System.getenv("SCREENSHOT_DIR") ?: return
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        File(dir).mkdirs()
        File(dir, "$prefix$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    protected fun waitText(text: String, timeoutMs: Long = 10_000) =
        rule.waitUntilAtLeastOneExists(hasText(text, substring = true), timeoutMs)

    protected fun waitTag(tag: String, timeoutMs: Long = 10_000) =
        rule.waitUntilAtLeastOneExists(hasTestTag(tag), timeoutMs)

    protected fun tab(name: String) = rule.onNodeWithTag("tab-$name").performClick()
}

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@org.junit.FixMethodOrder(org.junit.runners.MethodSorters.NAME_ASCENDING)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AppFlowTest : FlowTestBase("") {

    @Test
    fun a_fullFocusLoopThroughEveryTab() {
        waitTag("island-map")
        waitText("Lv 1")
        shot("1_island")

        tab("focus")
        waitTag("btn-start")
        rule.onNodeWithText("1 分（測試）").performClick()
        shot("2_focus")

        rule.onNodeWithTag("btn-start").performClick()
        waitText("專注中")
        ShadowSystemClock.advanceBy(Duration.ofSeconds(20))
        rule.mainClock.advanceTimeBy(1_000)
        shot("3_running")

        ShadowSystemClock.advanceBy(Duration.ofSeconds(45))
        rule.mainClock.advanceTimeBy(1_000)
        waitText("專注完成")
        waitTag("btn-back-island")
        shot("4_result")
        rule.onNodeWithTag("btn-back-island").performClick()
        waitTag("island-map")

        tab("today")
        waitText("今日目標")
        shot("5_today")

        tab("island")
        waitTag("btn-expand")
        rule.onNodeWithTag("btn-expand").performClick()
        waitText("開拓領土")
        shot("6_expand")
        rule.onNodeWithTag("expand-done").performClick()
        rule.onNodeWithTag("btn-build").performClick()
        waitTag("build-done")
        shot("7_build")
        rule.onNodeWithTag("build-done").performClick()

        tab("shop")
        waitTag("shop-grid")
        shot("8_shop")

        tab("settings")
        waitText("每日目標")
        shot("9_settings")
    }

    @Test
    fun b_abandonFlowShowsPenalty() {
        waitTag("island-map")
        tab("focus")
        waitTag("btn-start")
        rule.onNodeWithTag("btn-start").performClick()
        waitText("專注中")
        ShadowSystemClock.advanceBy(Duration.ofMinutes(3))
        rule.onNodeWithTag("btn-abandon").performClick()
        waitText("確定要放棄嗎")
        rule.onNodeWithTag("confirm-abandon").performClick()
        waitText("已放棄")
        // About 22 minutes left (the test clock lands on 22 or 23): HP −16 or −17.
        waitText("HP −1") // the settlement note, written with a real minus sign
    }

    @Test
    fun d_shopSimulatedPaymentGrantsDiamondsAndMembership() {
        waitTag("island-map")
        waitTag("pill-diamonds")
        rule.onNodeWithTag("pill-diamonds").performClick()
        waitTag("shop-diamonds")
        shot("10_shop_diamonds")
        rule.onNodeWithTag("buy-diamonds_60").performClick()
        waitTag("checkout")
        shot("11_checkout")
        rule.onNodeWithTag("confirm-purchase").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("checkout-success")
        shot("11b_checkout_success")
        val dao = com.islandrebirth.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        org.junit.Assert.assertEquals(60, kotlinx.coroutines.runBlocking { dao.player()!!.diamonds })
        rule.onNodeWithTag("checkout-done").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("shop-sections")

        rule.onNodeWithTag("shop-tab-MEMBERSHIP").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("buy-membership")
        rule.onNodeWithTag("buy-membership").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("confirm-purchase")
        rule.onNodeWithTag("confirm-purchase").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("checkout-success")
        waitText("島主月卡 30 天")
        org.junit.Assert.assertTrue(kotlinx.coroutines.runBlocking { dao.player()!!.subscriptionUntilMs } > System.currentTimeMillis())
        rule.onNodeWithTag("checkout-done").performSemanticsAction(SemanticsActions.OnClick)

        kotlinx.coroutines.runBlocking { dao.updatePlayer(dao.player()!!.copy(coins = 100)) } // new islands start at 0 coins
        rule.onNodeWithTag("shop-tab-ITEMS").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("buy-POTION_SMALL")
        rule.onNodeWithTag("buy-POTION_SMALL").performSemanticsAction(SemanticsActions.OnClick)
        waitText("買了小傷藥")
    }

    @Test
    fun e_shopShowsEveryBuildingByCategoryAndBuysIntoTheBag() {
        waitTag("island-map")
        val dao = com.islandrebirth.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        kotlinx.coroutines.runBlocking { dao.updatePlayer(dao.player()!!.copy(coins = 200)) } // new islands start at 0
        tab("shop")
        waitTag("shop-grid")
        // The category chips scroll sideways; bring each into view before tapping it.
        fun pick(label: String) {
            rule.onNodeWithTag("filter-row").performScrollToNode(hasTestTag("filter-$label"))
            rule.onNodeWithTag("filter-$label").performSemanticsAction(SemanticsActions.OnClick)
        }
        pick("家具")
        waitText("野餐桌")
        pick("地板")
        waitText("木地板")
        pick("植物")
        // A Lv100 building is shown (not hidden), just locked.
        rule.onNodeWithTag("shop-grid").performScrollToNode(hasTestTag("card-ETERNAL_TREE"))
        waitText("永恆之樹")
        shot("13_shop_plants")
        rule.onNodeWithTag("shop-grid").performScrollToNode(hasTestTag("card-PALM"))
        rule.onNodeWithTag("card-PALM").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("building-detail")
        shot("14_building_detail")
        rule.onNodeWithTag("buy-building").performSemanticsAction(SemanticsActions.OnClick)
        waitText("放進背包了")
        waitTag("place-from-bag")
        rule.onNodeWithTag("place-from-bag").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("build-done")
    }

    @Test
    fun c_hpZeroSendsAWildfireAcrossTheIsland() {
        waitTag("island-map")
        // Bring the island to the brink: HP 5, then give up a session (−14).
        val dao = com.islandrebirth.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        kotlinx.coroutines.runBlocking { dao.updatePlayer(dao.player()!!.copy(hp = 5)) }
        tab("focus")
        waitTag("btn-start")
        rule.onNodeWithTag("btn-start").performClick()
        waitText("專注中")
        ShadowSystemClock.advanceBy(Duration.ofMinutes(3))
        rule.onNodeWithTag("btn-abandon").performClick()
        waitText("確定要放棄嗎")
        rule.onNodeWithTag("confirm-abandon").performClick()
        waitText("大火燒過了整座島")
        shot("fire_1_result")

        rule.onNodeWithTag("btn-back-island").performClick()
        waitTag("island-map")
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(1_800) // mid-sweep
        shot("fire_2_burning")
        rule.mainClock.advanceTimeBy(4_000)
        rule.mainClock.autoAdvance = true
        waitText("25 塊土地燒焦") // the whole 5×5 start burned
        shot("fire_3_scorched")
        val p = kotlinx.coroutines.runBlocking { dao.player()!! }
        org.junit.Assert.assertEquals(0, p.hp)
    }
}

/** Same screens in dark theme, checked separately (never inferred from light). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
class DarkThemeScreensTest : FlowTestBase("dark_") {

    @Test
    fun tabsRenderInDarkTheme() {
        waitTag("island-map")
        shot("1_island")
        tab("today")
        waitText("今日目標")
        shot("5_today")
        tab("focus")
        waitTag("btn-start")
        shot("2_focus")
        tab("shop")
        waitTag("shop-grid")
        shot("8_shop")
        tab("settings")
        waitText("每日目標")
        rule.onNodeWithTag("settings-list").performScrollToNode(hasText("清除所有資料"))
        shot("9_settings")
    }
}

/** Largest-text check: screens must stay usable at 1.5× system font size. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class LargeTextScreensTest : FlowTestBase("large_", fontScale = 1.5f) {

    @Test
    fun tabsRenderWithLargeText() {
        waitTag("island-map")
        shot("1_island")
        tab("today")
        waitText("今日目標")
        shot("5_today")
        tab("focus")
        waitTag("btn-start")
        shot("2_focus")
    }
}
