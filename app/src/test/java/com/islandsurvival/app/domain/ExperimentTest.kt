package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class) // org.json
class ExperimentTest {
    private fun state(group: String?, test: Boolean = false, withdrawn: Boolean = false) = ExpState.parse(
        """{"joined":true,"no":7,"test":$test,"withdrawn":$withdrawn,"group":${group?.let { "\"$it\"" }},"start_ms":1000}""",
    )

    @Test
    fun `the clock starts with the questionnaire and everyone starts on the plain timer`() {
        val s = state("C")
        val hour = 3_600_000L
        // 1970-01-01 08:00:01 in Taiwan: day 1. Day 8 and day 22 begin at midnight there.
        val week2 = (7 * 24 - 8) * hour
        val end = (21 * 24 - 8) * hour
        assertEquals(ExpPhase.BASELINE, s.phase(1000))
        assertEquals(ExpUi.A, s.ui(week2 - 1))
        assertEquals(ExpPhase.TREATMENT, s.phase(week2))
        assertEquals(ExpUi.C, s.ui(week2))
        assertEquals(ExpPhase.TREATMENT, s.phase(end - 1))
        assertEquals(ExpPhase.ENDED, s.phase(end))
        assertEquals(end, s.endMs)
        assertEquals(ExpUi.A, state(null).ui(week2)) // not told its group yet
        // The notification: at the end, then daily, seven in all.
        assertEquals(end, Exp.remindAt(end, 5000))
        assertEquals(end + 24 * hour, Exp.remindAt(end, end))
        assertEquals(end + 6 * 24 * hour, Exp.remindAt(end, end + 5 * 24 * hour + 1))
        assertNull(Exp.remindAt(end, end + 6 * 24 * hour))
        assertEquals(ExpPhase.TREATMENT, state("B", test = true).phase(0))
        assertEquals(ExpPhase.WITHDRAWN, state("B", withdrawn = true).phase(2500))
        assertEquals(ExpPhase.NOT_JOINED, ExpState.parse(null).phase(0))
        assertEquals(ExpPhase.WAITING, ExpState.parse("""{"joined":true,"no":1,"start_ms":null}""").phase(5_000))
    }

    @Test
    fun `the researchers' code gives any group at once`() {
        for (g in ExpUi.entries) {
            val s = ExpState.parse(ExpState.free(g))
            assertTrue(s.free)
            assertEquals(g, s.ui(0))
        }
        assertFalse(state("B", test = true).free)
    }

    @Test
    fun `the questionnaires skip the coin questions, and none goes alone`() {
        val ids = (ExpSurvey.pre + ExpSurvey.post).flatMap { it.questions }
        assertEquals(6, ids.groupBy { it.id }.count { it.value.size == 2 }) // the same six before and after
        fun a(coins: String) = org.json.JSONObject().put("coins", coins).put("coin_lost", 3).put("comment", " ").put("f1", 2)
        assertEquals(6, ExpSurvey.post.count { it.shown(a("有")) })
        assertEquals(5, ExpSurvey.post.count { it.shown(a("沒有")) })
        // The page that shows both rules is the last, for every group, and the way back is closed.
        assertEquals(listOf(ExpSurvey.post.last()), (ExpSurvey.pre + ExpSurvey.post).filter { it.noBack })
        assertEquals("rule_pick", ExpSurvey.post.last().questions.first().id)
        assertTrue(ExpSurvey.final(ExpSurveyKind.POST, a("有")).has("coin_lost"))
        val no = ExpSurvey.final(ExpSurveyKind.POST, a("沒有"))
        assertFalse(no.has("coin_lost") || no.has("comment"))
        val q = ExpSurvey.pre[1].questions.last()
        val o = org.json.JSONObject().put(q.id, q.toggled(org.json.JSONObject(), q.options[0]))
        o.put(q.id, q.toggled(o, q.options[1]))
        assertEquals(2, o.getJSONArray(q.id).length())
        o.put(q.id, q.toggled(o, q.alone!!))
        assertEquals("[\"都沒有用過\"]", o.getJSONArray(q.id).toString())
        o.put(q.id, q.toggled(o, q.options[2]))
        assertEquals(1, o.getJSONArray(q.id).length())
        val say = ExpSurvey.post[3].questions[0]
        assertEquals(say.optionsFor(1)[0], say.optionsFor(2)[1])
    }

    @Test
    fun `the vault and its questions speak of diamonds only`() {
        val said = listOf(ExpUi.B, ExpUi.C).flatMap { ui ->
            listOf(vault(ui, 1), vault(ui, 3, 45, 80), vault(ui, 15)).flatMap { v ->
                listOfNotNull(ExpText.intro(v), ExpText.rule(ui), ExpText.common, ExpText.tonight(v), ExpText.last(v), ExpText.before(ui, 25, 200), ExpText.running(ui, 200), ExpText.giveUp(ui, 200), ExpText.result(ui, 200), ExpText.result(ui, null), ExpText.result(ui, 0))
            }
        }
        val asked = ExpSurvey.post.flatMap { it.questions }.filter { it.id.startsWith("coin") }.map { it.text.toString() }
        assertEquals(4, asked.size)
        asked.forEach { assertTrue(it, "鑽石" in it) }
        (said + asked).forEach { assertFalse(it, "金幣" in it || "建材" in it) }
        assertTrue(said.count { "鑽石" in it } > 40)
        assertTrue("實驗結束時會有用處" in ExpText.common)
        (said + asked).forEach { assertFalse(it, "抽獎" in it || "獎品" in it) } // only told afterwards
    }

    @Test
    fun `days turn at midnight in Taiwan`() {
        val noon = java.time.Instant.parse("2027-02-19T12:00:00+08:00").toEpochMilli()
        assertEquals(java.time.LocalDate.of(2027, 2, 19).toEpochDay(), Exp.day(noon))
        assertEquals(java.time.Instant.parse("2027-02-26T00:00:00+08:00").toEpochMilli(), Exp.treatMs(noon))
        assertEquals(java.time.Instant.parse("2027-03-12T00:00:00+08:00").toEpochMilli(), Exp.endMs(noon))
        val late = java.time.Instant.parse("2027-02-19T23:59:59.999+08:00").toEpochMilli()
        assertEquals(Exp.day(late) + 1, Exp.day(late + 1))
        assertEquals(Exp.treatMs(noon), Exp.treatMs(late))
    }

    private fun vault(ui: ExpUi, day: Int, vararg minutes: Int) = ExpVault(ui, 100, 100L + day - 1, minutes.withIndex().associate { 100L + it.index to it.value })

    @Test
    fun `the same minutes leave B and C with the same coins`() {
        assertEquals(10_080, Exp.VAULT_TOTAL)
        val rnd = java.util.Random(67)
        repeat(300) {
            val m = IntArray(14) { rnd.nextInt(160) }
            val b = vault(ExpUi.B, 15, *m)
            val c = vault(ExpUi.C, 15, *m)
            assertTrue(b.over && c.over)
            assertEquals(b.diamonds, c.diamonds)
            for (d in 1..14) assertEquals(vault(ExpUi.B, d, *m).gain(25), vault(ExpUi.C, d, *m).gain(25))
        }
        assertEquals(0, vault(ExpUi.C, 15).diamonds)
        assertEquals(10_080, vault(ExpUi.B, 15, *IntArray(14) { 90 }).diamonds)
        assertEquals(10_080, vault(ExpUi.C, 40, *IntArray(14) { 300 }).diamonds)
    }

    @Test
    fun `B gains and C loses at midnight, less with every minute`() {
        val b = vault(ExpUi.B, 2, 45, 80)
        val c = vault(ExpUi.C, 2, 45, 80)
        assertEquals(360, b.diamonds); assertEquals(360, b.last); assertEquals(640, b.tonight)
        assertEquals(9_720, c.diamonds); assertEquals(360, c.last); assertEquals(80, c.tonight)
        assertEquals(80, c.gain(25)) // only ten minutes are left today
        assertEquals(0, vault(ExpUi.C, 1, 90).gain(25))
        assertEquals(0, vault(ExpUi.C, 1, 90).tonight)
        assertNull(vault(ExpUi.C, 1).last)
        assertEquals(10_080, vault(ExpUi.C, 1).diamonds); assertEquals(720, vault(ExpUi.C, 1).tonight)
        // What a session already counted changed: 45 of the 45, then 45 of the 80 minutes.
        assertEquals(360, c.gained(45, 100)); assertEquals(360, c.gained(45, 101))
        assertEquals(80, vault(ExpUi.B, 1, 105).gained(25, 100))
        assertEquals(0, c.gain(25, 99)); assertEquals(0, c.gain(25, 114)) // outside the two weeks
    }

    private fun settle(status: FocusStatus, ui: ExpUi): SettlementResult {
        val s = FocusSession(1, 25, status, 0, 0, 1, endWallMs = 1_500_000, activeMsAtEnd = if (status == FocusStatus.COMPLETED) 1_500_000 else 600_000)
        return ExpSettlement.compute(s, listOf(Violation("a", 0, 60_000, Confidence.HIGH)), true, PlayerState.new(0), LocalDate.of(2027, 3, 1), 1_500_000, ui)
    }

    @Test
    fun `B and C pay the same, exactly what was promised, and giving up costs nothing more`() {
        val start = PlayerState.new(0)
        for (st in listOf(FocusStatus.COMPLETED, FocusStatus.ABANDONED, FocusStatus.EMERGENCY)) {
            assertEquals(settle(st, ExpUi.B), settle(st, ExpUi.C))
        }
        val done = settle(FocusStatus.COMPLETED, ExpUi.B)
        assertEquals(50, done.coins)
        assertEquals(start.coins + 50, done.newPlayer.coins)
        assertEquals(24, done.effectiveMinutes)
        val quit = settle(FocusStatus.ABANDONED, ExpUi.C)
        assertEquals(start.coins, quit.newPlayer.coins)
        assertEquals(start.hp, quit.newPlayer.hp)
        assertEquals(0, settle(FocusStatus.COMPLETED, ExpUi.A).coins)
    }

    @Test
    fun `the plain timer has no framing words and records survive a round trip`() {
        assertNull(ExpText.before(ExpUi.A, 25, 200)); assertNull(ExpText.running(ExpUi.A, 200)); assertNull(ExpText.giveUp(ExpUi.A, 200)); assertNull(ExpText.result(ExpUi.A, 200)); assertNull(ExpText.result(ExpUi.A, null))
        val r = ExpRecord(1, null, 25, 600, "ABANDONED", 3, 2, 1, true, 1, null, ExpUi.C, "1.0.92", true, false)
        assertEquals(listOf(r, r.copy(startMs = 2, endMs = 9, rating = 4)), ExpRecord.list(ExpRecord.encode(listOf(r, r.copy(startMs = 2, endMs = 9, rating = 4)))))
        // Kept by 1.0.91, before these were recorded.
        val old = r.json().apply { remove("usage"); remove("guard") }
        assertEquals(r.copy(usageOk = null, guardOk = null), ExpRecord.parse(old))
    }

    @Test
    fun `only the study's functions are called`() {
        assertTrue(Exp.mayCall("/rest/v1/rpc/exp_log"))
        assertFalse(Exp.mayCall("/rest/v1/saves"))
        assertFalse(Exp.mayCall("/rest/v1/rpc/delete_account"))
        assertFalse(Exp.mayCall("/auth/v1/token"))
    }
}
