package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.AccountRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CloudClientTest {
    @Test
    fun `error bodies from auth and the database read as their codes`() {
        // Auth (GoTrue)
        val auth = CloudClient.errorCode("""{"code":429,"error_code":"over_request_rate_limit","msg":"Request rate limit reached"}""", 429)
        assertEquals("over_request_rate_limit", auth)
        assertEquals("嘗試太多次了，等一下再試", AccountRules.message(auth))
        // PostgREST: a RAISE in save_game()
        val db = CloudClient.errorCode("""{"code":"P0001","details":null,"hint":null,"message":"save_conflict"}""", 400)
        assertEquals("save_conflict", db)
        // Not JSON at all
        assertEquals("http_502", CloudClient.errorCode("<html>Bad gateway</html>", 502))
    }

    @Test
    fun `an empty build has the cloud switched off`() {
        // CI builds carry no project settings, so the app must work without them.
        if (CloudConfig.url.isBlank()) assertFalse(CloudConfig.configured)
    }

    @Test
    fun `announcements parse from the server's rows`() {
        val list = CloudClient.parseAnnouncements(
            """[{"id":7,"title":"維護公告","body":"今晚更新","created_at":"2026-11-05T13:00:00+00:00"},{"id":6,"title":"歡迎","body":"hi","created_at":"2026-11-01T00:00:00+00:00"}]""",
        )
        assertEquals(listOf(7L, 6L), list.map { it.id })
        assertEquals("維護公告", list[0].title)
        assertEquals("2026-11-05", list[0].date)
        assertEquals(emptyList<Any>(), CloudClient.parseAnnouncements(null))
        assertEquals(emptyList<Any>(), CloudClient.parseAnnouncements("not json"))
    }
}
