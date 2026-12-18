package com.islandsurvival.app.ui

import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsEnabled
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.islandsurvival.app.ui.CoachMarks
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.MainActivity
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
abstract class FlowTestBase(
    private val prefix: String,
    private val fontScale: Float = 1f,
    private val onboarded: Boolean = true,
    /** Start without the sign-in page (only LoginFlowTest looks at it). */
    private val skipLogin: Boolean = true,
) {
    private val freshInstall = object : org.junit.rules.ExternalResource() {
        override fun before() {
            // AndroidViewModelFactory keeps a static instance holding the first test's Application;
            // without this every later test's ViewModel would read that app's database and prefs.
            androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory::class.java
                .getDeclaredField("_instance").apply { isAccessible = true }.set(null, null)
            val ctx = ApplicationProvider.getApplicationContext<Context>()
            com.islandsurvival.app.data.GameDatabase.resetForTests()
            ctx.deleteDatabase("island.db")
            ctx.getSharedPreferences("dev", Context.MODE_PRIVATE).edit().clear().putBoolean("short_sessions", true).putBoolean("tools_visible", true)
                .putBoolean("skip_login", skipLogin).commit()
            ctx.getSharedPreferences("cloud", Context.MODE_PRIVATE).edit().clear().commit() // signed out
            ctx.getSharedPreferences(com.islandsurvival.app.platform.CloudStore.ISLAND_PREFS, Context.MODE_PRIVATE).edit().clear().commit() // nobody's island
            // Most flows start on the island; OnboardingFlowTest covers the first-launch setup.
            ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().clear().putBoolean("onboarded", onboarded).putBoolean("tutorial_done", onboarded)
                .putBoolean("new_year_2027_seen", true).commit() // a run on 2027-01-01 mustn't get the animation over every test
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

    /** The screen with the open dialog drawn on top (a dialog is its own window). */
    protected fun shotDialog(name: String) {
        val dir = System.getenv("SCREENSHOT_DIR") ?: return
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        val screen = rule.activity.window.decorView
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window?.decorView ?: return shot(name)
        val bmp = Bitmap.createBitmap(screen.width, screen.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread {
            val c = android.graphics.Canvas(bmp)
            screen.draw(c)
            c.drawColor(android.graphics.Color.argb(0x80, 0, 0, 0))
            c.save()
            c.translate((screen.width - dialog.width) / 2f, (screen.height - dialog.height) / 2f)
            dialog.draw(c)
            c.restore()
        }
        File(dir).mkdirs()
        File(dir, "$prefix$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    protected fun waitText(text: String, timeoutMs: Long = 10_000) =
        explain("text \"$text\"") { rule.waitUntilAtLeastOneExists(hasText(text, substring = true), timeoutMs) }

    protected fun waitTag(tag: String, timeoutMs: Long = 10_000) =
        explain("tag \"$tag\"") { rule.waitUntilAtLeastOneExists(hasTestTag(tag), timeoutMs) }

    private fun shown(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    /**
     * Opens one settings page from the 我的 tab: the player's own pages (信箱, 帳號, 我的島, 好友)
     * are listed on 我的 itself, the rest behind its 設定 button.
     */
    protected fun openSettings(section: String) {
        if (section in setOf("INBOX", "ACCOUNT", "ISLAND", "FRIENDS")) {
            settingsBack()
            if (shown("settings-categories")) {
                rule.onNodeWithContentDescription("返回").performClick()
                waitTag("me-list")
            }
            waitTag("me-list")
            rule.onNodeWithTag("me-list").performScrollToNode(hasTestTag("settings-cat-$section"))
        } else {
            if (!shown("settings-categories")) settingsBack()
            if (!shown("settings-categories")) {
                rule.onNodeWithTag("me-list").performScrollToNode(hasTestTag("open-settings"))
                tapUntil("open-settings", "settings-categories")
            }
            rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("settings-cat-$section"))
        }
        tapUntil("settings-cat-$section", "settings-back")
    }

    /** Back from a settings page to the list it was opened from (the 設定 page or 我的). */
    protected fun settingsBack() {
        repeat(5) {
            if (shown("settings-categories") || shown("me-list")) return
            rule.onNodeWithContentDescription("返回").performClick()
            try {
                rule.waitUntil(2_000) { shown("settings-categories") || shown("me-list") }
                return
            } catch (_: androidx.compose.ui.test.ComposeTimeoutException) {
                // try again
            }
        }
        rule.waitUntil(5_000) { shown("settings-categories") || shown("me-list") }
    }

    /**
     * Taps [clickTag] until [expectTag] shows up (at most five taps). A tap that lands while the
     * tab cross-fade is still running can be lost on Robolectric.
     */
    protected fun tapUntil(clickTag: String, expectTag: String) {
        repeat(5) {
            if (rule.onAllNodesWithTag(expectTag).fetchSemanticsNodes().isNotEmpty()) return
            if (rule.onAllNodesWithTag(clickTag).fetchSemanticsNodes().isNotEmpty()) rule.onNodeWithTag(clickTag).performClick()
            try {
                rule.waitUntilAtLeastOneExists(hasTestTag(expectTag), 2_000)
                return
            } catch (_: androidx.compose.ui.test.ComposeTimeoutException) {
                // try again
            }
        }
        waitTag(expectTag)
    }

    /** On a timeout, say what was awaited and what the screen showed (the CI log is all we get). */
    private fun explain(what: String, wait: () -> Unit) {
        try {
            wait()
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            val tree = runCatching { rule.onRoot(useUnmergedTree = false).printToString(maxDepth = 40) }.getOrElse { "(tree unavailable: $it)" }
            throw AssertionError("Timed out waiting for $what. Screen:\n$tree", e)
        }
    }

    /** Opens a tab; 專注 is a button on the island since 0.22.0 (背包 took its place in the bar). */
    protected fun tab(name: String) {
        if (name == "focus") {
            rule.onNodeWithTag("tab-island").performClick()
            waitTag("btn-focus")
            rule.onNodeWithTag("btn-focus").performClick()
        } else {
            rule.onNodeWithTag("tab-$name").performClick()
        }
    }
}

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@org.junit.FixMethodOrder(org.junit.runners.MethodSorters.NAME_ASCENDING)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AppFlowTest : FlowTestBase("") {

    @Test
    fun a_fullFocusLoopThroughEveryTab() {
        // The first test of the run also warms Robolectric up and creates the database: allow longer.
        waitTag("island-map", 30_000)
        waitText("Lv 1")
        shot("1_island")

        tab("focus")
        waitTag("btn-start")
        rule.onNodeWithText("1 分（測試）").performClick()
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("tag-picker"))
        rule.onNodeWithTag("tag-picker").performClick()
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("tag-STUDY"))
        rule.onNodeWithTag("tag-STUDY").performClick()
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

        // 我的 → 紀錄: this week's card leads to the statistics, where the session shows under its tag.
        tab("settings")
        waitTag("me-list")
        rule.onNodeWithTag("me-list").performScrollToNode(hasTestTag("me-sections"))
        tapUntil("me-tab-RECORDS", "open-stats")
        rule.onNodeWithTag("me-list").performScrollToNode(hasTestTag("open-stats"))
        shot("5b_me_records")
        rule.onNodeWithTag("open-stats").performClick()
        waitTag("stats-totals")
        waitText("1 場")
        rule.onNodeWithTag("stats-list").performScrollToNode(hasTestTag("stats-tags"))
        waitText("讀書")
        shot("5c_stats")
        // The range buttons are at the top, scrolled away by now: back up to them first.
        rule.onNodeWithTag("stats-list").performScrollToNode(hasTestTag("range-QUARTER"))
        rule.onNodeWithTag("range-QUARTER").performClick()
        // A toast at the top can sit over the range buttons and take the tap: then pick it directly.
        val statsVm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        rule.waitForIdle()
        if (statsVm.statsRange != com.islandsurvival.app.domain.StatsRange.QUARTER) {
            rule.runOnUiThread { statsVm.statsRange = com.islandsurvival.app.domain.StatsRange.QUARTER }
        }
        waitTag("heat-calendar")
        shot("5d_stats_calendar")
        rule.activity.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        // Back on the same bookmark; the quests are on 今日.
        waitTag("open-stats")
        tab("today")
        tapUntil("today-tab-QUESTS", "quests-card")
        shot("5e_today_quests")
        // The monthly pass: free track open, 豪華版 offered, this week's goals listed.
        tapUntil("today-tab-PASS", "pass-header")
        waitTag("pass-buy-premium")
        rule.onNodeWithTag("today-list").performScrollToNode(hasTestTag("pass-weekly"))
        shot("5f_today_pass")
        rule.onNodeWithTag("today-list").performScrollToNode(hasTestTag("pass-tier-10"))
        waitText("開通豪華版")
        tapUntil("today-tab-OVERVIEW", "goal-card")

        tab("bag")
        waitTag("bag-tab")
        waitTag("bag-search")
        shot("5b_bag")
        // 1.0.0: chips narrow the bag down, and the search looks through all of it.
        rule.onNodeWithTag("bag-filter-buildings").performClick()
        waitText("還沒有建築")
        rule.onNodeWithTag("bag-filter-all").performClick()
        rule.onNodeWithTag("bag-search").performTextInput("休息")
        waitTag("use-REST_TICKET")
        rule.onNodeWithTag("bag-search-clear").performClick()
        rule.onNodeWithTag("bag-search").performTextInput("沒有這個東西")
        waitText("找不到「沒有這個東西」")
        rule.onNodeWithTag("bag-search-clear").performClick()

        tab("island")
        waitTag("btn-build")
        tapUntil("btn-build", "build-done")
        waitTag("build-go-shop") // a new island has nothing in the bag yet
        shot("7_build")
        // 開拓 is a tool in the build menu now. Nothing claimed yet: both steps are disabled.
        rule.onNodeWithTag("tool-EXPAND").performClick()
        waitTag("expand-undo")
        rule.onNodeWithTag("expand-undo").assertIsNotEnabled()
        rule.onNodeWithTag("expand-redo").assertIsNotEnabled()
        shot("6_expand")
        rule.onNodeWithTag("build-done").performClick()

        tab("shop")
        waitTag("shop-grid")
        shot("8_shop")

        tab("settings")
        waitTag("me-list")
        waitTag("me-profile")
        shot("9_me")
        tapUntil("open-settings", "settings-categories")
        shot("9_settings")
        // Without a Supabase project in the build, the account page says the cloud is off.
        if (!com.islandsurvival.app.platform.CloudConfig.configured) {
            openSettings("ACCOUNT")
            waitText("雲端功能尚未設定")
            settingsBack()
        }

        // The guard lists what it still needs.
        openSettings("PERMISSIONS")
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("blocker-setup"))
        waitText("封印守護：兩項都要開")
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("blocker-step-OVERLAY"))
        waitText("顯示在其他應用程式上層")
        shot("9f_settings_blocker")
        settingsBack()

        // Raise the level (a test hook since 0.85.2 took the test tools out of the app).
        val vmLevel = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        rule.runOnUiThread { vmLevel.setLevelForTest(13) }
        // Raising the level plays the level-up celebration (without gifts).
        waitTag("level-up")
        rule.onNodeWithTag("level-up-level", useUnmergedTree = true).assertTextEquals("Lv 13")
        assertTrue(rule.onAllNodesWithText("金幣 +", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        shot("9e_settings_level")
        rule.onNodeWithTag("level-up-ok", useUnmergedTree = true).performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("level-up").fetchSemanticsNodes().isEmpty() }
        // Every chapter passed on the way plays next, in order: Lv5's, then Lv10's.
        waitTag("story")
        waitText("第一章：第一片綠")
        rule.onNodeWithTag("story-skip").performClick()
        waitText("第二章：遠方的船")
        rule.onNodeWithTag("story-skip").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("story").fetchSemanticsNodes().isEmpty() }

        // Skip a session: a 45-minute session settles as completed right away.
        val dao = com.islandsurvival.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        val sessionsBefore = kotlinx.coroutines.runBlocking { dao.countCompletedSessions() }
        rule.runOnUiThread { vmLevel.skipFocusForTest(45) }
        waitText("專注完成")
        waitTag("btn-back-island")
        org.junit.Assert.assertEquals(sessionsBefore + 1, kotlinx.coroutines.runBlocking { dao.countCompletedSessions() })
        org.junit.Assert.assertEquals(45, kotlinx.coroutines.runBlocking { dao.observeRecentSessions(1).first().first().effectiveMinutes })
        // The version line no longer unlocks anything: the tools come with the Admin role.
        rule.onNodeWithTag("btn-back-island").performClick()
        tab("settings")
        openSettings("ABOUT")
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("version"))
        assertTrue(rule.onAllNodesWithText("隱藏").fetchSemanticsNodes().isEmpty())
        // 問題回報 and 建議回饋 are written in the app; 送出 waits for some text.
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        rule.onNodeWithTag("report-problem").performScrollTo().performClick()
        waitTag("feedback-page")
        waitText("發生了什麼")
        rule.onNodeWithTag("feedback-send").assertIsNotEnabled()
        rule.onNodeWithTag("feedback-body").performTextInput("按專注就閃退")
        rule.onNodeWithTag("feedback-send").assertIsEnabled()
        shot("10b_feedback")
        rule.runOnUiThread { vm.back() }
        waitTag("settings-list")
        rule.onNodeWithTag("send-idea").performScrollTo().performClick()
        waitText("想要什麼功能")
        rule.runOnUiThread { vm.back() }
        waitTag("settings-list")
        // 0.85.13: the closed test is over, so the feedback form button is gone.
        assertTrue(rule.onAllNodesWithTag("test-feedback-form").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithText("封閉測試回饋表單").fetchSemanticsNodes().isEmpty())
        shot("10c_about")
        settingsBack()
        waitTag("settings-cat-DATA")
        // 0.85.2: no 測試工具 or 管理員 page in the app any more (they are on the admin website).
        assertTrue(rule.onAllNodesWithTag("settings-cat-DEV").fetchSemanticsNodes().isEmpty())
        openSettings("DATA")
        waitText("清除所有資料")
        settingsBack()
        openSettings("APPEARANCE")

        // Picking a colour theme switches dynamic colour off and is remembered.
        rule.onNodeWithTag("palette-OCEAN").performClick()
        val ui = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("ui", Context.MODE_PRIVATE)
        rule.waitUntil(5_000) { ui.getString("palette", null) == "OCEAN" }
        org.junit.Assert.assertFalse(ui.getBoolean("dynamic_color", true))
        shot("9b_settings_ocean")
        rule.onNodeWithTag("palette-AMBER").performClick()
        rule.waitUntil(5_000) { ui.getString("palette", null) == "AMBER" }
        tab("island")
        tab("today")
        waitText("今日目標")
        shot("9c_today_amber") // the original amber look
        tab("shop")
        rule.onNodeWithTag("shop-tab-DIAMONDS").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("bundle-bundle_starter") // bundles sit in the grid like the packs
        shot("9d_bundles_amber")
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
        waitTag("bundle-bundle_starter")
        shot("10_shop_diamonds")
        rule.onNodeWithTag("shop-diamonds").performScrollToNode(hasTestTag("buy-diamonds_80"))
        rule.onNodeWithTag("buy-diamonds_80").performClick()
        waitTag("checkout")
        shot("11_checkout")
        rule.onNodeWithTag("confirm-purchase").performSemanticsAction(SemanticsActions.OnClick)
        waitText("付款處理中")
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(500) // second step of the payment sequence
        shot("11a_checkout_processing")
        rule.mainClock.autoAdvance = true
        waitTag("checkout-success")
        shot("11b_checkout_success")
        val dao = com.islandsurvival.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        org.junit.Assert.assertEquals(80, kotlinx.coroutines.runBlocking { dao.player()!!.diamonds })
        rule.onNodeWithTag("checkout-done").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("shop-sections")
        // 禮包碼 is a button at the top right of the shop; signed out, it asks to sign in first.
        rule.onNodeWithTag("open-gift-code").performClick()
        waitTag("gift-code")
        waitText("登入 Google 帳號後才能兌換禮包碼")
        rule.onNodeWithText("取消").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("gift-code").fetchSemanticsNodes().isEmpty() }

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
        // Lv1: 堆肥 (Lv2) is shown see-through; 小焦土修復劑 (Lv3) is a "？" card.
        waitText("堆肥")
        rule.onNodeWithTag("shop-items").performScrollToNode(hasTestTag("item-FERTILIZER_SMALL"))
        rule.onNode(androidx.compose.ui.test.hasAnyAncestor(hasTestTag("item-FERTILIZER_SMALL")) and hasText("？？？")).assertExists()
        assertTrue(rule.onAllNodesWithText("小焦土修復劑").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithTag("shop-items").performScrollToNode(hasTestTag("item-POTION_SMALL"))
        shot("12a_shop_items")
        rule.onNodeWithTag("buy-POTION_SMALL").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("item-qty-value")
        rule.onNodeWithTag("item-qty-plus").performClick() // 100 coins at the member price: up to 2
        rule.onNodeWithTag("confirm-buy").performClick()
        waitText("買好了：小傷藥 ×2")

        // Bundles: the starter pack grants its contents and then shows as bought.
        rule.onNodeWithTag("shop-tab-DIAMONDS").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("buy-bundle_starter")
        rule.onNodeWithTag("buy-bundle_starter").performSemanticsAction(SemanticsActions.OnClick)
        // First the contents, each with what it does; 確認付款 goes on to the checkout.
        waitTag("bundle-detail")
        waitText("禮包內容")
        waitText("開拓一塊相鄰的土地")
        shot("12a_bundle_detail")
        rule.onNodeWithTag("confirm-bundle").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("confirm-purchase")
        shot("12_checkout_bundle")
        rule.onNodeWithTag("confirm-purchase").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("checkout-success")
        waitText("開拓旗 ×3")
        rule.onNodeWithTag("checkout-done").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("buy-bundle_starter")
        waitText("已購買")
    }

    @Test
    fun f_aFullStallRunsTheServingGame() {
        waitTag("island-map")
        val dao = com.islandsurvival.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        // A tent placed an hour ago, and a 30-minute session since: its bar is full.
        val placedAt = System.currentTimeMillis() - 3_600_000L
        val stallId = kotlinx.coroutines.runBlocking {
            dao.updatePlayer(dao.player()!!.copy(coins = 0))
            val id = dao.insertBuilding(com.islandsurvival.app.data.BuildingEntity(type = "TENT", x = 3, y = 3, createdAtMs = placedAt))
            dao.insertSession(
                com.islandsurvival.app.data.FocusSessionEntity(
                    targetMinutes = 30, status = "COMPLETED", wallStartMs = placedAt + 60_000, elapsedStartMs = 0, bootCount = 0,
                    pausedTotalMs = 0, pauseCount = 0, pauseStartElapsedMs = null, pauseStartWallMs = null, pausesWall = "",
                    endWallMs = placedAt + 31 * 60_000L, activeMsAtEnd = 30 * 60_000L, crossedReboot = false, clockChanged = false,
                    emergencyReason = null, effectiveMinutes = 30, settled = true,
                ),
            )
            id
        }
        // The stall and session went straight into the database: read the village again and
        // wait for it (otherwise it may still show what was read before them).
        val vm0 = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        repeat(100) {
            if (vm0.village.stalls.any { it.id == stallId && it.ready }) return@repeat
            rule.runOnUiThread { vm0.refreshDaily() }
            rule.waitForIdle()
            Thread.sleep(100)
        }
        assertTrue("stall not ready: ${vm0.village.stalls}", vm0.village.stalls.any { it.id == stallId && it.ready })
        // No coins on the island's HUD; 今日 → 島上生活 has each stall's bar.
        assertTrue(rule.onAllNodesWithTag("pill-harvest").fetchSemanticsNodes().isEmpty())
        // A ready stall is a reward waiting: the 任務 tab and its 總覽 bookmark get a red dot (0.83.5).
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("tab-dot-today", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        tab("today")
        tapUntil("today-tab-OVERVIEW", "goal-card") // the day is loaded
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("today-dot-OVERVIEW", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("today-list").performScrollToNode(hasTestTag("village"))
        waitText("可以營業了")
        shot("17_stalls")
        tapUntil("open-stall-$stallId", "stall-sheet")
        waitTag("serve-bar")
        // Three dishes, served right on the middle of the zone: 完美 ×3, +45%.
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        repeat(com.islandsurvival.app.domain.StallGame.ROUNDS) {
            rule.runOnUiThread { vm.stallGame?.let { g -> vm.serveDish(g.zones[g.round]) } }
            rule.waitForIdle()
        }
        repeat(100) { if (vm.stallGame?.paid == null) { rule.waitForIdle(); Thread.sleep(50) } }
        val reward = com.islandsurvival.app.domain.StallRules.reward(com.islandsurvival.app.domain.BuildingType.TENT)
        org.junit.Assert.assertEquals(com.islandsurvival.app.domain.StallGame.total(reward, 45), vm.stallGame?.paid)
        waitTag("stall-done")
        org.junit.Assert.assertEquals(com.islandsurvival.app.domain.StallGame.total(reward, 45), kotlinx.coroutines.runBlocking { dao.player()!!.coins })
        rule.onNodeWithTag("stall-close").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("stall-sheet").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun e_shopShowsEveryBuildingByCategoryAndBuysIntoTheBag() {
        waitTag("island-map")
        val dao = com.islandsurvival.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        kotlinx.coroutines.runBlocking { dao.updatePlayer(dao.player()!!.copy(coins = 200)) } // new islands start at 0
        tab("shop")
        waitTag("shop-grid")
        // The category chips scroll sideways; bring each into view before tapping it.
        fun pick(label: String) {
            rule.onNodeWithTag("filter-row").performScrollToNode(hasTestTag("filter-$label"))
            rule.onNodeWithTag("filter-$label").performSemanticsAction(SemanticsActions.OnClick)
        }
        pick("家具")
        // Lv1: the next level's furniture is shown see-through; anything further is a "？" card.
        waitText("長椅") // Lv2
        assertTrue(rule.onAllNodesWithText("野餐桌").fetchSemanticsNodes().isEmpty()) // Lv3: hidden
        rule.onNodeWithTag("shop-grid").performScrollToNode(hasTestTag("card-PICNIC_TABLE"))
        rule.onNode(hasTestTag("card-PICNIC_TABLE") and hasContentDescription("尚未揭曉的建築，Lv3 解鎖")).assertExists()
        pick("地板")
        waitText("木地板")
        pick("冬季限定")
        waitText("雪球堆")
        shot("13_shop_winter")
        pick("植物")
        // A Lv100 building is a "？" card that only says when it unlocks; tapping it tells the level.
        rule.onNodeWithTag("shop-grid").performScrollToNode(hasTestTag("card-ETERNAL_TREE"))
        rule.onNode(hasTestTag("card-ETERNAL_TREE") and hasContentDescription("尚未揭曉的建築，Lv100 解鎖")).assertExists()
        assertTrue(rule.onAllNodesWithText("永恆之樹").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithTag("card-ETERNAL_TREE").performSemanticsAction(SemanticsActions.OnClick)
        waitText("升到 Lv100 就會揭曉")
        assertTrue(rule.onAllNodesWithTag("building-detail").fetchSemanticsNodes().isEmpty())
        shot("13_shop_plants")
        rule.onNodeWithTag("shop-grid").performScrollToNode(hasTestTag("card-PALM"))
        rule.onNodeWithTag("card-PALM").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("building-detail")
        shot("14_building_detail")
        rule.onNodeWithTag("buy-building").performSemanticsAction(SemanticsActions.OnClick)
        // Bought: a message says so and the page closes, ready for the next purchase. The message
        // can come and go while the page closes, so the bag count (×1 on the card) counts too.
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("買好了：椰子樹", substring = true).fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodes(hasTestTag("card-PALM") and hasText("×1", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("building-detail").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithTag("card-PALM").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("place-from-bag")
        rule.onNodeWithTag("place-from-bag").performSemanticsAction(SemanticsActions.OnClick)
        // Picking a building folds the build menu so the map is free to tap.
        waitTag("build-collapsed")
        waitTag("build-done")
        shot("15_build_collapsed")
        rule.onNodeWithTag("build-change").performSemanticsAction(SemanticsActions.OnClick)
        waitText("背包 ×1")
    }

    @Test
    fun c_hpZeroSendsAWildfireAcrossTheIsland() {
        waitTag("island-map")
        // Bring the island to the brink: HP 5, then give up a session (−14).
        val dao = com.islandsurvival.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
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
        // HP hit 0: Game Over plays over the result (Lv1 stays Lv1, its XP gone).
        waitTag("game-over")
        rule.mainClock.advanceTimeBy(6_000)
        waitText("已經是 Lv 1，等級不再下降")
        rule.onNodeWithTag("game-over-ok", useUnmergedTree = true).performScrollTo().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("game-over").fetchSemanticsNodes().isEmpty() }
        org.junit.Assert.assertEquals(0, kotlinx.coroutines.runBlocking { dao.player()!!.xp })
        shot("fire_1_result")

        rule.onNodeWithTag("btn-back-island").performClick()
        waitTag("island-map")
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(1_800) // mid-sweep
        shot("fire_2_burning")
        rule.mainClock.advanceTimeBy(4_000)
        rule.mainClock.autoAdvance = true
        waitText("大火燒過全島") // the map notice once the whole island burned
        shot("fire_3_scorched")
        val p = kotlinx.coroutines.runBlocking { dao.player()!! }
        org.junit.Assert.assertEquals(0, p.hp)
        // The whole 5×5 start island burned.
        org.junit.Assert.assertEquals(25, kotlinx.coroutines.runBlocking { dao.tiles().count { it.damaged } })
    }

    /** A friend's island from the Friends page (0.81.8), and an islander up close. */
    @Test
    fun neighbourIslandBoardAndIslanders() {
        waitTag("island-map", 30_000)
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val dao = com.islandsurvival.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        kotlinx.coroutines.runBlocking { dao.updatePlayer(dao.player()!!.copy(coins = 200)) }
        rule.runOnUiThread { vm.buyBuilding(com.islandsurvival.app.domain.BuildingType.PALM, 2) }
        settle { (kotlinx.coroutines.runBlocking { dao.inventory("PALM")?.count } ?: 0) == 2 }
        org.junit.Assert.assertEquals(vm.message, 2, kotlinx.coroutines.runBlocking { dao.inventory("PALM")?.count })

        // 0.81.8: no 鄰居 button and no NPC: 朋友 and 信箱 on the left; friends' islands are
        // visited from the Friends page.
        waitTag("home-friends")
        waitTag("home-inbox")
        assertTrue(rule.onAllNodesWithTag("neighbor-handle").fetchSemanticsNodes().isEmpty())
        shot("30_home_buttons")
        val tiles = (0..6).flatMap { x -> (0..6).map { y -> com.islandsurvival.app.domain.WorldTile(x, y, com.islandsurvival.app.domain.Terrain.GRASS, owned = true, damaged = false) } }
        val friend = com.islandsurvival.app.domain.Friend("u9", "u9", "林小晴", "晴天島", 12, "accepted", false, false, false, null)
        rule.runOnUiThread {
            vm.friendIslandForTest(friend, com.islandsurvival.app.domain.VisitedIsland("林小晴", "晴天島", 12, tiles, emptyList(), canBuild = false))
        }
        rule.onNodeWithTag("home-friends").performClick()
        waitTag("friend-list")
        waitText("拜訪島嶼")
        rule.onNodeWithTag("friend-visit").performClick()
        // The camera sails to their island, with help-build and the board.
        waitTag("neighbor-bar")
        waitText("晴天島")
        waitText("朋友・林小晴")
        rule.onNodeWithTag("neighbor-board").assertExists()
        // 0.81.9: helping build needs their yes first.
        waitText("申請幫忙蓋")
        waitText("得先經過對方同意")
        shot("31_friend_island")
        rule.runOnUiThread { vm.buildPermissionsForTest(listOf(com.islandsurvival.app.domain.BuildPermission("u9", mine = false, accepted = false))) }
        waitText("等對方同意")
        rule.runOnUiThread { vm.buildPermissionsForTest(listOf(com.islandsurvival.app.domain.BuildPermission("u9", mine = false, accepted = true))) }
        waitText("你蓋的建築，對方下次打開 App 就會出現在島上")
        rule.onNodeWithText("申請幫忙蓋").assertDoesNotExist()
        shot("31b_friend_island_allowed")
        // ‹ 返回 goes home and back to the Friends page it came from.
        rule.onNodeWithTag("neighbor-home").performClick()
        settle { vm.neighborIndex == null && vm.tab == Tab.SETTINGS }
        waitTag("friend-list")
        // A new island (here: all data cleared while visiting) puts the camera home.
        rule.runOnUiThread { vm.visitFriendIsland(friend) }
        settle { vm.neighborIndex != null }
        settle { vm.mapOnFriendIsland }
        val tick = vm.homeCameraTick
        rule.runOnUiThread { vm.clearAllData() }
        settle { vm.homeCameraTick > tick && vm.neighborIndex == null }
        settle { !vm.mapOnFriendIsland }
        // 0.82.1: after that (as after any sign-in or cloud download), 拜訪島嶼 from the Friends
        // page still sails to their island — the island page coming back used to send it home.
        rule.runOnUiThread {
            vm.friendIslandForTest(friend, com.islandsurvival.app.domain.VisitedIsland("林小晴", "晴天島", 12, tiles, emptyList(), canBuild = false))
            vm.openFriends()
        }
        waitTag("friend-list")
        rule.onNodeWithTag("friend-visit").performClick()
        waitTag("neighbor-bar")
        settle { vm.mapOnFriendIsland }
        shot("31c_friend_island_after_reset")
        rule.onNodeWithTag("neighbor-home").performClick()
        settle { vm.neighborIndex == null }
        rule.runOnUiThread { vm.selectTab(Tab.ISLAND) }
        waitTag("island-map")
        // 1.0.0: no fishing any more.
        assertTrue(rule.onAllNodesWithTag("btn-fish").fetchSemanticsNodes().isEmpty())

        // 0.81.6: 露米 is not on the map any more; today's island event pays once.
        assertTrue(rule.onAllNodesWithTag("open-guide").fetchSemanticsNodes().isEmpty())
        waitTag("island-event-chip")
        val waitingBefore = vm.eventsWaiting
        rule.onNodeWithTag("island-event-chip").performClick()
        waitTag("island-event")
        shotDialog("34b_event")
        // Played (whichever way today's is played): it pays once and shows what it gave.
        val coinsBefore = vm.player.value!!.coins
        rule.runOnUiThread { vm.claimIslandEvent(2) }
        settle { vm.islandEventReward != null }
        waitTag("event-reward")
        shotDialog("34c_event_reward")
        val got = vm.islandEventReward!!
        if (got.coins > 0) settle { vm.player.value!!.coins == coinsBefore + got.coins }
        rule.onNodeWithTag("event-ok").performClick()
        settle { !vm.islandEventOpen }
        // One fewer waiting; the chip goes unless a later one is already out (after 09:00 it can be).
        settle { vm.eventsWaiting == waitingBefore - 1 }
        if (vm.eventsWaiting == 0) assertTrue(rule.onAllNodesWithTag("island-event-chip").fetchSemanticsNodes().isEmpty())
    }

    /** Waits for [done], letting the main looper run between checks (database work resumes there). */
    private fun settle(done: () -> Boolean) {
        repeat(200) {
            if (done()) return
            rule.waitForIdle()
            Thread.sleep(50)
        }
        org.junit.Assert.assertTrue("condition not met", done())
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
        waitText("50/50") // HP in the HUD (the icon stands for "HP") // a fresh island, not one left over from another test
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
        waitTag("me-list")
        shot("9_settings")
        openSettings("DATA")
        waitText("清除所有資料")
        shot("9_settings_data")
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

/** First launch: the permission setup comes before the island, once. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class OnboardingFlowTest : FlowTestBase("", onboarded = false) {

    @Test
    fun firstLaunchTellsTheStoryThenAsksForPermissionsThenTheTour() {
        // A new island opens with the story (skippable) ...
        waitTag("story")
        shot("0a_story")
        rule.onNodeWithTag("story-skip").performClick()

        // ... then the three permissions ...
        waitTag("onboarding")
        waitTag("perm-notify")
        waitTag("perm-usage")
        waitTag("perm-blocker")
        waitText("已開啟 ")
        shot("0_onboarding")

        // Usage access says what it reads, and waits for a yes, before the system screen.
        // (Robolectric allows the app-op by default, so take it away for this step.)
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val ops = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.AppOpsManager::class.java))
        fun usageAccess(mode: Int) =
            ops.setMode(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), ctx.packageName, mode)
        fun resume() = rule.activityRule.scenario.run {
            moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
            moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        }
        usageAccess(android.app.AppOpsManager.MODE_IGNORED)
        resume()
        waitTag("perm-usage-action")
        rule.onNodeWithTag("perm-usage-action").performScrollTo().performClick()
        waitTag("usage-disclosure")
        waitText("不會上傳")
        rule.onNodeWithTag("usage-disclosure-decline").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("usage-disclosure").fetchSemanticsNodes().isEmpty() }
        usageAccess(android.app.AppOpsManager.MODE_ALLOWED)
        resume()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("perm-usage-action").fetchSemanticsNodes().isEmpty() }

        // Step 3 asks only for the overlay (usage access was step 2), explained before its screen.
        rule.onNodeWithTag("perm-blocker-action").performScrollTo().performClick()
        waitTag("overlay-disclosure")
        waitText("不會讀取、記錄或上傳")
        org.junit.Assert.assertTrue(rule.onAllNodesWithTag("usage-disclosure").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithTag("overlay-disclosure-decline").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("overlay-disclosure").fetchSemanticsNodes().isEmpty() }

        // The last question: crash reports. Nothing is sent before the player agrees.
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("ui", Context.MODE_PRIVATE)
        org.junit.Assert.assertFalse(com.islandsurvival.app.platform.UiPrefs(ApplicationProvider.getApplicationContext()).crashUpload)
        rule.onNodeWithTag("onboarding-done").performClick()
        waitTag("crash-consent")
        shotDialog("0b_crash_consent")
        rule.onNodeWithTag("crash-consent-agree").performClick()
        waitTag("island-map")
        org.junit.Assert.assertTrue(prefs.getBoolean("onboarded", false))
        org.junit.Assert.assertTrue(prefs.getBoolean("crash_upload", false))

        // ... then the tour (0.81.5): 露米 tells it in four chapters, each done hands-on and
        // closed with a gift.
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        fun settle(done: () -> Boolean) {
            repeat(200) {
                if (done()) return
                rule.waitForIdle()
                Thread.sleep(50)
            }
            org.junit.Assert.assertTrue("condition not met", done())
        }
        fun chapterDone(n: Int, gift: String) {
            waitTag("tutorial-chapter")
            waitText("第 $n 章完成！")
            waitText(gift)
        }
        waitTag("tutorial")
        waitText("我是露米")
        waitText("第 1 章・島醒了")
        shot("0b_tutorial")
        rule.onNodeWithTag("tutorial-next").performClick()
        // Chapter 1. Buy: the arrow leads one tap at a time — 商店, the palm, 購買.
        waitTag("coach")
        waitText("點下面的「商店」")
        rule.onNodeWithTag("coach-skip").assertExists()
        shot("0b_tutorial_coach_shop")
        // Everything outside the hole is swallowed: the build button does nothing now.
        rule.onNodeWithTag("btn-build").performClick()
        rule.waitForIdle()
        org.junit.Assert.assertFalse(vm.buildMode)
        rule.onNodeWithTag("tab-shop").performClick()
        waitText("點「椰子樹」")
        shot("0b_tutorial_coach_palm")
        rule.onNodeWithTag("card-PALM").performClick()
        waitTag("building-detail")
        waitTag("coach-sheet-hint")
        rule.onNodeWithTag("buy-building").performSemanticsAction(SemanticsActions.OnClick)
        // Plant it: 島嶼, 建造, the palm from the bag, then the free tile the arrow points at.
        waitText("回到「島嶼」")
        rule.onNodeWithTag("tab-island").performClick()
        waitText("點「建造」")
        shot("0b_tutorial_place")
        rule.onNodeWithTag("btn-build").performClick()
        waitText("選背包裡的椰子樹")
        rule.onNodeWithTag("palette-PALM").performClick()
        waitText("點這塊空地")
        shot("0b_tutorial_coach_tile")
        // A tap in the middle of the hole lands on that tile of the map.
        val hole = CoachMarks.bounds.getValue("tile")
        val map = rule.onNodeWithTag("island-map").fetchSemanticsNode().boundsInRoot
        rule.onNodeWithTag("island-map").performTouchInput { click(hole.center - map.topLeft) }
        // The practice focus says plainly it doesn't wait, and settles at once with real rewards.
        waitText("練習一次專注")
        waitText("點「專注」")
        rule.onNodeWithTag("btn-focus").performClick()
        waitTag("tutorial-practice-note")
        waitText("不會真的要你等 5 分鐘")
        shot("0b_tutorial_practice")
        val xpBefore = vm.player.value?.xp ?: 0
        rule.onNodeWithTag("tutorial-practice").performClick()
        waitText("專注完成")
        waitTag("btn-back-island")
        org.junit.Assert.assertTrue((vm.player.value?.xp ?: 0) > xpBefore)
        rule.onNodeWithTag("btn-back-island").performClick()
        waitText("土地有養分了")
        val coins1 = vm.player.value!!.coins
        rule.onNodeWithTag("tutorial-next").performClick()
        // The end of chapter 1: its gift, paid once.
        chapterDone(1, "露米送你：金幣 ×80")
        settle { vm.player.value!!.coins == coins1 + 80 }
        shotDialog("0b_tutorial_chapter")
        rule.onNodeWithTag("tutorial-chapter-next").performClick()

        // Chapter 2. The wheel opens from the card and is spun for real.
        waitText("第 2 章・每天的小驚喜")
        waitText("每日幸運轉盤")
        shot("0b_tutorial_wheel_card")
        rule.onNodeWithTag("tutorial-go").performClick()
        waitTag("daily-wheel")
        rule.onNodeWithTag("wheel-spin").performClick()
        settle { vm.wheel?.prize != null }
        rule.mainClock.advanceTimeBy(5_000)
        settle { vm.wheel?.landed == true }
        rule.onNodeWithTag("wheel-ok").performClick()
        // The quests page, said on that page.
        waitText("每天的任務")
        org.junit.Assert.assertEquals(Tab.TODAY, vm.tab)
        rule.onNodeWithTag("tutorial-next").performClick()
        // Today's event: the arrow points at its chip; played (whichever way), the step is done.
        waitText("點「今日事件」")
        shot("0b_tutorial_coach_event")
        rule.onNodeWithTag("island-event-chip").performClick()
        waitTag("island-event")
        rule.runOnUiThread { vm.claimIslandEvent(2) }
        waitTag("event-reward")
        rule.onNodeWithTag("event-ok").performClick()
        chapterDone(2, "露米送你：鑽石 ×3")
        rule.onNodeWithTag("tutorial-chapter-next").performClick()

        // Chapter 3 (1.0.0: fishing's chapter is gone). Friends: the arrow points at 朋友.
        waitText("第 3 章・朋友")
        waitText("點左邊的「朋友」")
        shot("0b_tutorial_coach_friends")
        rule.onNodeWithTag("home-friends").performClick()
        // On the friends page, then the last word back on the island.
        waitText("和朋友一起玩")
        org.junit.Assert.assertEquals(Tab.SETTINGS, vm.tab)
        rule.onNodeWithTag("tutorial-next").performClick()
        waitText("接下來交給你了")
        rule.onNodeWithTag("tutorial-next").performClick()
        chapterDone(3, "露米送你：鑽石 ×5、開拓旗 ×1")
        rule.onNodeWithTag("tutorial-chapter-next").performClick()
        rule.waitUntil(5_000) { prefs.getBoolean("tutorial_done", false) }
        org.junit.Assert.assertTrue(vm.tutorialPracticeUsed)
        waitTag("island-map")

        // Replayed (from 我的 or 露米): the gifts were received already, and say so.
        rule.runOnUiThread { vm.startTutorial(force = true) }
        waitText("我是露米")
        rule.onNodeWithTag("tutorial-next").performClick()
        rule.runOnUiThread { repeat(4) { vm.nextTutorialStep() } }
        chapterDone(1, "這一章的禮物之前已經領過了")
        rule.onNodeWithTag("tutorial-chapter-next").performClick()
        waitText("每日幸運轉盤")
        // Spun today: the card says so and offers 下一步.
        waitTag("tutorial-blocked")
        waitText("今天的轉盤已經轉過了")
        rule.onNodeWithTag("tutorial-skip").performClick()
        rule.waitUntil(5_000) { vm.tutorialStep == null }
    }

    @Test
    fun theOpeningStoryEndsByNamingTheIsland() {
        waitTag("story")
        // Tap through the pages (a tap first finishes the typing, the next turns the page).
        repeat(16) {
            if (rule.onAllNodesWithTag("story-name").fetchSemanticsNodes().isNotEmpty()) return@repeat
            rule.onNodeWithTag("story").performClick()
            rule.mainClock.advanceTimeBy(200)
        }
        waitTag("story-name")
        shot("0c_story_name")
        rule.onNodeWithTag("story-name").performTextReplacement("測試島")
        rule.onNodeWithTag("story-name-done").performClick()
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("ui", Context.MODE_PRIVATE)
        rule.waitUntil(5_000) { prefs.getString("island_name", "") == "測試島" }
        // The permissions come after the story, then the tour.
        waitTag("onboarding")
        rule.onNodeWithTag("onboarding-done").performClick()
        rule.onNodeWithTag("crash-consent-decline").performClick()
        waitTag("tutorial")
        org.junit.Assert.assertFalse(prefs.getBoolean("crash_upload", true))
        waitText("測試島")
    }
}

/** Nobody signed in: the app opens on the sign-in page; 先不登入 goes on to the story. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class LoginFlowTest : FlowTestBase("login_", onboarded = false, skipLogin = false) {

    @Test
    fun signInPageComesFirstAndCanBeSkipped() {
        if (!com.islandsurvival.app.platform.CloudConfig.configured) return // a build without a Supabase project has no sign-in page
        waitTag("login")
        waitText("先不登入，直接玩")
        if (com.islandsurvival.app.platform.CloudConfig.googleReady) waitTag("login-google")
        shot("0_login")
        // Google only: an optional invite code for a new account, and no username form.
        if (com.islandsurvival.app.platform.CloudConfig.googleReady) waitTag("login-invite")
        assertTrue(rule.onAllNodesWithText("註冊並登入").fetchSemanticsNodes().isEmpty())
        if (com.islandsurvival.app.platform.CloudConfig.googleReady) {
            // No Google Play services here (as on Huawei phones): the one Google button opens
            // Supabase's Google page in the browser with a PKCE challenge; the verifier waits here.
            val app = ApplicationProvider.getApplicationContext<android.app.Application>()
            assertTrue(rule.onAllNodesWithText("用瀏覽器登入", substring = true).fetchSemanticsNodes().isEmpty())
            // 0.85.6: signing in means agreeing to the terms and the privacy policy; both open the new pages.
            waitTag("legal-consent")
            waitText("登入即表示你已閱讀並同意")
            rule.onNodeWithTag("legal-terms").performScrollTo().performClick()
            assertEquals("https://luarvex.com/products/islandsurvival/terms/", org.robolectric.Shadows.shadowOf(app).nextStartedActivity.data.toString())
            rule.onNodeWithTag("legal-privacy").performScrollTo().performClick()
            assertEquals("https://luarvex.com/products/islandsurvival/privacy/", org.robolectric.Shadows.shadowOf(app).nextStartedActivity.data.toString())
            rule.onNodeWithTag("login-invite").performTextInput("FRIEND1")
            rule.onNodeWithTag("login-google").performScrollTo().performClick()
            val opened = org.robolectric.Shadows.shadowOf(app).nextStartedActivity
            assertTrue(opened.action == android.content.Intent.ACTION_VIEW)
            val url = opened.data.toString()
            assertTrue(url, url.startsWith(com.islandsurvival.app.platform.CloudConfig.url.trimEnd('/') + "/auth/v1/authorize?provider=google"))
            assertTrue(url, "code_challenge_method=s256" in url && "redirect_to=islandsurvival%3A%2F%2Fauth-callback" in url)
            val store = com.islandsurvival.app.platform.CloudStore(app)
            assertTrue(store.pendingVerifier != null && store.pendingInvite == "FRIEND1")
            // Coming back cancelled says so (and stays on the sign-in page).
            val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
            rule.runOnUiThread { vm.finishBrowserSignIn("islandsurvival://auth-callback#error=access_denied&error_description=cancelled") }
            waitText("已取消登入")
            waitTag("login")
        }
        rule.onNodeWithTag("login-skip").performScrollTo().performClick()
        waitTag("story")
        // Remembered: the next start goes straight to the island, not the sign-in page again.
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(com.islandsurvival.app.platform.CloudStore(ctx).playsOffline)
    }
}

/**
 * 登出 clears this phone and shows the sign-in page (先不登入 then starts a new island);
 * 改用訪客模式 keeps playing the same island here without an account, still the account's.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SignOutFlowTest : FlowTestBase("signout_") {

    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val store get() = com.islandsurvival.app.platform.CloudStore(app)
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]

    /** Signed in as A on its own island "A的島". */
    private fun signedInAsA() {
        waitTag("island-map")
        com.islandsurvival.app.platform.UiPrefs(app).islandName = "A的島"
        store.refreshToken = "r"
        store.userId = "A"
        store.islandOwner = "A"
    }

    /**
     * Notes the island as already in the cloud (nothing to upload, so no server is needed) and
     * runs [action] right away, both on the main thread, so the game can't change the island in
     * between (it would then try to upload, and this test has no server).
     */
    private fun cloudHasItThen(action: () -> Unit) {
        // Let the start-up work (the day's events, hunger, the wheel) finish writing first: the
        // island has to stay the same between noting it as uploaded and signing out.
        val autosave = app.getSharedPreferences("autosave", Context.MODE_PRIVATE)
        var last: String? = null
        for (i in 0 until 20) {
            rule.waitForIdle()
            kotlinx.coroutines.runBlocking { com.islandsurvival.app.platform.AutoSave(app).saveLocal() }
            val fp = autosave.getString("local_fp", null)
            if (fp != null && fp == last) break
            last = fp
            Thread.sleep(300)
        }
        uploadedThen(action)
    }

    @org.junit.After
    fun realUploadsAgain() {
        com.islandsurvival.app.platform.AutoSave.resultForTest = null
    }

    private fun uploadedThen(action: () -> Unit) = rule.runOnUiThread {
        // The cloud has it, whatever the game writes in the background meanwhile.
        com.islandsurvival.app.platform.AutoSave.resultForTest = com.islandsurvival.app.platform.UploadResult.UNCHANGED
        kotlinx.coroutines.runBlocking { com.islandsurvival.app.platform.AutoSave(app).saveLocal() }
        val autosave = app.getSharedPreferences("autosave", Context.MODE_PRIVATE)
        autosave.edit().putString("uploaded_fp", autosave.getString("local_fp", null)).commit()
        action()
    }

    /**
     * Waits (real time, letting the app's background work run) until [done]: signing out goes
     * through the database and the save on other threads, which a tight wait loop can starve.
     */
    private fun awaitState(timeoutMs: Long = 30_000, done: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!done()) {
            check(System.currentTimeMillis() < end) { "Timed out (message: ${vm.message})" }
            Thread.sleep(100)
            rule.waitForIdle()
        }
    }

    @Test
    fun signingOutClearsThePhoneAndShowsTheSignInPage() {
        if (!com.islandsurvival.app.platform.CloudConfig.configured) return // no Supabase project: no accounts
        signedInAsA()
        cloudHasItThen { vm.signOut() }
        awaitState { !store.signedIn }
        waitTag("login", timeoutMs = 30_000)
        waitText("先不登入，直接玩")
        assertFalse(store.signedIn)
        // A's island left this phone: what's here now is a new island, nobody's.
        assertEquals("", com.islandsurvival.app.platform.UiPrefs(app).islandName)
        assertEquals(null, store.islandOwner)

        // 先不登入: the new island opens with the story.
        rule.onNodeWithTag("login-skip").performScrollTo().performClick()
        waitTag("story")
    }

    @Test
    fun guestModeKeepsTheIslandButNotTheAccount() {
        if (!com.islandsurvival.app.platform.CloudConfig.configured) return
        signedInAsA()
        cloudHasItThen { vm.switchToGuest() }
        awaitState { store.playsOffline }
        assertFalse(store.signedIn)
        rule.waitForIdle()
        // Still on the same island, no sign-in page, and it is still A's (B can't take it).
        assertTrue(rule.onAllNodesWithTag("login").fetchSemanticsNodes().isEmpty())
        waitTag("island-map")
        assertTrue(store.playsOffline)
        assertEquals("A的島", com.islandsurvival.app.platform.UiPrefs(app).islandName)
        assertEquals("A", store.islandOwner)
    }
}

/** Tablet in landscape: navigation rail on the side, content kept to a readable width. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
class TabletScreensTest : FlowTestBase("tablet_") {

    @Test
    fun tabsRenderOnATablet() {
        waitTag("island-map")
        waitText("50/50") // HP in the HUD (the icon stands for "HP")
        shot("1_island")
        tab("today")
        waitText("今日目標")
        shot("5_today")
        tab("focus")
        waitTag("btn-start")
        shot("2_focus")
        tab("bag")
        rule.waitForIdle()
        shot("7_bag")
        tab("shop")
        waitTag("shop-grid")
        shot("8_shop")
        tab("settings")
        waitTag("me-list")
        shot("9_settings")
        // Tabs live in the rail on a tablet; the bottom bar is gone.
        rule.onNodeWithTag("tab-bar").assertExists()
        assertTrue(rule.onNodeWithTag("tab-bar").fetchSemanticsNode().boundsInRoot.height > rule.onRoot().fetchSemanticsNode().boundsInRoot.height / 2)
    }
}

/** Tablet held upright. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w800dp-h1280dp-port-xhdpi")
class TabletPortraitScreensTest : FlowTestBase("tabletp_") {

    @Test
    fun tabsRenderOnAnUprightTablet() {
        waitTag("island-map")
        waitText("50/50") // HP in the HUD (the icon stands for "HP")
        shot("1_island")
        tab("today")
        waitText("今日目標")
        shot("5_today")
        tab("shop")
        waitTag("shop-grid")
        shot("8_shop")
    }
}

/** Friends: the page asks to sign in first; a visit shows the friend's island and, when invited, your bag. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FriendsFlowTest : FlowTestBase("") {

    @Test
    fun friendsPageAndAVisit() {
        waitTag("island-map")
        tab("settings")
        openSettings("FRIENDS")
        waitText("去登入")
        shot("9h_settings_friends")

        val vm = rule.activity.let { androidx.lifecycle.ViewModelProvider(it)[GameViewModel::class.java] }
        val tiles = (0..8).flatMap { x -> (0..8).map { y -> com.islandsurvival.app.domain.WorldTile(x, y, com.islandsurvival.app.domain.Terrain.GRASS, owned = true, damaged = false) } }
        val buildings = listOf(
            com.islandsurvival.app.domain.PlacedBuilding(1, com.islandsurvival.app.domain.BuildingType.HUT, 4, 4),
            com.islandsurvival.app.domain.PlacedBuilding(2, com.islandsurvival.app.domain.BuildingType.PALM, 2, 3),
            com.islandsurvival.app.domain.PlacedBuilding(3, com.islandsurvival.app.domain.BuildingType.BENCH, 6, 5),
            com.islandsurvival.app.domain.PlacedBuilding(4, com.islandsurvival.app.domain.BuildingType.FERRIS_WHEEL, 5, 1),
            com.islandsurvival.app.domain.PlacedBuilding(5, com.islandsurvival.app.domain.BuildingType.GIANT_DUCK, 2, 6),
        )
        val friend = com.islandsurvival.app.domain.Friend("b", "bob", "鮑伯", "鮑伯島", 37, "accepted", false, true, false, null)
        rule.runOnUiThread {
            vm.openVisitForTest(friend, com.islandsurvival.app.domain.VisitedIsland("鮑伯", "鮑伯島", 37, tiles, buildings, canBuild = true))
        }
        waitTag("visit-map")
        waitText("「鮑伯島」")
        waitTag("visit-home") // friends only look: no building tools, and no note about it
        rule.onAllNodesWithText("最近備份的島", substring = true).assertCountEquals(0)
        shot("16_visit")
        rule.onNodeWithText("回到我的島").performClick()
        waitTag("island-map")

        // 友誼等級 (0.80.10): each friend shows the level, the bar, today's points and a waiting gift.
        rule.runOnUiThread {
            vm.bondsForTest(
                listOf(
                    com.islandsurvival.app.domain.Bond("b", points = 75, today = 12, claimed = setOf(2)),
                    com.islandsurvival.app.domain.Bond("c", points = 25, today = 0, claimed = setOf(2)),
                    com.islandsurvival.app.domain.Bond("d", points = 5, today = 0, claimed = emptySet()),
                ),
                listOf(
                    friend,
                    com.islandsurvival.app.domain.Friend("c", "carol", "卡蘿", null, 12, "accepted", false, true, false, null),
                    com.islandsurvival.app.domain.Friend("d", "dave", "大衛", null, 3, "accepted", false, true, false, null),
                ),
            )
            vm.openFriends()
        }
        waitTag("friend-list")
        waitTag("bond-bob")
        waitText("友誼 Lv3・熟面孔")
        waitText("再 45 點升級")
        assertTrue(rule.onAllNodesWithText("還能再拿", substring = true).fetchSemanticsNodes().isEmpty())
        waitText("領 Lv3 友誼禮")
        // 0.85.14: each friend's row says what that friendship gives, and which one is in use.
        waitText("友誼加成：來自和 鮑伯 的友誼（Lv3）")
        rule.onNodeWithTag("bond-buff-bob").assertExists()
        waitText("友誼加成生效中：專注金幣 +5%（你們倆都有）")
        rule.onNodeWithTag("bond-buff-carol").assertTextEquals("友誼加成：專注金幣 +3%（目前用的是和 鮑伯 的）")
        rule.onNodeWithTag("bond-buff-dave").assertTextEquals("友誼到 Lv2，你們倆都會有加成：專注金幣 +3%")
        rule.onNodeWithTag("bond-buff-carol").performScrollTo()
        shot("16a_friend_bond_others")
        shot("16a_friend_bond")
        rule.onNodeWithTag("bond-info-open").performClick()
        waitTag("bond-info")
        waitText("同一天都專注 25 分鐘以上")
        waitText("Lv10 一生摯友")
        shotDialog("16a_friend_bond_info")
        rule.onNodeWithTag("bond-info-close").performClick()
        tab("island")
        waitTag("island-map")

        // The gift page: free gifts (one a day) and paid ones (any number) for a friend.
        rule.runOnUiThread { vm.openGiftForTest(friend) }
        waitTag("gift")
        waitText("送禮給 鮑伯")
        waitTag("gift-free-left")
        rule.onNodeWithTag("gift-kind-pack").performClick()
        waitText("從背包隨機抽 5 樣道具")
        rule.onNodeWithTag("gift-kind-coins").performClick()
        shot("16b_gift")
        rule.onNodeWithTag("gift-list").performScrollToNode(hasTestTag("gift-buy-membership"))
        rule.onNodeWithTag("gift-buy-membership").performClick()
        waitTag("checkout")
        waitText("送給 鮑伯：島主月卡")
        rule.runOnUiThread { vm.back() }
        waitTag("gift")
        // 1.0.0: top-ups for a friend, at the shop's price; a price lowered in Play Console shows
        // the list price struck through.
        rule.runOnUiThread { vm.setPlayPricesForTest(mapOf("diamonds_330_off75" to 99)) }
        rule.onNodeWithTag("gift-list").performScrollToNode(hasTestTag("gift-buy-pack-diamonds_330"))
        rule.onNode(androidx.compose.ui.test.hasAnyAncestor(hasTestTag("gift-buy-pack-diamonds_330")) and hasText("NT$99"), useUnmergedTree = true).assertExists()
        rule.onNode(androidx.compose.ui.test.hasAnyAncestor(hasTestTag("gift-buy-pack-diamonds_330")) and hasText("NT$150"), useUnmergedTree = true).assertExists()
        shot("16b_gift_topups")
        rule.onNodeWithTag("gift-buy-pack-diamonds_330").performClick()
        waitTag("checkout")
        waitText("送給 鮑伯：鑽石 ×330")
        rule.onNodeWithTag("confirm-purchase").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("checkout-success")
        waitText("已送給 鮑伯：鑽石 ×330")
        rule.onNodeWithTag("checkout-done").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("gift")
        rule.runOnUiThread { vm.back() }
        waitTag("island-map")

        // Right after signing up: the page asking for a 玩家 ID, which can be put off.
        rule.runOnUiThread { vm.askPlayerIdForTest() }
        waitTag("player-id-setup")
        rule.onNodeWithTag("player-id-setup-field").performTextReplacement("Bob..x")
        rule.onNodeWithTag("player-id-setup-ok").assertIsNotEnabled()
        rule.onNodeWithTag("player-id-setup-field").performTextReplacement("bob_island")
        waitText("就用 @bob_island")
        shot("16c_player_id")
        rule.onNodeWithTag("player-id-setup-later").performClick()
        waitTag("island-map")

        // A new announcement pops up once; after 確認 it waits in 設定 → 信箱.
        rule.runOnUiThread {
            vm.announcementsForTest(listOf(com.islandsurvival.app.domain.Announcement(
                9, "島上的新消息",
                "這週末雙倍金幣！\n\n・專注得到的金幣翻倍\n・0.60.7 已經上架，建議更新",
                "2026-11-06T08:00:00+00:00",
            )))
        }
        waitTag("announcement-popup")
        // Plain text, shown as written (no Markdown since 0.85.12): the line breaks stay.
        waitText("這週末雙倍金幣！")
        waitText("・專注得到的金幣翻倍")
        shot("16d_announcement")
        rule.onNodeWithTag("announcement-ok").performClick()
        rule.waitUntil(5_000) { vm.popupAnnouncement == null }
        rule.runOnUiThread {
            vm.announcementsForTest(listOf(com.islandsurvival.app.domain.Announcement(9, "島上的新消息", "這週末雙倍金幣！", "2026-11-06T08:00:00+00:00")))
        }
        rule.waitForIdle()
        assertTrue(vm.popupAnnouncement == null) // confirmed: not again
        rule.runOnUiThread { vm.note(com.islandsurvival.app.domain.InboxKind.GIFT, "收到 鮑伯 的禮物", "金幣 ×100") }
        tab("settings")
        settingsBack()
        openSettings("INBOX")
        waitTag("inbox")
        waitText("島上的新消息")
        waitText("收到 鮑伯 的禮物")
        shot("16e_inbox")
        rule.onNodeWithTag("inbox-read-all").performClick()
        rule.waitUntil(5_000) { com.islandsurvival.app.domain.Inbox.unread(vm.inbox) == 0 }

        // The leaderboard: the top owners and your own place pinned below.
        rule.runOnUiThread {
            vm.openLeaderboardForTest(
                listOf(
                    com.islandsurvival.app.domain.LeaderRow(1, "鮑伯", "bob", "鮑伯島", 99, 99_999, false),
                    com.islandsurvival.app.domain.LeaderRow(2, "小卡", null, "卡島", 59, 5_000, false),
                    com.islandsurvival.app.domain.LeaderRow(3, "阿海", "ahai", null, 41, 3_200, false),
                    com.islandsurvival.app.domain.LeaderRow(522, "我", "me_1", "無名島", 3, 100, true),
                ),
            )
        }
        waitTag("leaderboard")
        waitTag("leader-row-1")
        waitText("Lv 99")
        rule.onNodeWithTag("leader-me").assertExists()
        shot("16f_leaderboard")
        // Tapping another owner offers 檢舉 (needs a reason) and 封鎖; your own row doesn't.
        rule.onNodeWithTag("leader-row-1").performClick()
        waitTag("player-actions")
        rule.onNodeWithTag("player-report").assertIsNotEnabled()
        rule.onNodeWithTag("report-reason-island").performClick()
        rule.onNodeWithTag("player-report").assertIsEnabled()
        rule.onNodeWithTag("player-block").assertExists()
        shot("16f2_report")
        rule.onNodeWithText("取消").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("player-actions").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithTag("leader-row-me").performClick()
        rule.onNodeWithTag("player-actions").assertDoesNotExist()
        // Blocked owners drop off the board.
        rule.runOnUiThread { vm.setBlockedForTest(listOf(com.islandsurvival.app.domain.BlockedPlayer("bob", "鮑伯"))) }
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("leader-row-1").fetchSemanticsNodes().isEmpty() }
        waitTag("leader-row-2")
        rule.runOnUiThread { vm.setBlockedForTest(emptyList()) }
        // 本月成長 (0.84.0): only those who grew are listed; your own +0 stays out of the ranking.
        rule.runOnUiThread {
            vm.openLeaderboardForTest(
                listOf(
                    com.islandsurvival.app.domain.LeaderRow(1, "鮑伯", "bob", "鮑伯島", 99, 99_999, false, prosperity = 6_000, monthGain = 850),
                    com.islandsurvival.app.domain.LeaderRow(2, "我", "me_1", "無名島", 3, 100, true, prosperity = 120, monthGain = 0),
                ),
                by = com.islandsurvival.app.domain.LeaderBy.MONTH,
            )
        }
        waitTag("leader-month-none")
        waitText("+850")
        rule.onAllNodesWithTag("leader-row-me").assertCountEquals(0)
        shot("16f3_leaderboard_month")
        // Only your own +0: an empty board, said plainly.
        rule.runOnUiThread {
            vm.openLeaderboardForTest(
                listOf(com.islandsurvival.app.domain.LeaderRow(1, "我", "me_1", "無名島", 3, 100, true, prosperity = 120, monthGain = 0)),
                by = com.islandsurvival.app.domain.LeaderBy.MONTH,
            )
        }
        waitText("這個月還沒有人成長")
        rule.runOnUiThread { vm.back() }
        waitTag("settings-list")

        // A friend's focus record.
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.now()
        val records = (0 until 30).filter { it % 3 != 1 }.map { d ->
            com.islandsurvival.app.domain.SessionRecord(today.minusDays(d.toLong()).atTime(10, 0).atZone(zone).toInstant().toEpochMilli(), 20 + (d * 7) % 50, true)
        }
        rule.runOnUiThread { vm.openFriendFocusForTest(friend, com.islandsurvival.app.domain.FocusShareRules.build(records, today, zone, 60)) }
        waitTag("friend-focus")
        waitText("鮑伯 的專注紀錄")
        waitTag("friend-focus-totals")
        shot("16g_friend_focus")
        rule.runOnUiThread { vm.back() }
        waitTag("settings-list")

        // The island owner's look: 設定 → 我的島.
        settingsBack()
        openSettings("ISLAND")
        waitTag("avatar-card")
        rule.onNodeWithTag("avatar-hair-STRAW_HAT").performScrollTo().performClick()
        rule.onNodeWithTag("avatar-extra-GLASSES").performScrollTo().performClick()
        rule.waitUntil(5_000) { vm.avatar.hair == com.islandsurvival.app.domain.HairStyle.STRAW_HAT && vm.avatar.extra == com.islandsurvival.app.domain.FaceExtra.GLASSES }
        rule.onNodeWithTag("avatar-preview").performScrollTo()
        shot("16h_avatar")
    }
}

/** 8-bit sounds: every button pips (dialogs too), plain text doesn't; the music has its own switch. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SoundFlowTest : FlowTestBase("sound_") {

    @Test
    fun buttonsPipAndTheMusicCanBeTurnedOff() {
        waitTag("island-map")
        val heard = java.util.Collections.synchronizedList(mutableListOf<com.islandsurvival.app.platform.Sfx>())
        com.islandsurvival.app.platform.Sounds.heard = { heard += it }
        try {
            fun taps() = heard.count { it == com.islandsurvival.app.platform.Sfx.TAP }
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1)) // well after any earlier test's taps
            tab("shop")
            waitTag("shop-grid")
            rule.waitForIdle()
            assertEquals(1, taps()) // the tab button
            // Plain text is not a button: no pip.
            rule.onNodeWithText("共", substring = true).performTouchInput { click() }
            rule.waitForIdle()
            assertEquals(1, taps())
            // A dialog is a window of its own: its buttons pip too. (Taps a moment apart, as by hand:
            // two pips within 150 ms count once.)
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
            rule.onNodeWithTag("open-gift-code").performClick()
            waitTag("gift-code")
            rule.waitForIdle()
            assertEquals(2, taps())
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
            rule.onNodeWithText("取消").performClick()
            rule.waitUntil(5_000) { rule.onAllNodesWithTag("gift-code").fetchSemanticsNodes().isEmpty() }
            assertEquals(3, taps())
        } finally {
            com.islandsurvival.app.platform.Sounds.heard = null
        }
        // 外觀與音效: background music and sound effects are separate switches.
        tab("settings")
        openSettings("APPEARANCE")
        waitTag("music-toggle")
        rule.onNodeWithTag("music-toggle").performClick()
        rule.waitForIdle()
        assertFalse(com.islandsurvival.app.platform.UiPrefs(ApplicationProvider.getApplicationContext()).music)
        assertTrue(com.islandsurvival.app.platform.UiPrefs(ApplicationProvider.getApplicationContext()).sound)
        settingsBack()
    }
}

/** 度假模式: from 我的, the whole app becomes the vacation page until it is ended. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class VacationFlowTest : FlowTestBase("vacation_") {

    @Test
    fun vacationLocksTheAppUntilItEnds() {
        waitTag("island-map")
        tab("settings")
        rule.onNodeWithTag("me-list").performScrollToNode(hasTestTag("open-vacation"))
        rule.onNodeWithTag("open-vacation").performClick()
        waitTag("vacation-ask")
        rule.onNodeWithTag("vacation-start").performClick()
        waitTag("vacation")
        // Nothing else: no tabs, no island, no focus.
        assertTrue(rule.onAllNodesWithTag("tab-island").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithTag("island-map").fetchSemanticsNodes().isEmpty())
        val dao = com.islandsurvival.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        assertTrue(com.islandsurvival.app.domain.VacationRules.on(kotlinx.coroutines.runBlocking { dao.player()!!.restUntilMs }))
        shot("19_vacation")
        rule.onNodeWithTag("vacation-end").performClick()
        waitTag("island-map")
        org.junit.Assert.assertFalse(com.islandsurvival.app.domain.VacationRules.on(kotlinx.coroutines.runBlocking { dao.player()!!.restUntilMs }))
    }
}

/** 0.80.11: players who updated with sleep mode on are asked once for 「鬧鐘與提醒」 (Android 15+). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SleepAlarmFlowTest : FlowTestBase("sleepalarm_") {

    @Test
    fun updatedPlayersWithSleepModeAreAskedOnce() {
        waitTag("island-map")
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        // The guard is set up and sleep mode is on, as before the update; no exact alarms yet.
        org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.AppOpsManager::class.java))
            .setMode(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), ctx.packageName, android.app.AppOpsManager.MODE_ALLOWED)
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(false)
        com.islandsurvival.app.platform.SleepStore(ctx).enabled = true
        try {
            rule.runOnUiThread { vm.onResume() }
            waitTag("sleep-alarm-ask")
            waitText("讓睡眠模式白天不打擾你")
            shotDialog("20_sleep_alarm_ask")
            rule.onNodeWithTag("sleep-alarm-later").performClick()
            rule.waitUntil(5_000) { rule.onAllNodesWithTag("sleep-alarm-ask").fetchSemanticsNodes().isEmpty() }
            // Asked once: coming back to the app doesn't ask again.
            rule.runOnUiThread { vm.onResume() }
            rule.waitForIdle()
            rule.onAllNodesWithTag("sleep-alarm-ask").assertCountEquals(0)
            assertTrue(com.islandsurvival.app.platform.UiPrefs(ctx).sleepAlarmAsked)
            // Turning sleep mode on asks again; 去允許 opens the system page.
            rule.runOnUiThread { vm.toggleSleep(false); vm.toggleSleep(true) }
            waitTag("sleep-alarm-ask")
            rule.onNodeWithTag("sleep-alarm-allow").performClick()
            val opened = org.robolectric.Shadows.shadowOf(rule.activity).nextStartedActivity
            assertEquals(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, opened?.action)
            // Allowed on that page: back in the app it says so, and the question is gone.
            org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
            rule.runOnUiThread { vm.onResume() }
            waitText("白天不會再顯示睡眠模式的待命通知")
            rule.onAllNodesWithTag("sleep-alarm-ask").assertCountEquals(0)
        } finally {
            com.islandsurvival.app.platform.SleepStore(ctx).enabled = false
            org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(false)
        }
    }
}

/** 信箱: messages can be deleted (and stay deleted); a scheduled announcement waits for its time. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class InboxDeleteFlowTest : FlowTestBase("inboxdel_") {

    @Test
    fun deletedMessagesStayGoneAndScheduledAnnouncementsWait() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val later = java.time.Instant.ofEpochMilli(System.currentTimeMillis() + 3L * 86_400_000L).toString()
        val news = listOf(
            com.islandsurvival.app.domain.Announcement(21, "初階島主小禮包", "禮包碼：starter", "2026-11-01T12:00:00+00:00"),
            com.islandsurvival.app.domain.Announcement(22, "排程中的公告", "還沒到時間", "2026-11-01T12:00:00+00:00", publishAt = later),
        )
        rule.runOnUiThread { vm.announcementsForTest(news) }
        // Only the one that is out pops up; the scheduled one isn't anywhere yet.
        waitTag("announcement-popup")
        waitText("初階島主小禮包")
        rule.onNodeWithTag("announcement-ok").performClick()
        rule.waitUntil(5_000) { vm.popupAnnouncement == null }
        assertTrue(vm.inbox.none { it.title == "排程中的公告" })
        rule.runOnUiThread { vm.note(com.islandsurvival.app.domain.InboxKind.GIFT, "收到 鮑伯 的禮物", "金幣 ×100") }
        tab("settings")
        openSettings("INBOX")
        waitTag("inbox")
        waitText("初階島主小禮包")
        shot("16i_inbox_delete")
        // Delete the announcement: gone, and the next sync doesn't bring it back.
        rule.onNodeWithTag("inbox-delete-ann:21").performClick()
        rule.waitUntil(5_000) { vm.inbox.none { it.id == "ann:21" } }
        rule.runOnUiThread { vm.announcementsForTest(news) }
        rule.waitForIdle()
        assertTrue(vm.inbox.none { it.id == "ann:21" })
        assertEquals(null, vm.popupAnnouncement)
        // 刪除已讀 asks first, then the read ones go and the unread gift stays.
        rule.runOnUiThread { vm.note(com.islandsurvival.app.domain.InboxKind.REMINDER, "土地貧瘠了", "HP −10") }
        rule.waitForIdle()
        rule.onNodeWithTag("inbox-read-all").performClick()
        rule.runOnUiThread { vm.note(com.islandsurvival.app.domain.InboxKind.GIFT, "還沒讀的禮物", "鑽石 ×5") }
        waitTag("inbox-delete-read")
        rule.onNodeWithTag("inbox-delete-read").performClick()
        rule.onNodeWithTag("inbox-delete-read-ok").performClick()
        rule.waitUntil(5_000) { vm.inbox.size == 1 }
        assertEquals("還沒讀的禮物", vm.inbox.single().title)
    }
}

/** 競賽版 0.80.2: the daily login wheel spins, lands on its prize, pays it, and only once a day. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class DailyWheelFlowTest : FlowTestBase("wheel_") {

    @Test
    fun theWheelSpinsOnceADayAndPays() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        // 稍後再轉 closes it without spinning; it comes back.
        rule.runOnUiThread { vm.openWheelForTest() }
        waitTag("daily-wheel")
        waitTag("wheel-face")
        shotDialog("35_wheel")
        rule.onNodeWithTag("wheel-later").performClick()
        rule.waitUntil(5_000) { vm.wheel == null }
        rule.runOnUiThread { vm.openWheelForTest() }
        waitTag("wheel-spin")
        val coins = vm.player.value!!.coins
        rule.onNodeWithTag("wheel-spin").performClick()
        // It turns for a few seconds, then shows the prize.
        settle { vm.wheel?.prize != null }
        rule.mainClock.advanceTimeBy(5_000)
        settle { vm.wheel?.landed == true }
        waitTag("wheel-prize")
        val w = vm.wheel!!
        waitText("恭喜獲得 ${w.prize!!.label(w.level)}")
        shotDialog("35b_wheel_prize")
        rule.onNodeWithTag("wheel-ok").performClick()
        rule.waitUntil(5_000) { vm.wheel == null }
        if (w.coins > 0) settle { vm.player.value!!.coins == coins + w.coins }
        // Spun today: it doesn't come back.
        rule.runOnUiThread { vm.openWheelForTest() }
        rule.waitForIdle()
        Thread.sleep(300)
        rule.waitForIdle()
        assertEquals(null, vm.wheel)
    }

    private fun settle(done: () -> Boolean) {
        repeat(200) {
            if (done()) return
            rule.waitForIdle()
            Thread.sleep(50)
        }
        org.junit.Assert.assertTrue("condition not met: wheel=${androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java].wheel}", done())
    }
}

/** 0.80.21: the Monday mine is a stopwatch run that digs a diamond every five minutes. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MineFlowTest : FlowTestBase("mine_") {

    @Test
    fun aMineRunCountsUpAndPaysDiamonds() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val diamonds = vm.player.value!!.diamonds
        // 1.0.0: the setup page first: the category (kept on the run) and the sealed apps.
        rule.runOnUiThread { vm.route = Route.MineSetup }
        waitTag("mine-setup")
        waitTag("mine-start")
        rule.onNodeWithTag("mine-pick-apps").performClick()
        waitText("選擇封印的 App")
        rule.runOnUiThread { vm.back() }
        waitTag("mine-setup")
        shot("47_mine_setup")
        rule.runOnUiThread { vm.selectFocusLabel(com.islandsurvival.app.domain.FocusLabel(com.islandsurvival.app.domain.FocusTag.entries.first())) }
        rule.runOnUiThread { vm.startMineForTest(java.time.LocalDate.of(2026, 11, 16)) }
        waitTag("mine-clock")
        kotlinx.coroutines.runBlocking {
            val tag = com.islandsurvival.app.data.GameDatabase.get(rule.activity).dao().session(vm.mineSessionId)?.tag
            assertEquals(com.islandsurvival.app.domain.MineRules.tag(com.islandsurvival.app.domain.FocusLabel(com.islandsurvival.app.domain.FocusTag.entries.first())), tag)
        }
        // 23 minutes in: 4 diamonds (how long a diamond takes isn't written anywhere); no pause,
        // and 結束挖礦 instead of 放棄.
        ShadowSystemClock.advanceBy(Duration.ofMinutes(23))
        rule.mainClock.advanceTimeBy(1_000)
        waitText("已挖到 4 顆")
        waitText("專注越久挖越多")
        assertTrue(rule.onAllNodesWithText("再專注", substring = true).fetchSemanticsNodes().none())
        assertTrue(rule.onAllNodesWithTag("btn-abandon").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithTag("btn-emergency").fetchSemanticsNodes().isEmpty())
        shot("47_mine_running")
        rule.onNodeWithTag("mine-finish").performClick()
        waitText("結束這次挖礦？")
        rule.onNodeWithTag("mine-finish-ok").performClick()
        settle { vm.active == null }
        waitText("挖到鑽石 +4")
        // The result shows diamonds where coins would be.
        waitTag("result-diamonds")
        shot("48_mine_result")
        settle { vm.player.value!!.diamonds == diamonds + 4 }
        // 0.80.22: another Monday, 暫停 ends the run and pays what was dug (12 minutes: 2). A Monday in
        // the past on purpose: ending a run marks the real today as mined, so a date that can be
        // today (it was 2026/11/23) fails the second start on that one day.
        rule.runOnUiThread { vm.dismissLevelUp() }
        rule.runOnUiThread { vm.route = Route.Tabs }
        rule.runOnUiThread { vm.startMineForTest(java.time.LocalDate.of(2026, 11, 9)) }
        waitTag("mine-clock")
        ShadowSystemClock.advanceBy(Duration.ofMinutes(12))
        rule.mainClock.advanceTimeBy(1_000)
        waitText("已挖到 2 顆")
        rule.runOnUiThread { vm.pause() }
        settle { vm.active == null }
        settle { vm.player.value!!.diamonds == diamonds + 4 + 2 }
    }

    private fun settle(done: () -> Boolean) {
        repeat(200) {
            if (done()) return
            rule.waitForIdle()
            Thread.sleep(50)
        }
        assertTrue("condition not met", done())
    }
}

/** 0.81.8: what's new among friends goes to the 信箱, with red dots on 朋友 and 信箱. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SocialNewsFlowTest : FlowTestBase("social_") {

    private fun systemBack() = rule.activity.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun friendNewsReachesTheInboxWithRedDots() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        fun friend(id: String, name: String, status: String = "accepted", incoming: Boolean = false) =
            com.islandsurvival.app.domain.Friend(id, id, name, null, 12, status, incoming, false, false, null)
        val now = System.currentTimeMillis()
        fun msg(id: Long, who: String, body: String) = com.islandsurvival.app.domain.BoardMessage(id, who, null, body, now - 60_000, mine = false)
        val old = listOf(friend("u1", "曾毅恩"), friend("u2", "林小晴"))
        waitTag("home-friends")
        assertTrue(rule.onAllNodesWithTag("home-friends-dot").fetchSemanticsNodes().isEmpty())
        // The first look: friends and messages already there aren't news; a request and a friendship gift are.
        rule.runOnUiThread {
            vm.socialNewsForTest(
                old + friend("u3", "王大海", status = "pending", incoming = true),
                listOf(msg(1, "曾毅恩", "早安")),
                listOf(com.islandsurvival.app.domain.Bond("u2", 25, 0, emptySet())),
                // 曾毅恩 asks to help build on the player's island; 林小晴 said yes to the player's ask.
                listOf(
                    com.islandsurvival.app.domain.BuildPermission("u1", mine = true, accepted = false),
                    com.islandsurvival.app.domain.BuildPermission("u2", mine = false, accepted = true),
                ),
            )
        }
        waitTag("home-friends-dot")
        waitTag("home-inbox-dot")
        rule.waitUntil(5_000) { vm.inbox.any { it.title == "王大海 想加你為朋友" } }
        assertTrue(vm.inbox.any { it.title == "和 林小晴 的友誼升到 Lv2" })
        assertTrue(vm.inbox.any { it.title == "曾毅恩 想幫你蓋建築" })
        assertTrue(vm.inbox.any { it.title == "林小晴 同意讓你幫忙蓋建築" })
        assertTrue(vm.inbox.none { it.title.contains("早安") || it.body == "早安" || it.title == "你和 曾毅恩 成為朋友了" })
        shot("49_home_dots")
        // Later: a new friend, a new board message; the same news never comes twice.
        val before = vm.inbox.size
        rule.runOnUiThread {
            vm.socialNewsForTest(
                old + friend("u3", "王大海"),
                listOf(msg(2, "林小晴", "一起專注吧！"), msg(1, "曾毅恩", "早安")),
                listOf(com.islandsurvival.app.domain.Bond("u2", 25, 0, emptySet())),
            )
        }
        rule.waitUntil(5_000) { vm.inbox.size == before + 2 }
        assertTrue(vm.inbox.any { it.title == "你和 王大海 成為朋友了" })
        assertTrue(vm.inbox.any { it.title == "林小晴 在你的留言板留言" && it.body == "一起專注吧！" })
        // 信箱 on the island page opens the inbox.
        rule.onNodeWithTag("home-inbox").performClick()
        waitText("林小晴 在你的留言板留言")
        shot("50_inbox_friends")
        // 0.82.3: 返回 from a 信箱 opened on the island goes straight back to the island.
        systemBack()
        rule.waitUntil(5_000) { vm.tab == Tab.ISLAND && vm.settingsSection == null }
        // A friends' message leads to the Friends page; 返回 goes back to the 信箱, then the island.
        rule.onNodeWithTag("home-inbox").performClick()
        val boardNote = vm.inbox.first { it.title == "林小晴 在你的留言板留言" }
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("inbox-go-${boardNote.id}"))
        rule.onNodeWithTag("inbox-go-${boardNote.id}").performClick()
        waitTag("friend-list")
        systemBack()
        rule.waitUntil(5_000) { vm.settingsSection == SettingsSection.INBOX }
        systemBack()
        rule.waitUntil(5_000) { vm.tab == Tab.ISLAND && vm.settingsSection == null }
        // The friend list shows each friend's island owner, and the ask to help build to answer.
        rule.runOnUiThread { vm.openFriends() }
        waitTag("friend-list")
        waitTag("friend-face")
        waitTag("build-ask")
        waitText("曾毅恩 想幫你蓋建築")
        shot("51_friend_build_ask")
    }
}

/** 0.81.7: focused at the same time as a friend: a card with the reward, and a line on their row. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CoFocusFlowTest : FlowTestBase("cofocus_") {

    @Test
    fun focusingTogetherPaysAndShowsOnTheFriend() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val friend = com.islandsurvival.app.domain.Friend("u1", "u1", "林小晴", "晴天島", 12, "accepted", false, false, false, null)
        val today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Taipei"))
        rule.runOnUiThread {
            vm.bestFriendsForTest(listOf(friend), emptyList())
            vm.friendAvatarsForTest(mapOf("u1" to com.islandsurvival.app.domain.Avatar.decode("LONG,H,o,R,N,BLUSH")))
        }
        val coins = vm.player.value!!.coins
        rule.runOnUiThread {
            vm.cofocusForTest(listOf(
                com.islandsurvival.app.domain.CoFocus("u1", today, 35, claimed = false),
                com.islandsurvival.app.domain.CoFocus("u1", today.minusDays(1), 20, claimed = true), // taken before
            ))
        }
        waitTag("cofocus")
        waitText("你和 林小晴 同時專注了 35 分鐘")
        waitText("友誼 +10")
        rule.waitUntil(5_000) { vm.player.value!!.coins > coins }
        shotDialog("47_cofocus")
        rule.onNodeWithTag("cofocus-ok").performClick()
        rule.waitUntil(5_000) { vm.cofocusNews.isEmpty() }
        assertTrue(rule.onAllNodesWithTag("cofocus").fetchSemanticsNodes().isEmpty())
        // The friend's row says so too.
        rule.runOnUiThread { vm.openFriends() }
        waitTag("friend-cofocus")
        waitText("今天一起專注了 35 分鐘")
        shot("48_friend_cofocus")
    }
}

/** 0.80.5: the three ways to play an island event (TAP, COLLECT shown here; PICK in the neighbour test). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class IslandEventFlowTest : FlowTestBase("event_") {

    @Test
    fun tapAndCollectEventsPlay() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        // TAP: the coconut palm bounces with each tap and the dots fill.
        rule.runOnUiThread { vm.eventPreview = com.islandsurvival.app.domain.IslandEvent.COCONUT; vm.openIslandEvent() }
        waitTag("event-tap")
        waitText("點一下就開始計時（6 秒）")
        // 0.81.2: the first tap starts a 6-second clock; 24 taps to finish.
        rule.mainClock.autoAdvance = false
        repeat(3) { rule.onNodeWithTag("event-tap").performClick() }
        repeat(30) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        rule.onNodeWithText("再 21 下！", substring = true).assertExists()
        shotDialog("39_event_tap") // (advances half a second)
        // Out of time: a few coins for the taps made, and no more tapping.
        repeat(400) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        rule.mainClock.autoAdvance = true
        waitText("時間到！點了 3 / 24 下")
        waitTag("event-reward")
        rule.onNodeWithText("獲得 金幣 ×5！").assertExists()
        rule.runOnUiThread { vm.closeIslandEvent() }
        rule.waitForIdle() // the card goes away before the next one opens
        // In time: all 24 and the full reward (the rice ball too).
        rule.runOnUiThread { vm.eventPreview = com.islandsurvival.app.domain.IslandEvent.COCONUT; vm.openIslandEvent() }
        waitTag("event-tap")
        rule.mainClock.autoAdvance = false
        repeat(24) { rule.onNodeWithTag("event-tap").performClick(); rule.mainClock.advanceTimeByFrame() }
        rule.mainClock.autoAdvance = true
        waitText("成功了！")
        rule.onNodeWithText("堆肥", substring = true).assertExists()
        rule.runOnUiThread { vm.closeIslandEvent() }
        // COLLECT: meteors pop up across the sky after 開始.
        rule.runOnUiThread { vm.eventPreview = com.islandsurvival.app.domain.IslandEvent.METEOR; vm.openIslandEvent() }
        waitTag("event-start")
        shotDialog("40_event_collect")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("event-start").performClick()
        repeat(90) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        waitText("已接住 0")
        shotDialog("40b_event_collect_running")
        rule.mainClock.autoAdvance = true
        rule.runOnUiThread { vm.closeIslandEvent() }
        // 0.81.1: HOLD (hold to charge the gauge, let go in the green), MEMORY (three pairs), SEQUENCE (lamps).
        rule.runOnUiThread { vm.eventPreview = com.islandsurvival.app.domain.IslandEvent.SKIP_STONES; vm.openIslandEvent() }
        waitTag("event-hold-gauge")
        waitText("按住")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("event-hold").performTouchInput { down(center) }
        repeat(5) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        rule.onNodeWithText("蓄力中……放開！").assertExists()
        shotDialog("44_event_hold") // (advances half a second)
        // Let go just over half a second in: short of the band (it starts above 40% of 1.5 s).
        rule.onNodeWithTag("event-hold").performTouchInput { up() }
        repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        rule.mainClock.autoAdvance = true
        waitText("太輕了……（命中 0 / 3）")
        rule.runOnUiThread { vm.closeIslandEvent() }
        rule.runOnUiThread { vm.eventPreview = com.islandsurvival.app.domain.IslandEvent.TIDE_POOL; vm.openIslandEvent() }
        waitTag("event-card-0")
        rule.onNodeWithTag("event-card-0").performClick()
        rule.onNodeWithTag("event-card-1").performClick()
        waitText("還剩 4 次")
        shotDialog("45_event_memory")
        rule.runOnUiThread { vm.closeIslandEvent() }
        rule.runOnUiThread { vm.eventPreview = com.islandsurvival.app.domain.IslandEvent.LIGHTHOUSE; vm.openIslandEvent() }
        waitTag("event-lamp-0")
        shotDialog("46_event_sequence")
        rule.runOnUiThread { vm.closeIslandEvent() }
    }
}

/** 0.80.3: the folding focus-label picker with the player's own subcategories. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FocusSubFlowTest : FlowTestBase("focussub_") {

    @Test
    fun subcategoriesFoldUnderTheirCategory() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        tab("focus")
        waitTag("btn-start")
        // Folded: only the pick shows.
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("tag-picker"))
        waitText("不分類")
        assertTrue(rule.onAllNodesWithTag("tag-STUDY").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithTag("tag-picker").performClick()
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("tag-STUDY-expand"))
        rule.onNodeWithTag("tag-STUDY-expand").performClick()
        waitTag("sub-add-STUDY")
        // Added (the dialog's text field is skipped here): it's picked and shows under 讀書.
        rule.runOnUiThread {
            vm.addFocusSub(com.islandsurvival.app.domain.FocusTag.STUDY, "數學")
            vm.addFocusSub(com.islandsurvival.app.domain.FocusTag.STUDY, "英文")
            assertFalse(vm.addFocusSub(com.islandsurvival.app.domain.FocusTag.STUDY, "英文")) // not twice
        }
        assertEquals(com.islandsurvival.app.domain.FocusLabel(com.islandsurvival.app.domain.FocusTag.STUDY, "英文"), vm.focusLabel)
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("sub-STUDY-數學"))
        waitTag("sub-STUDY-英文")
        shot("36_focus_subs")
        // Picking a subcategory folds the picker and shows it.
        rule.onNodeWithTag("sub-STUDY-數學").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("sub-STUDY-數學").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("tag-picker"))
        waitText("讀書・數學")
        // Removing the picked one falls back to the category.
        rule.runOnUiThread { vm.removeFocusSub(com.islandsurvival.app.domain.FocusTag.STUDY, "數學") }
        waitText("讀書")
        assertEquals(com.islandsurvival.app.domain.FocusLabel(com.islandsurvival.app.domain.FocusTag.STUDY), vm.focusLabel)
        assertEquals(listOf("英文"), vm.focusSubs[com.islandsurvival.app.domain.FocusTag.STUDY])
    }
}

/** 0.80.3: admins reply to feedback, take replies back, and the thank-you gift; players get replies in the 信箱. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FeedbackReplyFlowTest : FlowTestBase("fbreply_") {

    @Test
    fun adminsReplyAndPlayersGetIt() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        // The player's side: a reply and a thank-you land in the 信箱; a taken-back reply leaves it.
        val reply = com.islandsurvival.app.domain.FeedbackMessage(
            2, com.islandsurvival.app.domain.FeedbackMessageKind.REPLY, "好建議，下一版就做！", 0, 0, "2026-11-12T10:00:00+00:00", false,
            com.islandsurvival.app.domain.FeedbackKind.IDEA, "可以新增專注時的類別自訂",
        )
        val thanks = reply.copy(id = 3, kind = com.islandsurvival.app.domain.FeedbackMessageKind.THANKS, body = "謝謝你的建議！", coins = 100, diamonds = 10)
        rule.runOnUiThread { vm.feedbackMessagesForTest(listOf(reply, thanks)) }
        rule.waitForIdle()
        assertEquals(com.islandsurvival.app.domain.InboxKind.REPLY, vm.inbox.single { it.id == "fb:2" }.kind)
        // A thank-you is paid without a letter.
        assertTrue(vm.inbox.none { it.id == "fb:3" })
        tab("settings")
        openSettings("INBOX")
        waitText("管理員回覆了你的建議回饋")
        shot("37_inbox_reply")
        // 0.85.5: the admin edits the reply; the letter already here reads the new text.
        rule.runOnUiThread { vm.feedbackMessagesForTest(listOf(reply.copy(body = "已經做好了，0.86 見！"), thanks)) }
        rule.waitForIdle()
        assertTrue(vm.inbox.single { it.id == "fb:2" }.body.startsWith("已經做好了，0.86 見！"))
        assertEquals(1, vm.inbox.count { it.id == "fb:2" })
        rule.runOnUiThread { vm.feedbackMessagesForTest(listOf(reply.copy(retracted = true), thanks)) }
        rule.waitForIdle()
        assertTrue(vm.inbox.none { it.id == "fb:2" })
    }
}

/** Announcements edited or taken back by admins (on the admin website): the 信箱 follows. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AnnouncementAdminFlowTest : FlowTestBase("annadmin_") {

    @Test
    fun editsReachTheInboxAndRetractionsLeaveIt() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val at = "2026-11-01T12:00:00+00:00"
        val first = com.islandsurvival.app.domain.Announcement(31, "原本的標題", "原本的內容", at)
        rule.runOnUiThread { vm.announcementsForTest(listOf(first)) }
        waitTag("announcement-popup")
        rule.onNodeWithTag("announcement-ok").performClick()
        // Idle the main looper while waiting: the inbox is saved from viewModelScope, which a plain
        // waitUntil doesn't run (this was the flaky part in the full suite).
        settle { vm.popupAnnouncement == null && vm.inbox.singleOrNull { it.id == "ann:31" }?.read == true }

        // Edited on the server: the 信箱 copy changes, still read, and nothing pops up.
        val edited = first.copy(title = "改過的標題", body = "改過的內容", updatedAt = "2026-11-02T12:00:00+00:00")
        rule.runOnUiThread { vm.announcementsForTest(listOf(edited)) }
        settle { vm.inbox.singleOrNull { it.id == "ann:31" }?.title == "改過的標題" }
        val m = vm.inbox.single { it.id == "ann:31" }
        assertEquals("改過的標題", m.title)
        assertEquals("改過的內容", m.body)
        assertTrue(m.read)
        assertEquals(null, vm.popupAnnouncement)

        // Taken back: gone from the 信箱.
        rule.runOnUiThread { vm.announcementsForTest(emptyList(), retracted = setOf(31L)) }
        settle { vm.inbox.none { it.id == "ann:31" } }

        // Taken back while it is popped up: the popup goes too.
        val second = com.islandsurvival.app.domain.Announcement(32, "會被收回的公告", "x", at)
        rule.runOnUiThread { vm.announcementsForTest(listOf(second)) }
        waitTag("announcement-popup")
        rule.runOnUiThread { vm.announcementsForTest(listOf(second.copy(retracted = true))) }
        settle { vm.popupAnnouncement == null && vm.inbox.none { it.id == "ann:32" } }
    }

    private fun settle(done: () -> Boolean) = rule.waitUntil(10_000) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        done()
    }
}

/** HP 0: the Game Over screen plays, shows the level going down, and closes with 重新出發. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class GameOverFlowTest : FlowTestBase("gameover_") {

    @Test
    fun gameOverScreenShowsTheLevelDropAndCloses() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        rule.runOnUiThread { vm.showGameOverForTest(com.islandsurvival.app.domain.GameOver(fromLevel = 5, toLevel = 4, xpLost = 320)) }
        waitTag("game-over")
        rule.mainClock.advanceTimeBy(6_000) // the whole animation
        waitText("等級 −1（Lv 5 → Lv 4）")
        waitText("經驗值歸零（−320 XP）")
        rule.onNodeWithTag("game-over-level", useUnmergedTree = true).assertExists()
        shot("9h_game_over")
        rule.onNodeWithTag("game-over-ok", useUnmergedTree = true).performScrollTo().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("game-over").fetchSemanticsNodes().isEmpty() }
    }
}

/** Google Play in-app updates, with Google's fake Play (FakeAppUpdateManager). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PlayUpdateFlowTest : FlowTestBase("play_") {
    private fun settle(vm: GameViewModel, until: () -> Boolean) {
        repeat(100) { if (!until()) { rule.waitForIdle(); Thread.sleep(50) } }
    }

    @Test
    fun theAdminsMinimumBlocksTheAppAndOpensPlaysUpdate() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val fake = com.google.android.play.core.appupdate.testing.FakeAppUpdateManager(rule.activity)
        fake.setUpdateAvailable(com.islandsurvival.app.BuildConfig.VERSION_CODE + 1)
        // 管理後台 → App 設定 → 強制更新: this build is below the minimum.
        vm.policySourceForTest = { com.islandsurvival.app.domain.UpdatePolicy(minVersionCode = com.islandsurvival.app.BuildConfig.VERSION_CODE + 1) }
        rule.runOnUiThread {
            vm.usePlayUpdatesForTest(com.islandsurvival.app.platform.PlayUpdates(fake))
            vm.checkAppUpdate()
        }
        settle(vm) { vm.requiredUpdate != null && fake.isImmediateFlowVisible }
        assertTrue(fake.isImmediateFlowVisible) // Play's full-screen update
        waitTag("force-update")
        shot("18_force_update")
        // Cancelling Play's screen leaves the app blocked; 立即更新 opens it again.
        rule.runOnUiThread { fake.userRejectsUpdate() }
        rule.onNodeWithTag("force-update-go").performClick()
        settle(vm) { fake.isImmediateFlowVisible }
        assertTrue(fake.isImmediateFlowVisible)
        assertTrue(rule.onAllNodesWithTag("island-map").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun aNewAOrBOrAHighPriorityIsNotForcedAnyMore() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val fake = com.google.android.play.core.appupdate.testing.FakeAppUpdateManager(rule.activity)
        val current = com.islandsurvival.app.BuildConfig.VERSION_CODE
        val nextB = (current / 100 + 1) * 100 // A.B+1.0
        fake.setUpdateAvailable(nextB)
        fake.setUpdatePriority(5)
        vm.policySourceForTest = { com.islandsurvival.app.domain.UpdatePolicy() }
        rule.runOnUiThread {
            vm.usePlayUpdatesForTest(com.islandsurvival.app.platform.PlayUpdates(fake))
            vm.checkAppUpdate()
        }
        settle(vm) { vm.playAvailable > 0 }
        org.junit.Assert.assertEquals(nextB, vm.playAvailable)
        org.junit.Assert.assertNull(vm.requiredUpdate)
        assertTrue(!fake.isImmediateFlowVisible)
        assertTrue(rule.onAllNodesWithTag("force-update").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun theServersMinimumVersionIsRequiredEvenOffline() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        // The last policy read from the server (kept for when the phone is offline).
        com.islandsurvival.app.platform.UpdatePolicyStore(rule.activity).policy =
            com.islandsurvival.app.domain.UpdatePolicy(minVersionCode = com.islandsurvival.app.BuildConfig.VERSION_CODE + 1, message = "修正存檔問題，請更新")
        // Offline for real: CI can reach the project's Supabase, whose live policy would win.
        vm.policySourceForTest = { throw java.io.IOException("offline") }
        rule.runOnUiThread { vm.checkAppUpdate() }
        settle(vm) { vm.requiredUpdate != null }
        waitTag("force-update")
        waitText("修正存檔問題，請更新")
        waitText("前往 Google Play") // not installed from Play: the store page
    }

    @Test
    fun aNewCIsNotPromptedButCheckForUpdatesDownloadsIt() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val fake = com.google.android.play.core.appupdate.testing.FakeAppUpdateManager(rule.activity)
        fake.setUpdateAvailable(com.islandsurvival.app.BuildConfig.VERSION_CODE + 1) // only C changes
        rule.runOnUiThread {
            vm.usePlayUpdatesForTest(com.islandsurvival.app.platform.PlayUpdates(fake))
            vm.checkAppUpdate()
        }
        settle(vm) { vm.playAvailable > 0 }
        org.junit.Assert.assertEquals(com.islandsurvival.app.BuildConfig.VERSION_CODE + 1, vm.playAvailable)
        assertTrue(!fake.isConfirmationDialogVisible) // no prompt: admins suggest it with an announcement
        org.junit.Assert.assertNull(vm.requiredUpdate)
        // 設定 → 關於 → 檢查更新 downloads it in the background.
        rule.runOnUiThread { vm.checkAppUpdate(manual = true) }
        settle(vm) { fake.isConfirmationDialogVisible }
        assertTrue(fake.isConfirmationDialogVisible) // Play's "download in the background?"
        org.junit.Assert.assertNull(vm.requiredUpdate)
        rule.runOnUiThread {
            fake.userAcceptsUpdate()
            fake.downloadStarts()
            fake.downloadCompletes()
        }
        settle(vm) { vm.playUpdateDownloaded }
        waitTag("update-ready")
        rule.onNodeWithTag("update-restart").performClick()
        settle(vm) { fake.isInstallSplashScreenVisible }
        assertTrue(fake.isInstallSplashScreenVisible)
    }
}


/** 設定 → 外觀與音效 → 語言: English switches every screen at once, and the choice is kept. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class LanguageFlowTest : FlowTestBase("en_") {

    @org.junit.After
    fun backToChinese() {
        com.islandsurvival.app.domain.I18n.lang = com.islandsurvival.app.domain.Lang.ZH
    }

    @Test
    fun englishCanBeChosenInSettingsAndShowsEverywhere() {
        waitTag("island-map")
        tab("settings")
        openSettings("APPEARANCE")
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("language-en"))
        rule.onNodeWithTag("language-en").performClick()
        rule.waitForIdle()
        waitText("Look & sound")
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("en", com.islandsurvival.app.platform.UiPrefs(ctx).language)
        assertEquals(com.islandsurvival.app.domain.Lang.EN, com.islandsurvival.app.domain.I18n.lang)
        // The bottom bar and other tabs are in English too.
        tab("shop")
        waitText("Buildings")
        shot("shop")
        tab("today")
        waitText("Quests")
        tab("island")
        waitTag("island-map")
        shot("island")
        // Back to Chinese.
        tab("settings")
        // The 我的 tab comes back on the settings page it was left on (外觀與音效).
        waitTag("settings-back")
        waitText("Look & sound")
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("language-zh"))
        rule.onNodeWithTag("language-zh").performClick()
        waitText("外觀與音效")
    }
}

/** 0.82.4: the one-time question, a city picked, the weather on the island, and off again in 設定. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WeatherFlowTest : FlowTestBase("weather_") {

    @Test
    fun pickACityAndSeeItsWeather() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        // Not asked by itself in tests; a player updating to 0.82.4 sees this.
        assertTrue(rule.onAllNodesWithTag("weather-ask").fetchSemanticsNodes().isEmpty())
        rule.runOnUiThread { vm.openWeatherAskForTest() }
        waitTag("weather-ask")
        rule.onNodeWithTag("weather-ask-ok").assertIsNotEnabled()
        rule.onNodeWithTag("weather-city-TAIPEI").performClick()
        shotDialog("01_weather_ask")
        rule.onNodeWithTag("weather-ask-ok").performClick()
        rule.waitUntil(5_000) { !vm.weatherAsk && vm.weatherCity == com.islandsurvival.app.domain.TwCity.TAIPEI }
        // No network in tests: the reading is given directly.
        rule.runOnUiThread { vm.weatherForTest(com.islandsurvival.app.domain.TwCity.TAIPEI, com.islandsurvival.app.domain.Weather.RAIN) }
        // 0.82.6: an icon in the map's button column (no zoom, recentre or share any more).
        waitTag("map-weather")
        rule.onNodeWithContentDescription("天氣：台北市・下雨").assertExists()
        assertTrue(rule.onAllNodesWithContentDescription("放大地圖").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithContentDescription("分享島嶼").fetchSemanticsNodes().isEmpty())
        waitTag("weather-layer")
        shot("02_weather_rain")
        // Tapping it says where and what.
        rule.onNodeWithTag("map-weather").performClick()
        rule.waitUntil(5_000) { vm.message?.startsWith("台北市・下雨") == true }
        // Every kind has its own icon (one shot each, to look at).
        com.islandsurvival.app.domain.Weather.entries.forEach { w ->
            rule.runOnUiThread { vm.weatherForTest(com.islandsurvival.app.domain.TwCity.TAIPEI, w) }
            rule.waitUntil(5_000) { rule.onAllNodesWithContentDescription("天氣：台北市・${w.label}").fetchSemanticsNodes().isNotEmpty() }
            shot("icon_${w.name}")
        }
        rule.runOnUiThread { vm.weatherForTest(com.islandsurvival.app.domain.TwCity.TAIPEI, com.islandsurvival.app.domain.Weather.FOG) }
        rule.onNodeWithContentDescription("天氣：台北市・起霧").assertExists()
        shot("03_weather_fog")
        rule.runOnUiThread { vm.weatherForTest(com.islandsurvival.app.domain.TwCity.TAIPEI, com.islandsurvival.app.domain.Weather.CLOUDY) }
        rule.onNodeWithContentDescription("天氣：台北市・多雲").assertExists()
        shot("04_weather_cloudy")
        rule.runOnUiThread { vm.weatherForTest(com.islandsurvival.app.domain.TwCity.TAIPEI, com.islandsurvival.app.domain.Weather.OVERCAST) }
        rule.onNodeWithContentDescription("天氣：台北市・陰天").assertExists()
        shot("05_weather_overcast")
        // Clear skies draw nothing over the map.
        rule.runOnUiThread { vm.weatherForTest(com.islandsurvival.app.domain.TwCity.TAIPEI, com.islandsurvival.app.domain.Weather.CLEAR) }
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("weather-layer").fetchSemanticsNodes().isEmpty() }
        // 設定 → 外觀與音效: change it, or turn it off.
        rule.runOnUiThread { vm.selectTab(Tab.SETTINGS); vm.settingsSection = SettingsSection.APPEARANCE }
        waitTag("settings-list")
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("weather-off"))
        rule.onNodeWithTag("weather-off").performClick()
        rule.waitUntil(5_000) { vm.weatherCity == null && vm.weather == null }
        rule.runOnUiThread { vm.selectTab(Tab.ISLAND) }
        waitTag("island-map")
        assertTrue(rule.onAllNodesWithTag("map-weather").fetchSemanticsNodes().isEmpty())
    }
}

/** 0.85.2: the admins' events on the HUD, system letters with gifts, bans, tutorial progress. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class OpsFlowTest : FlowTestBase("ops_") {
    private fun iso(ms: Long) = java.time.Instant.ofEpochMilli(ms).toString()

    @Test
    fun eventsLettersAndBans() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val now = System.currentTimeMillis()
        // A letter with a gift and one without: both in the 信箱, the gift paid once.
        val coins = vm.player.value!!.coins
        val gift = com.islandsurvival.app.domain.CodeReward("mail:5", coins = 500)
        val mail = listOf(
            com.islandsurvival.app.domain.AdminMail(5, "補償", "昨天的問題，抱歉！", gift, "2026-11-18T10:00:00+00:00", false),
            com.islandsurvival.app.domain.AdminMail(6, "通知", "週末維修", null, "2026-11-18T11:00:00+00:00", false),
        )
        rule.runOnUiThread { vm.adminMailForTest(mail) { id -> if (id == 5L) gift else null } }
        rule.waitUntil(10_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.player.value?.coins == coins + 500
        }
        assertTrue(vm.inbox.any { it.id == "mail:5" && it.body.contains("附上：金幣 ×500") })
        assertTrue(vm.inbox.any { it.id == "mail:6" })
        rule.runOnUiThread { vm.adminMailForTest(mail) { gift } }
        repeat(20) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.waitForIdle() }
        assertEquals(coins + 500, vm.player.value!!.coins)
        // 0.85.5: edited on the admin website: the letter already here reads the new words, the gift isn't paid again.
        rule.runOnUiThread { vm.adminMailForTest(listOf(mail[0].copy(title = "補償（更正）", body = "前天的問題，抱歉！"), mail[1])) { gift } }
        rule.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.inbox.any { it.id == "mail:5" && it.title == "補償（更正）" }
        }
        val edited = vm.inbox.single { it.id == "mail:5" }
        assertTrue(edited.body.startsWith("前天的問題，抱歉！") && edited.body.contains("附上：金幣 ×500"))
        assertEquals(coins + 500, vm.player.value!!.coins)
        // Taken back: out of the 信箱.
        rule.runOnUiThread { vm.adminMailForTest(listOf(mail[1].copy(retracted = true))) }
        rule.waitUntil(5_000) { vm.inbox.none { it.id == "mail:6" } }

        // Two events on now: double coins, and the shop at half price.
        val events = """[{"id":1,"kind":"coins","percent":100,"title":"週末雙倍金幣","starts_at":"${iso(now - 3_600_000)}","ends_at":"${iso(now + 3_600_000)}"},
            {"id":2,"kind":"shop_sale","percent":100,"title":"商店半價","starts_at":"${iso(now - 60_000)}","ends_at":"${iso(now + 7_200_000)}"},
            {"id":3,"kind":"xp","percent":50,"title":"下週的","starts_at":"${iso(now + 86_400_000)}","ends_at":"${iso(now + 2 * 86_400_000)}"}]"""
        rule.runOnUiThread { vm.opsForTest(eventsJson = events) }
        waitTag("live-event")
        waitText("活動・2 個活動中")
        // On the 清晨 pill's line, it sits level with it (its 48dp touch box doesn't push it down).
        run {
            val phase = rule.onNodeWithTag("day-phase").fetchSemanticsNode().boundsInRoot
            val live = rule.onNodeWithTag("live-event").fetchSemanticsNode().boundsInRoot
            if (live.top < phase.bottom && live.bottom > phase.top) { // the same line
                assertTrue("event pill not level: ${live.center.y} vs ${phase.center.y}", kotlin.math.abs(live.center.y - phase.center.y) < 2f)
            }
        }
        rule.waitUntil(10_000) { vm.player.value?.onSale(System.currentTimeMillis()) == true }
        assertEquals(100, com.islandsurvival.app.domain.LiveOps.boost(vm.liveEvents, System.currentTimeMillis()).coinPercent)
        rule.onNodeWithTag("live-event").performClick()
        rule.waitUntil(5_000) { vm.message?.contains("週末雙倍金幣：專注金幣 ×2") == true }
        shot("60_live_event")

        // A full ban is the whole app until it's lifted.
        rule.runOnUiThread { vm.opsForTest(banJson = """{"kind":"full","reason":"作弊","until":"${iso(now + 86_400_000)}"}""") }
        rule.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.activeBan != null
        }
        waitTag("ban-screen")
        waitText("你的帳號已被停權")
        shot("61_ban")
        rule.runOnUiThread { vm.opsForTest(banJson = "") }
        rule.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.activeBan == null
        }
        waitTag("island-map")
        // A social ban leaves the app as it is.
        rule.runOnUiThread { vm.opsForTest(banJson = """{"kind":"social","reason":"騷擾","until":null}""") }
        rule.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.activeBan?.kind == com.islandsurvival.app.domain.BanKind.SOCIAL
        }
        assertTrue(rule.onAllNodesWithTag("ban-screen").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun unlimitedResourcesSwitchOnAndBack() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        fun idle(cond: () -> Boolean) = rule.waitUntil(10_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            cond()
        }
        val coins = vm.player.value!!.coins
        val diamonds = vm.player.value!!.diamonds
        // A regular player: the switch does nothing.
        rule.runOnUiThread { vm.unlimitedForTest(true) }
        repeat(10) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.waitForIdle() }
        assertFalse(vm.unlimited)
        assertEquals(coins, vm.player.value!!.coins)
        // An admin with it on: plenty to spend (the real number stays), and the HUD says 無限.
        rule.runOnUiThread {
            vm.setRoleForTest(com.islandsurvival.app.domain.Role.ADMIN)
            vm.unlimitedForTest(true)
        }
        idle { vm.player.value?.coins == coins + com.islandsurvival.app.domain.AdminRules.AMOUNT }
        assertTrue(vm.unlimited)
        waitText("無限")
        shot("63_unlimited_on")
        // Off: the real amounts come back.
        rule.runOnUiThread { vm.unlimitedForTest(false) }
        idle { vm.player.value?.coins == coins }
        assertEquals(diamonds, vm.player.value!!.diamonds)
        assertFalse(vm.unlimited)
    }

    @Test
    fun tutorialProgressIsKept() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val prefs = rule.activity.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)
        rule.runOnUiThread { vm.startTutorial(force = true) }
        rule.waitUntil(5_000) { prefs.getInt("tutorial_reached", -1) == TutorialStep.WELCOME.ordinal }
        rule.runOnUiThread { vm.finishTutorial() }
        rule.waitUntil(5_000) { prefs.getInt("tutorial_reached", -1) == TutorialStep.DONE.ordinal }
    }
}

/** 1.0.0: the 廣告禮包, three a day; after the ad, pick one of three chests. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AdChestFlowTest : FlowTestBase("") {

    @Test
    fun watchAnAdAndPickAChest() {
        waitTag("island-map")
        tab("today")
        rule.onNodeWithTag("today-tab-QUESTS").performClick()
        waitText("今日任務")
        rule.onNodeWithTag("today-list").performScrollToNode(hasTestTag("ad-card"))
        waitText("今天還有 3 / 3 次")
        rule.onNodeWithTag("watch-ad").performClick()
        waitTag("finish-ad")
        rule.onNodeWithTag("finish-ad").performClick()
        waitTag("ad-chests")
        waitText("選一個寶箱")
        shotDialog("17_ad_chests")
        rule.onNodeWithTag("ad-chest-1").performClick()
        waitTag("ad-chest-won")
        waitText("打開了！")
        shotDialog("17a_ad_chest_open")
        rule.onNodeWithTag("ad-chest-close").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("ad-chests").fetchSemanticsNodes().isEmpty() }
        waitText("今天還有 2 / 3 次")
    }
}

/** 過季限定: a member buys a past month's pass building with diamonds; this month's aren't sold. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class LimitedShopFlowTest : FlowTestBase("limited_") {
    @org.junit.After fun unpin() { com.islandsurvival.app.domain.PassThemes.testToday = null }

    @Test
    fun memberBuysAPastPassBuilding() {
        com.islandsurvival.app.domain.PassThemes.testToday = java.time.LocalDate.of(2027, 2, 10)
        waitTag("island-map")
        val dao = com.islandsurvival.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        kotlinx.coroutines.runBlocking { dao.updatePlayer(dao.player()!!.copy(diamonds = 0)) }
        rule.onNodeWithTag("pill-diamonds").performClick()
        waitTag("shop-sections")
        rule.onNodeWithTag("shop-tab-MEMBERSHIP").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("shop-membership")
        // December's and January's buildings are past; February's (情人節) is in this month's pass.
        rule.onNodeWithTag("shop-membership").performScrollToNode(hasTestTag("limited-PASS_NY_LION"))
        assertTrue(rule.onAllNodesWithTag("limited-PASS_VAL_SWING").fetchSemanticsNodes().isEmpty())
        // Not a member: the button offers the membership.
        rule.onNodeWithTag("limited-buy-PASS_NY_LION", useUnmergedTree = false).assertTextContains("開通月卡", substring = true)

        kotlinx.coroutines.runBlocking {
            dao.updatePlayer(dao.player()!!.copy(diamonds = 300, subscriptionUntilMs = System.currentTimeMillis() + 7 * 86_400_000L))
        }
        rule.waitUntil(5_000) { rule.onAllNodes(hasTestTag("limited-buy-PASS_NY_LION") and hasText("160", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        shot("01_membership_limited")
        rule.onNodeWithTag("limited-buy-PASS_NY_LION").performClick()
        waitTag("limited-confirm")
        shotDialog("02_confirm")
        rule.onNodeWithTag("limited-confirm").performClick()
        waitText("買好了")
        org.junit.Assert.assertEquals(140, kotlinx.coroutines.runBlocking { dao.player()!!.diamonds })
        rule.waitUntil(5_000) { rule.onAllNodes(androidx.compose.ui.test.hasAnyAncestor(hasTestTag("limited-PASS_NY_LION")) and hasText("已有 1", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }
}
