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
        """{"joined":true,"no":7,"test":$test,"withdrawn":$withdrawn,"group":${group?.let { "\"$it\"" }},"baseline_ms":1000,"treatment_ms":2000,"end_ms":3000}""",
    )

    @Test
    fun `phases follow the dates and everyone starts on the plain timer`() {
        val s = state("C")
        assertEquals(ExpPhase.WAITING, s.phase(999))
        assertEquals(ExpPhase.BASELINE, s.phase(1000))
        assertEquals(ExpUi.A, s.ui(1999))
        assertEquals(ExpPhase.TREATMENT, s.phase(2000))
        assertEquals(ExpUi.C, s.ui(2000))
        assertEquals(ExpPhase.ENDED, s.phase(3000))
        assertEquals(ExpUi.A, state(null).ui(2500)) // not told its group yet
        assertEquals(ExpPhase.TREATMENT, state("B", test = true).phase(0))
        assertEquals(ExpPhase.WITHDRAWN, state("B", withdrawn = true).phase(2500))
        assertEquals(ExpPhase.NOT_JOINED, ExpState.parse(null).phase(0))
        val noDates = ExpState.parse("""{"joined":true,"no":1,"baseline_ms":null,"treatment_ms":null,"end_ms":null}""")
        assertEquals(ExpPhase.WAITING, noDates.phase(5_000))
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
