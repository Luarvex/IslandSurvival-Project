package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.FriendErrors
import com.islandsurvival.app.domain.LeaderRow
import com.islandsurvival.app.domain.NameFilter
import com.islandsurvival.app.domain.ReportReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Reports, blocks and the name filter (docs/supabase/moderation.sql). */
@RunWith(RobolectricTestRunner::class)
class ModerationTest {
    @Test
    fun `the filter catches bad names, also spaced out, and lets innocent ones through`() {
        assertFalse(NameFilter.isClean("靠北島"))
        assertFalse(NameFilter.isClean("F.u.c.k island"))
        assertFalse(NameFilter.isClean("幹 你 娘"))
        assertTrue(NameFilter.isClean("能幹的島"))
        assertTrue(NameFilter.isClean("幹部島"))
        assertTrue(NameFilter.isClean("椰子島"))
    }

    @Test
    fun `the client list matches the server list`() {
        val sql = java.io.File("../docs/supabase/moderation.sql").takeIf { it.exists() }
            ?: java.io.File("docs/supabase/moderation.sql")
        val server = Regex("\\('([^']+)'\\)").findAll(sql.readText().substringAfter("insert into public.banned_words").substringBefore("on conflict"))
            .map { it.groupValues[1] }.toSet()
        assertTrue(server.size > 20)
        server.forEach { assertFalse("server word $it should be caught by the app", NameFilter.isClean("島${it}島")) }
    }

    @Test
    fun `blocked players are left off the board, never yourself`() {
        val rows = listOf(
            LeaderRow(1, "鮑伯", "bob", null, 9, 0, false),
            LeaderRow(2, "小卡", null, null, 8, 0, false),
            LeaderRow(3, "我", "me_1", null, 7, 0, true),
        )
        assertEquals(listOf(2, 3), NameFilter.visible(rows, setOf("bob", "me_1")).map { it.place })
        assertEquals(rows, NameFilter.visible(rows, emptySet()))
    }

    @Test
    fun `server replies read into app data`() {
        val blocked = CloudClient.parseBlocked("""[{"username":"bob","name":"鮑伯","blocked_at":"2026-11-11T00:00:00Z"},{"username":null}]""")
        assertEquals(listOf("bob" to "鮑伯"), blocked.map { it.username to it.name })
        val reports = CloudClient.parseReports(
            """[{"username":"dee","name":"Dee","island_name":"大便島","reports":2,"reasons":["island","name","nope"],"last_at":"x"}]""",
        )
        assertEquals(1, reports.size)
        assertEquals(2, reports[0].reports)
        assertEquals(listOf(ReportReason.ISLAND, ReportReason.NAME), reports[0].reasons)
        assertEquals(emptyList<Any>(), CloudClient.parseReports("not json"))
    }

    @Test
    fun `errors read well, and a blocked gift is still the gift message`() {
        assertEquals("無法和這個玩家成為好友", FriendErrors.message("blocked"))
        assertEquals("這個帳號暫時不能送免費禮物", FriendErrors.message("gift_blocked"))
        assertEquals("今天檢舉太多次了，明天再試", FriendErrors.message("too_many_reports"))
    }
}
