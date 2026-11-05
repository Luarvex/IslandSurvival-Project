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
        val auth = CloudClient.errorCode("""{"code":400,"error_code":"invalid_credentials","msg":"Invalid login credentials"}""", 400)
        assertEquals("invalid_credentials", auth)
        assertEquals("帳號或密碼不對", AccountRules.message(auth))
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
}
