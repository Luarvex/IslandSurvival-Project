package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.AccountRules
import com.islandsurvival.app.domain.FeedbackKind
import com.islandsurvival.app.domain.FeedbackRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 問題回報、建議回饋 and the admin's crash view (docs/supabase/feedback.sql). */
@RunWith(RobolectricTestRunner::class)
class FeedbackTest {
    @Test
    fun `feedback rows read into app data`() {
        val list = CloudClient.parseFeedback(
            """[
              {"id":7,"kind":"bug","body":"按專注就閃退","username":"bob","name":"鮑伯","app_version":"0.60.13","android":34,
               "device":"Google Pixel 8","crash":"java.lang.IllegalStateException: boom","done":false,"created_at":"2026-11-11T06:40:00.123+00:00"},
              {"id":8,"kind":"idea","body":"更多建築","username":null,"name":null,"app_version":"0.60.13","android":35,
               "device":"Samsung S24","crash":null,"done":true,"created_at":"2026-11-11T07:00:00+00:00"},
              {"id":9,"kind":"nope","body":"x"}
            ]""",
        )
        assertEquals(listOf(7L, 8L), list.map { it.id })
        assertEquals(FeedbackKind.BUG, list[0].kind)
        assertEquals("bob", list[0].username)
        assertTrue(list[0].crash!!.contains("boom"))
        assertNull(list[1].username)
        assertNull(list[1].crash)
        assertTrue(list[1].done)
        assertEquals(emptyList<Any>(), CloudClient.parseFeedback("oops"))
    }

    @Test
    fun `crash groups read into app data`() {
        val list = CloudClient.parseCrashes(
            """[{"signature":"java.lang.IllegalStateException: boom @ com.islandsurvival.app.ui.FocusTab.start","reports":5,"installs":3,
                 "versions":["0.60.12","0.60.13"],"devices":["Google Pixel 8",null],"first_at":"x","last_at":"2026-11-11T05:00:00+00:00",
                 "sample":"trace"}, {"signature":null}]""",
        )
        assertEquals(1, list.size)
        assertEquals(5, list[0].reports)
        assertEquals(3, list[0].installs)
        assertEquals(listOf("0.60.12", "0.60.13"), list[0].versions)
        assertEquals(listOf("Google Pixel 8"), list[0].devices)
    }

    @Test
    fun `rules, messages and times`() {
        assertEquals("請先寫下內容", FeedbackRules.problem("   "))
        assertEquals("最多 ${FeedbackRules.MAX} 字", FeedbackRules.problem("x".repeat(FeedbackRules.MAX + 1)))
        assertNull(FeedbackRules.problem("好"))
        assertEquals("今天送出太多次了，明天再試", AccountRules.message("too_many_feedback"))
        assertEquals("回報功能尚未啟用（伺服器還沒更新）", AccountRules.message("PGRST202 Could not find the function public.send_feedback"))
        assertFalse(AccountRules.message("PGRST202 Could not find the function public.claim_gifts").contains("回報"))
        val taipei = java.time.ZoneId.of("Asia/Taipei")
        assertEquals("2026/11/11 14:40", FeedbackRules.time("2026-11-11T06:40:00.123+00:00", taipei))
        assertEquals("not a time", FeedbackRules.time("not a time", taipei))
    }
}
