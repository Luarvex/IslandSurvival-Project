package com.islandsurvival.app.domain

import com.islandsurvival.app.domain.UsageEventType.BACKGROUND
import com.islandsurvival.app.domain.UsageEventType.FOREGROUND
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViolationJudgeTest {
    private val ig = "com.instagram.android"
    private val yt = "com.google.android.youtube"
    private val blocked = setOf(ig, yt)
    private val start = 1_000_000L
    private val end = start + 15 * 60_000L
    private val sec = 1_000L

    private fun fg(pkg: String, t: Long) = UsageSample(pkg, FOREGROUND, t)
    private fun bg(pkg: String, t: Long) = UsageSample(pkg, BACKGROUND, t)

    @Test
    fun `short foreground inside grace period is ignored`() {
        val v = ViolationJudge.judge(listOf(fg(ig, start + 10 * sec), bg(ig, start + 15 * sec)), blocked, start, end)
        assertTrue(v.isEmpty())
    }

    @Test
    fun `long foreground is a high confidence violation`() {
        val v = ViolationJudge.judge(listOf(fg(ig, start + 10 * sec), bg(ig, start + 70 * sec)), blocked, start, end)
        assertEquals(listOf(Violation(ig, start + 10 * sec, start + 70 * sec, Confidence.HIGH)), v)
    }

    @Test
    fun `apps not on the blacklist are ignored`() {
        val v = ViolationJudge.judge(listOf(fg("com.other", start), bg("com.other", start + 99 * sec)), blocked, start, end)
        assertTrue(v.isEmpty())
    }

    @Test
    fun `activity switches inside one app are merged`() {
        val v = ViolationJudge.judge(
            listOf(
                fg(ig, start + 10 * sec), bg(ig, start + 14 * sec),
                fg(ig, start + 15 * sec), bg(ig, start + 20 * sec),
            ),
            blocked, start, end,
        )
        assertEquals(1, v.size)
        assertEquals(10 * sec, v[0].durationMs)
    }

    @Test
    fun `duplicate events are not counted twice`() {
        val events = listOf(fg(ig, start + 10 * sec), bg(ig, start + 70 * sec))
        val v = ViolationJudge.judge(events + events, blocked, start, end)
        assertEquals(1, v.size)
    }

    @Test
    fun `missing background event yields low confidence clipped to window`() {
        val v = ViolationJudge.judge(listOf(fg(yt, end - 60 * sec)), blocked, start, end)
        assertEquals(listOf(Violation(yt, end - 60 * sec, end, Confidence.LOW)), v)
    }

    @Test
    fun `usage after the session end is clipped`() {
        val v = ViolationJudge.judge(listOf(fg(yt, end - 30 * sec), bg(yt, end + 600 * sec)), blocked, start, end)
        assertEquals(30 * sec, v.single().durationMs)
        assertEquals(Confidence.HIGH, v.single().confidence)
    }

    @Test
    fun `usage during a pause is not a violation`() {
        val pause = PauseInterval(start + 60 * sec, start + 180 * sec)
        val v = ViolationJudge.judge(
            listOf(fg(ig, start + 50 * sec), bg(ig, start + 200 * sec)),
            blocked, start, end, listOf(pause),
        )
        // 10s before the pause and 20s after it remain.
        assertEquals(listOf(10 * sec, 20 * sec), v.map { it.durationMs })
    }

    @Test
    fun `empty blacklist means no violations`() {
        val v = ViolationJudge.judge(listOf(fg(ig, start), bg(ig, end)), emptySet(), start, end)
        assertTrue(v.isEmpty())
    }
}

class AppealRulesTest {
    @org.junit.Test
    fun `appeals return the violation's hp, rarely`() {
        org.junit.Assert.assertEquals(10, AppealRules.refund(1, 20, 50))
        org.junit.Assert.assertEquals(20, AppealRules.refund(2, 20, 50))
        org.junit.Assert.assertEquals(5, AppealRules.refund(2, 45, 50)) // never above max HP
        org.junit.Assert.assertTrue(AppealRules.canAppeal(1))
        org.junit.Assert.assertFalse(AppealRules.canAppeal(2))
        org.junit.Assert.assertEquals(AppealRules.Reason.URGENT, AppealRules.reasonOf(AppealRules.details(AppealRules.Reason.URGENT)))
        org.junit.Assert.assertNull(AppealRules.reasonOf(null))
        org.junit.Assert.assertNull(AppealRules.reasonOf("other"))
    }
}
