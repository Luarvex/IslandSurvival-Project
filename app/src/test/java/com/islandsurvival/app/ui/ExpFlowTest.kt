package com.islandsurvival.app.ui

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.MainActivity
import com.islandsurvival.app.domain.Exp
import com.islandsurvival.app.domain.ExpRecord
import com.islandsurvival.app.domain.ExpUi
import com.islandsurvival.app.platform.CloudException
import com.islandsurvival.app.platform.ExpApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** The research build from the code to the result, once per group. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ExpFlowTest {
    private class Server : ExpApi {
        var group = "A"
        var joined = false
        var treatmentIn = -1L // days
        var offline = false
        var left = false
        val devices = mutableSetOf<String>()
        val log = LinkedHashMap<Long, ExpRecord>()
        private fun day(n: Long) = System.currentTimeMillis() + n * 86_400_000L
        private fun json() = if (!joined) """{"joined":false}""" else
            """{"joined":true,"no":12,"test":false,"withdrawn":$left,"group":${if (treatmentIn < 0) "\"$group\"" else "null"},"baseline_ms":${day(-8)},"treatment_ms":${day(treatmentIn)},"end_ms":${day(20)}}"""
        private fun net(device: String) { if (offline) throw CloudException("network: off"); devices += device }
        override suspend fun expState(device: String): String { net(device); return json() }
        override suspend fun expJoin(device: String, code: String): String {
            net(device)
            if (code != "123456") return """{"error":"exp_bad_code"}"""
            joined = true
            return json()
        }
        override suspend fun expLog(device: String, records: List<ExpRecord>) { net(device); records.forEach { log[it.startMs] = it } }
        override suspend fun expLeave(device: String): String { net(device); left = true; return json() }
    }

    private val server = Server()
    private val setup = object : ExternalResource() {
        override fun before() {
            Exp.on = true
            expApiForTest = server
            androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory::class.java
                .getDeclaredField("_instance").apply { isAccessible = true }.set(null, null)
            val ctx = ApplicationProvider.getApplicationContext<Context>()
            com.islandsurvival.app.data.GameDatabase.resetForTests()
            ctx.deleteDatabase("exp.db")
            listOf("study", "ui", "dev", "cloud").forEach { ctx.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        }

        override fun after() {
            Exp.on = false
            Exp.ui = ExpUi.A
            expApiForTest = null
            com.islandsurvival.app.data.GameDatabase.resetForTests()
        }
    }
    private val rule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(setup).around(rule)

    private val vm get() = ViewModelProvider(rule.activity)[GameViewModel::class.java]
    private fun waitTag(tag: String) = rule.waitUntilAtLeastOneExists(hasTestTag(tag), 20_000)
    private fun until(done: () -> Boolean) = rule.waitUntil(20_000) { done() }

    private fun words(): String = rule.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().joinToString("\n") { n ->
        n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty() + " " +
            n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ").orEmpty()
    }

    private fun shot(name: String) {
        val dir = System.getenv("SCREENSHOT_DIR") ?: return
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        java.io.File(dir).mkdirs()
        java.io.File(dir, "exp_$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) }
    }

    private fun join() {
        waitTag("exp-join")
        rule.onNodeWithTag("exp-code").performTextInput("999999")
        rule.onNodeWithTag("exp-join-go").performClick()
        until { vm.expError != null }
        assertTrue("沒有這組代碼" in words())
        rule.runOnUiThread { vm.expJoin("123456") }
        waitTag("onboarding")
        shot("1_permissions")
        rule.onNodeWithTag("onboarding-done").performClick()
        waitTag("tab-bar")
    }

    private fun start(minutes: Int = 25) {
        rule.runOnUiThread { vm.selectTab(Tab.FOCUS) }
        waitTag("btn-start")
        shot("${server.group}_2_focus")
        rule.runOnUiThread { vm.startFocus(minutes) }
        waitTag("btn-abandon")
    }

    private fun finish(minutes: Long = 25) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(minutes * 60 + 5))
        rule.mainClock.advanceTimeBy(1_000)
        waitTag("exp-result")
    }

    private fun rate(n: Int) {
        rule.onNodeWithTag("exp-rate-$n").performScrollTo().performClick()
        until { server.log.values.lastOrNull()?.rating == n }
        shot("${server.group}_4_result")
        rule.onNodeWithTag("exp-result-done").performScrollTo().performClick()
    }

    private fun noGameWords() {
        val w = words()
        listOf("金幣", "HP", "島嶼", "小島", "島民", "經驗", "鑽石", "獎勵", "任務", "商店").forEach { assertTrue("plain timer shows $it:\n$w", it !in w) }
    }

    @Test
    fun groupAIsOnlyATimer() {
        join()
        rule.onAllNodesWithTag("tab-island").fetchSemanticsNodes().let { assertEquals(0, it.size) }
        noGameWords()
        start()
        noGameWords()
        shot("A_3_running")
        rule.onNodeWithTag("btn-abandon").performClick()
        waitTag("confirm-abandon")
        noGameWords()
        rule.onNodeWithTag("confirm-abandon").performClick()
        waitTag("exp-result")
        noGameWords()
        rate(2)
        rule.waitForIdle()
        rule.onNodeWithTag("tab-settings").performClick()
        waitTag("exp-records")
        noGameWords()
        shot("A_5_records")
        val r = server.log.values.single()
        assertEquals("ABANDONED", r.status)
        assertEquals(true, r.usageOk)
        assertEquals(false, r.guardOk)
        assertEquals(ExpUi.A, r.ui)
        assertEquals(1, server.devices.size)
        assertEquals(64, server.devices.single().length)
    }

    private fun game(group: String, before: String, running: String, giveUp: String, won: String, lost: String) {
        server.group = group
        join()
        waitTag("island-map")
        shot("${group}_1_island")
        listOf("HP", "鑽石", "朋友", "信箱", "土地養分", "留言板").forEach { assertTrue("island shows $it", it !in words()) }
        val coins = vm.player.value!!.coins
        start()
        assertTrue(running in words())
        shot("${group}_3_running")
        finish()
        assertTrue(won in words())
        rate(5)
        rule.runOnUiThread { vm.dismissLevelUp(); vm.selectTab(Tab.FOCUS) }
        until { vm.player.value!!.coins == coins + 50 }
        waitTag("exp-frame-before")
        assertTrue(before in words())
        start()
        rule.onNodeWithTag("btn-abandon").performClick()
        waitTag("confirm-abandon")
        assertTrue(giveUp in words())
        rule.onNodeWithTag("confirm-abandon").performClick()
        waitTag("exp-result")
        assertTrue(lost in words())
        rate(3)
        assertEquals(coins + 50, vm.player.value!!.coins)
        assertEquals(listOf("COMPLETED", "ABANDONED"), server.log.values.map { it.status })
        rule.runOnUiThread { vm.dismissLevelUp(); vm.selectTab(Tab.SHOP) }
        waitTag("shop-grid")
        shot("${group}_5_shop")
        listOf("鑽石", "會員", "禮包碼", "儲值", "攤位").forEach { assertTrue("shop shows $it", it !in words()) }
        rule.runOnUiThread { vm.selectTab(Tab.TODAY) }
        waitTag("exp-quests")
        assertTrue("金幣" !in words())
        shot("${group}_6_quests")
    }

    @Test
    fun groupBIsPromisedTheCoins() = game("B", "完成這場專注，可以得到 50 金幣".replace("50", "${vmMinutes * 2}"), "完成後可以得到 50 金幣", "就得不到 50 金幣", "你得到了 50 金幣", "這場沒有得到金幣")

    @Test
    fun groupCHasTheCoinsTakenBack() = game("C", "先給你 ${vmMinutes * 2} 金幣，中途放棄就收回", "你已經拿到 50 金幣，放棄就收回", "已經給你的 50 金幣會收回", "50 金幣是你的了", "50 金幣已收回")

    @Test
    fun theResearchersCodeTriesEveryGroupWithoutTheServer() {
        server.offline = true
        waitTag("exp-join")
        rule.onNodeWithTag("exp-code").performTextInput(Exp.FREE_CODE)
        rule.onNodeWithTag("exp-join-go").performClick()
        waitTag("exp-pick")
        shot("free_pick")
        rule.onNodeWithTag("exp-pick-B").performClick()
        waitTag("onboarding")
        rule.onNodeWithTag("onboarding-done").performClick()
        waitTag("island-map")
        val coins = vm.player.value!!.coins
        start()
        assertTrue("完成後可以得到 50 金幣" in words())
        finish()
        rule.onNodeWithTag("exp-rate-4").performScrollTo().performClick()
        until { vm.exp.ratingOf(lastStart()) == 4 }
        rule.onNodeWithTag("exp-result-done").performScrollTo().performClick()
        until { vm.player.value!!.coins == coins + 50 }
        // Out and into the others, twice round.
        for (g in listOf("C", "A", "B", "C")) {
            rule.runOnUiThread { vm.dismissLevelUp(); vm.selectTab(Tab.SETTINGS) }
            waitTag("exp-try-end")
            if (g == "A") shot("free_records")
            rule.onNodeWithTag("exp-try-end").performScrollTo().performClick()
            waitTag("exp-pick")
            rule.onNodeWithTag("exp-pick-$g").performClick()
            waitTag("tab-bar")
            assertEquals(g, vm.exp.ui.name)
            assertEquals(if (g == "A") 0 else 1, rule.onAllNodesWithTag("tab-island").fetchSemanticsNodes().size)
        }
        assertEquals(0, vm.exp.waiting)
        assertEquals(0, server.log.size)
        assertEquals(0, server.devices.size)
        // A real code on the same phone afterwards starts with a fresh island.
        rule.runOnUiThread { vm.expEndTry() }
        waitTag("exp-pick")
        rule.onNodeWithTag("exp-pick-cancel").performScrollTo().performClick()
        waitTag("exp-join")
        server.offline = false
        server.group = "B"
        rule.runOnUiThread { vm.expJoin("123456") }
        until { vm.exp.state.no == 12 && !vm.exp.tried && vm.player.value?.coins == coins }
        assertEquals(0, server.log.size)
    }

    private fun lastStart(): Long = ExpRecord.list(
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("study", Context.MODE_PRIVATE).getString("last", null),
    ).single().startMs

    /** The focus page's length when nothing was picked. */
    private val vmMinutes = 25

    @Test
    fun theFirstWeekIsPlainForEveryoneAndOfflineSessionsWait() {
        server.group = "C"
        server.treatmentIn = 3
        join()
        noGameWords()
        server.offline = true
        start()
        finish()
        noGameWords()
        rule.onNodeWithTag("exp-rate-4").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(1, vm.exp.waiting)
        assertEquals(0, server.log.size)
        server.offline = false
        until { rule.runOnUiThread { vm.expSync() }; server.log.values.singleOrNull()?.rating == 4 && vm.exp.waiting == 0 }
        assertEquals(ExpUi.A, server.log.values.single().ui)
        // Leaving: nothing but the goodbye page.
        rule.onNodeWithTag("exp-result-done").performScrollTo().performClick()
        rule.runOnUiThread { vm.expLeave() }
        waitTag("exp-withdrawn")
        assertNotNull(rule.onNodeWithText("你已經退出實驗").fetchSemanticsNode())
    }
}
