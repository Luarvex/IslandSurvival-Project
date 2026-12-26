package com.islandsurvival.app.ui

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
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
import com.islandsurvival.app.domain.ExpAsk
import com.islandsurvival.app.platform.Reminders
import org.junit.Assert.assertNull
import org.robolectric.Shadows.shadowOf
import com.islandsurvival.app.domain.ExpRecord
import com.islandsurvival.app.domain.ExpSurvey
import com.islandsurvival.app.domain.ExpSurveyKind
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
        val answers = mutableMapOf<ExpSurveyKind, org.json.JSONObject>()
        var ended = false
        var gift: String? = null
        var focus = "{}"
        /** Once the study is explained: what the server adds for this participant. */
        var debrief: String? = null
        var revealMs: Long? = null
        private fun day(n: Long) = System.currentTimeMillis() + n * 86_400_000L
        private fun json() = if (!joined) """{"joined":false}""" else
            """{"joined":true,"no":12,"test":false,"withdrawn":$left,"group":${if (treatmentIn < 0) "\"$group\"" else "null"},"pre_done":${ExpSurveyKind.PRE in answers},"post_done":${ExpSurveyKind.POST in answers},"gift":${if (gift != null && ExpSurveyKind.POST in answers) "\"$gift\"" else "null"},"focus":$focus,"reveal_ms":${revealMs ?: "null"},"debrief":${debrief ?: "null"},"start_ms":${if (ExpSurveyKind.PRE !in answers) "null" else day(if (ended) -21 else treatmentIn - 7)}}"""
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
        override suspend fun expAnswer(device: String, kind: ExpSurveyKind, answers: org.json.JSONObject, atMs: Long) { net(device); this.answers.putIfAbsent(kind, answers) }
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
        waitTag("exp-survey")
        rule.runOnUiThread { vm.expAnswer(ExpSurveyKind.PRE, org.json.JSONObject().put("grade", "高一")) }
        waitTag("onboarding")
        until { rule.runOnUiThread { vm.expSync() }; vm.exp.state.startMs != null }
        shot("1_permissions")
        rule.onNodeWithTag("onboarding-done").performClick()
        waitTag("tab-bar")
        if (server.group != "A" && server.treatmentIn < 0) intro(server.group)
    }

    private fun intro(group: String) {
        waitTag("exp-vault-intro-ok")
        assertTrue((if (group == "C") "送你 10,080 鑽石" else "你有一個寶庫了") in words())
        val v = vm.exp.vault!! // a day late, or on the first day
        assertTrue((if (v.settled == 0) "接下來 14 天" else if (group == "C") "已經過了 1 天，現在剩 9,360 鑽石" else "已經過了 1 天，現在有 0 鑽石") in words())
        shot("${group}_0_intro")
        rule.onNodeWithTag("exp-vault-intro-ok").performClick()
        until { !vm.exp.introDue }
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
        listOf("金幣", "寶庫", "HP", "島嶼", "小島", "島民", "經驗", "鑽石", "獎勵", "任務", "商店").forEach { assertTrue("plain timer shows $it:\n$w", it !in w) }
    }

    @Test
    fun groupAIsOnlyATimer() {
        join()
        rule.onAllNodesWithTag("tab-island").fetchSemanticsNodes().let { assertEquals(0, it.size) }
        noGameWords()
        // There is no sleep mode in the study, so asking for the guard doesn't mention it either.
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("btn-blocker-setup"))
        rule.onNodeWithTag("btn-blocker-setup").performClick()
        waitTag("guard-dialog-done")
        noGameWords()
        val said = com.islandsurvival.app.domain.BlockerStep.entries.flatMap { PermissionDisclosure.lines(it) + it.why } + words()
        said.forEach { assertTrue(it, "睡" !in it) }
        rule.onNodeWithTag("guard-dialog-done").performClick()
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
        rule.runOnUiThread { vm.selectTab(Tab.ISLAND) }
        waitTag("island-map")
        shot("${group}_1_island")
        assertTrue("金幣" in words()); assertTrue("建材" !in words())
        listOf("HP", "鑽石", "朋友", "信箱", "土地養分", "留言板").forEach { assertTrue("island shows $it", it !in words()) }
        val coins = vm.player.value!!.coins
        start()
        assertTrue(running in words())
        shot("${group}_3_running")
        finish()
        assertTrue(won in words())
        assertTrue("拿到 50 金幣，可以蓋島嶼" in words())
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
        assertTrue("金幣" in words()); assertTrue("建材" !in words())
        listOf("鑽石", "會員", "禮包碼", "儲值", "攤位").forEach { assertTrue("shop shows $it", it !in words()) }
        rule.runOnUiThread { vm.selectTab(Tab.TODAY) }
        waitTag("exp-quests")
        // Yesterday nothing, today 25 of 90 minutes.
        val v = vm.exp.vault!!
        assertEquals(if (group == "C") 9_360 else 0, v.diamonds)
        assertEquals(if (group == "C") 520 else 200, v.tonight)
        assertTrue((if (group == "C") "今晚 12 點會扣 520 鑽石" else "今晚 12 點會加 200 鑽石") in words())
        assertTrue((if (group == "C") "昨天扣了 720 鑽石" else "昨天加了 0 鑽石") in words())
        shot("${group}_6_quests")
        // After reinstalling, the server's minutes count as well.
        server.focus = """{"${v.firstDay}":90,"${v.today}":60}"""
        until { rule.runOnUiThread { vm.expSync() }; vm.exp.vault!!.diamonds == if (group == "C") 10_080 else 720 }
        assertEquals(if (group == "C") 240 else 480, vm.exp.vault!!.tonight)
    }

    @Test
    fun groupBSeesTheVaultFill() = game("B", "專注 $vmMinutes 分鐘，多加 200 鑽石", "完成後，寶庫多加 200 鑽石", "寶庫就不會多加這 200 鑽石", "寶庫多加 200 鑽石", "沒有完成，要加的鑽石沒有變多")

    @Test
    fun groupCSeesTheVaultDrain() = game("C", "專注 $vmMinutes 分鐘，少扣 200 鑽石", "完成後，寶庫少扣 200 鑽石", "寶庫就不會少扣這 200 鑽石", "寶庫少扣 200 鑽石", "沒有完成，要扣的鑽石沒有變少")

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
        intro("B")
        val coins = vm.player.value!!.coins
        start()
        assertTrue("完成後，寶庫多加 200 鑽石" in words())
        finish()
        rule.onNodeWithTag("exp-rate-4").performScrollTo().performClick()
        until { vm.exp.ratingOf(lastStart()) == 4 }
        rule.onNodeWithTag("exp-result-done").performScrollTo().performClick()
        until { vm.player.value!!.coins == coins + 50 }
        assertEquals(200, vm.exp.vault!!.tonight)
        rule.runOnUiThread { vm.exp.skipDay() }
        assertEquals(200, vm.exp.vault!!.diamonds)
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
            assertEquals(g != "A", vm.exp.introDue) // each group starts from its own beginning
            if (g != "A") intro(g)
            assertEquals(mapOf("B" to 0, "C" to 10_080)[g], vm.exp.vault?.diamonds)
        }
        rule.runOnUiThread { repeat(5) { vm.exp.skipDay() } }
        assertEquals(10_080 - 5 * 720, vm.exp.vault!!.diamonds)
        rule.runOnUiThread { vm.selectTab(Tab.TODAY) }
        waitTag("exp-vault")
        shot("free_C_day6")
        assertEquals(0, vm.exp.waiting)
        assertEquals(0, server.log.size)
        assertEquals(0, server.devices.size)
        // The questionnaires can be looked at; nothing is sent.
        rule.runOnUiThread { vm.dismissLevelUp(); vm.selectTab(Tab.SETTINGS) }
        waitTag("exp-preview-post")
        rule.onNodeWithTag("exp-preview-post").performScrollTo().performClick()
        ExpSurvey.post.forEach { fillPage(it) }
        waitTag("exp-ended")
        assertTrue("你的寶庫最後有 6,480 鑽石" in words() && "鑽石的用處" in words())
        rule.onNodeWithTag("exp-ended-close").performScrollTo().performClick()
        waitTag("exp-try-end")
        assertEquals(0, server.answers.size)
        // A real code on the same phone afterwards starts with a fresh island.
        // So can the explanation, with a prize and without.
        rule.onNodeWithTag("exp-preview-told").performScrollTo().performClick()
        waitTag("exp-told")
        assertTrue("這是預覽" in words() && "C 組・每天扣鑽石（你在這一組）" in words())
        rule.onNodeWithTag("exp-won").assertDoesNotExist()
        rule.onNodeWithTag("exp-told-close").performScrollTo().performClick()
        waitTag("exp-preview-won")
        rule.onNodeWithTag("exp-preview-won").performScrollTo().performClick()
        waitTag("exp-won")
        shot("told_preview")
        rule.onNodeWithTag("exp-told-close").performScrollTo().performClick()
        waitTag("exp-try-end")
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

    /** Answers every question on the screen (the first option, 4 on the scales) and goes on. */
    private fun fillPage(page: com.islandsurvival.app.domain.ExpSurveyPage) {
        waitTag("exp-q-${page.questions.first().id}-1")
        page.questions.forEach { q ->
            when (q.ask) {
                ExpAsk.TEXT -> rule.onNodeWithTag("exp-q-${q.id}").performScrollTo().performTextInput("不知道")
                ExpAsk.SCALE -> rule.onNodeWithTag("exp-q-${q.id}-4").performScrollTo().performClick()
                else -> rule.onNodeWithTag("exp-q-${q.id}-0").performScrollTo().performClick()
            }
        }
        assertEquals(page.noBack, rule.onAllNodesWithTag("exp-survey-back").fetchSemanticsNodes().isEmpty() && page != ExpSurvey.pre.first() && page != ExpSurvey.post.first())
        rule.onNodeWithTag("exp-survey-next").performScrollTo().performClick()
        rule.waitForIdle()
    }

    @Test
    fun theQuestionnairesComeByThemselvesBeforeAndAfter() {
        server.treatmentIn = 3
        waitTag("exp-join")
        rule.runOnUiThread { vm.expJoin("123456") }
        waitTag("exp-survey")
        rule.onNodeWithTag("exp-survey-next").assertIsNotEnabled()
        shot("survey_1")
        server.offline = true // the answers wait for a network
        ExpSurvey.pre.forEachIndexed { i, p -> if (i > 0) shot("survey_${i + 1}"); fillPage(p) }
        waitTag("onboarding")
        assertTrue(vm.exp.surveyWaiting)
        server.offline = false
        until { rule.runOnUiThread { vm.expSync() }; !vm.exp.surveyWaiting }
        val pre = server.answers.getValue(ExpSurveyKind.PRE)
        assertEquals("國一", pre.getString("grade"))
        assertEquals("手機內建的專注模式", pre.getJSONArray("tools").getString(0))
        assertEquals(4, pre.getInt("f6"))
        rule.onNodeWithTag("onboarding-done").performClick()
        waitTag("tab-bar")

        // The notification waits for the end of this participant's own 21 days.
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        fun alarm() = shadowOf(app.getSystemService(android.app.AlarmManager::class.java)).scheduledAlarms
            .singleOrNull { shadowOf(it.operation).savedIntent.action == Reminders.ACTION_STUDY_END }
        val notes = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        until { vm.exp.state.startMs != null }
        assertEquals(vm.exp.state.startMs!! + 504 * 3_600_000L, alarm()!!.triggerAtMs)
        kotlinx.coroutines.runBlocking { Reminders.onAlarm(app, Reminders.ACTION_STUDY_END) }
        assertNull(notes.getNotification(Reminders.NOTIFICATION_STUDY_END)) // too early

        server.ended = true
        rule.runOnUiThread { vm.expSync() }
        waitTag("exp-survey")
        kotlinx.coroutines.runBlocking { Reminders.onAlarm(app, Reminders.ACTION_STUDY_END) }
        assertNotNull(notes.getNotification(Reminders.NOTIFICATION_STUDY_END))
        assertTrue(alarm()!!.triggerAtMs > System.currentTimeMillis()) // again tomorrow
        shot("post_1")
        server.offline = true
        ExpSurvey.post.forEach { fillPage(it) }
        waitTag("exp-ended")
        waitTag("exp-not-uploaded")
        rule.onNodeWithTag("exp-all-done").assertDoesNotExist()
        server.offline = false
        until { rule.runOnUiThread { vm.expSync() }; rule.onAllNodesWithTag("exp-all-done").fetchSemanticsNodes().isNotEmpty() }
        assertTrue("no gift code unless one is set", "禮包碼" !in words())
        assertTrue("請先不要跟他們討論" in words())
        server.gift = "thanks-2027"
        until { rule.runOnUiThread { vm.expSync() }; rule.onAllNodesWithTag("exp-gift").fetchSemanticsNodes().isNotEmpty() }
        assertTrue("thanks-2027" in words())
        server.gift = null
        until { rule.runOnUiThread { vm.expSync() }; rule.onAllNodesWithTag("exp-gift").fetchSemanticsNodes().isEmpty() }
        assertNull(alarm())
        assertNull(notes.getNotification(Reminders.NOTIFICATION_STUDY_END))
        shot("ended")
        until { ExpSurveyKind.POST in server.answers }
        val post = server.answers.getValue(ExpSurveyKind.POST)
        assertEquals("專注可以多加鑽石", post.getString("coin_say")) // no. 12: not swapped
        assertEquals("不知道", post.getString("guess"))
        assertEquals("從 0 開始，每天有專注就加鑽石", post.getString("rule_pick"))
        assertEquals("不知道", post.getString("rule_why"))

        // When everyone has finished: a notification that afternoon, and the whole study in the app.
        fun told() = shadowOf(app.getSystemService(android.app.AlarmManager::class.java)).scheduledAlarms
            .singleOrNull { shadowOf(it.operation).savedIntent.action == Reminders.ACTION_STUDY_TOLD }
        assertNull(told())
        server.revealMs = Exp.dayStart(Exp.day(System.currentTimeMillis()) + 3)
        until { rule.runOnUiThread { vm.expSync() }; told() != null }
        assertEquals(server.revealMs!! + 17 * 3_600_000L, told()!!.triggerAtMs)
        waitTag("exp-told-when")
        kotlinx.coroutines.runBlocking { Reminders.onAlarm(app, Reminders.ACTION_STUDY_TOLD) }
        assertNull(notes.getNotification(Reminders.NOTIFICATION_STUDY_TOLD)) // too early
        server.revealMs = Exp.dayStart(Exp.day(System.currentTimeMillis()) - 1)
        until { rule.runOnUiThread { vm.expSync() }; vm.exp.state.revealMs == server.revealMs }
        kotlinx.coroutines.runBlocking { Reminders.onAlarm(app, Reminders.ACTION_STUDY_TOLD) }
        assertNotNull(notes.getNotification(Reminders.NOTIFICATION_STUDY_TOLD))

        fun tell(group: String, extra: String) {
            server.debrief = """{"group":"$group",$extra}"""
            until { rule.runOnUiThread { vm.expSync() }; vm.exp.state.debrief?.toString()?.contains("group=$group") == true && vm.exp.state.debrief == com.islandsurvival.app.domain.ExpDebrief.parse(org.json.JSONObject(server.debrief!!)) }
            waitTag("exp-told")
        }
        tell("B", """"groups":"ABC","gems":3720,"tickets":8,"drawn":false,"won":false,"note":null""")
        assertNull(notes.getNotification(Reminders.NOTIFICATION_STUDY_TOLD)) // it's being read
        assertNull(told())
        waitTag("exp-told-later")
        assertTrue("實驗結束了，謝謝你！" in words() && "B 組・每天加鑽石（你在這一組）" in words() && "C 組・每天扣鑽石" in words())
        assertTrue("抽" !in words() && "請先不要移除 App" in words()) // not a word about prizes until they are drawn
        tell("B", """"groups":"ABC","gems":3720,"tickets":8,"drawn":true,"won":false,"note":null""")
        waitTag("exp-not-won")
        assertTrue("你有 3,720 鑽石，換成 8 張抽獎券" in words() && "每 500 鑽石再加 1 張" in words())
        assertEquals(listOf(1, 1, 2, 8, 21), listOf(0, 499, 500, 3720, Exp.VAULT_TOTAL).map { com.islandsurvival.app.domain.ExpDebrief.tickets(it) })
        rule.onNodeWithTag("exp-won").assertDoesNotExist()
        assertTrue("three groups are explained", listOf("這個實驗想探討「遊戲化」對專注的影響", "損失規避", "三組差在哪裡", "第 1～7 天", "第 8～21 天", "兩組都是 6,720 鑽石", "你在 B 組").all { it in words() })
        // The example holds: 60 minutes a day end the same in both groups.
        val hour = (0L until 14L).associateWith { 60 }
        assertEquals(listOf(6720, 6720), listOf(ExpUi.B, ExpUi.C).map { com.islandsurvival.app.domain.ExpVault(it, 0, 14, hour).diamonds })
        shot("told_lost")
        tell("C", """"groups":"ABC","gems":3720,"tickets":8,"drawn":true,"won":true,"note":null""")
        waitTag("exp-won")
        assertTrue("這幾天我們會去找你發小禮物" in words() && "看完就可以移除這個版本" in words()) // we find them; the phone isn’t needed
        shot("told_won")
        tell("A", """"groups":"AB","gems":720,"tickets":2,"drawn":true,"won":true,"note":"3/18 前到 407 找我們"""")
        waitTag("exp-won")
        assertTrue("3/18 前到 407 找我們" in words() && "參加者編號 12" in words())
        assertTrue("你的專注時間等於 720 鑽石，換成 2 張抽獎券" in words())
        assertTrue("two groups only", "C 組" !in words() && "損失規避" !in words() && "兩組差在哪裡" in words())
        rule.onNodeWithTag("exp-not-won").assertDoesNotExist()
    }

    @Test
    fun afterTheDeadlineEveryoneSeesTheExplanationWhateverIsMissing() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        fun alarms() = shadowOf(app.getSystemService(android.app.AlarmManager::class.java)).scheduledAlarms.map { shadowOf(it.operation).savedIntent.action }
        server.group = "B"
        join()
        until { Reminders.ACTION_STUDY_END in alarms() }
        // In the middle of the two weeks, during a session: the session may finish first.
        start()
        server.debrief = """{"group":"B","groups":"ABC","gems":200,"tickets":0,"drawn":true,"won":false,"note":null}"""
        until { rule.runOnUiThread { vm.expSync() }; vm.exp.state.debrief != null }
        rule.onNodeWithTag("btn-abandon").assertExists()
        finish()
        rate(4)
        waitTag("exp-told")
        rule.onNodeWithTag("tab-bar").assertDoesNotExist()
        waitTag("exp-no-tickets")
        assertTrue(Reminders.ACTION_STUDY_END !in alarms()) // nobody is asked for the questionnaire any more
        // With the last questionnaire still open it goes away as well.
        server.debrief = null
        server.ended = true
        until { rule.runOnUiThread { vm.expSync() }; vm.exp.survey == ExpSurveyKind.POST }
        waitTag("exp-survey")
        server.debrief = """{"group":"B","groups":"ABC","gems":200,"tickets":0,"drawn":false,"won":false,"note":null}"""
        until { rule.runOnUiThread { vm.expSync() }; vm.exp.survey == null }
        waitTag("exp-told")
        waitTag("exp-told-later")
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
        // Whoever left still learns what it was about in the end.
        server.debrief = """{"group":"C","groups":"ABC","gems":0,"tickets":0,"drawn":true,"won":false}"""
        until { rule.runOnUiThread { vm.expSync() }; vm.exp.state.debrief != null }
        waitTag("exp-told")
        assertTrue("C 組・每天扣鑽石（你在這一組）" in words() && "你沒有抽獎券" in words() && "這次沒有抽中" !in words())
    }
}
