package com.islandsurvival.app.domain

import com.islandsurvival.app.platform.CloudClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SurveyTest {
    private val json = """[{"id":7,"title":"滿意度","intro":"一分鐘","ends_at":"2027-01-10T00:00:00+00:00","reward":{"coins":300,"diamonds":10},
        "questions":[{"kind":"stars","q":"滿意嗎","required":true},{"kind":"single","q":"最常","options":["早","晚"]},
        {"kind":"multi","q":"喜歡","options":["a","b","c"],"required":true},{"kind":"text","q":"建議"}]},
        {"id":8,"title":"新題型","ends_at":"2027-01-10T00:00:00+00:00","questions":[{"kind":"slider","q":"?"}]}]"""

    @Test
    fun `parses surveys and skips ones with a question kind this version lacks`() {
        val all = CloudClient.parseSurveys(json)
        assertEquals(listOf(7L), all.map { it.id })
        val s = all.single()
        assertEquals(listOf(SurveyKind.STARS, SurveyKind.SINGLE, SurveyKind.MULTI, SurveyKind.TEXT), s.questions.map { it.kind })
        assertEquals(listOf("a", "b", "c"), s.questions[2].options)
        assertEquals(300, s.reward!!.coins)
        assertTrue(CloudClient.parseSurveys("oops").isEmpty())
    }

    @Test
    fun `required questions and the answers sent`() {
        val s = CloudClient.parseSurveys(json).single()
        assertEquals(listOf(0, 2), SurveyRules.missing(s, emptyMap()))
        val answers = mapOf(0 to SurveyAnswer.Stars(4), 2 to SurveyAnswer.Many(setOf(2, 0)), 3 to SurveyAnswer.Words("  好玩 \"讚\"  "))
        assertEquals(emptyList<Int>(), SurveyRules.missing(s, answers))
        assertEquals("""[4,null,[0,2],"好玩 \"讚\""]""", SurveyRules.toJson(s, answers))
        assertEquals(listOf(2), SurveyRules.missing(s, answers + (2 to SurveyAnswer.Many(emptySet()))))
        assertEquals("[null,1,null,null]", SurveyRules.toJson(s, mapOf(1 to SurveyAnswer.One(1), 3 to SurveyAnswer.Words("   "))))
        assertNull(s.questions[0].options.firstOrNull())
    }
}
