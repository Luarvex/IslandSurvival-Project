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
        val week2 = 1000 + 168 * hour
        val end = 1000 + 672 * hour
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
        assertEquals(5, ExpSurvey.post.count { it.shown(a("有")) })
        assertEquals(4, ExpSurvey.post.count { it.shown(a("沒有")) })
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
        assertNull(ExpText.before(ExpUi.A, 25)); assertNull(ExpText.running(ExpUi.A, 25)); assertNull(ExpText.giveUp(ExpUi.A, 25)); assertNull(ExpText.result(ExpUi.A, 25, true))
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
