package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sign-in through the browser for phones without Google Play services. */
class BrowserAuthTest {
    @Test
    fun `verifier and S256 challenge`() {
        val v = BrowserAuth.newVerifier()
        assertEquals(43, v.length)
        assertTrue(v.matches(Regex("[A-Za-z0-9_-]+")))
        assertFalse(v == BrowserAuth.newVerifier())
        // Checked against Python: base64url(sha256(verifier)) without padding.
        assertEquals("yT9M2JwaCxmzJ1fmL-nfRkjtasneMCoiTB-Hkra6zM8", BrowserAuth.challenge("dBjftJeZ4CVP-mJ92K9qrSuLL2wd8xJjdkNNzpyCTiw"))
    }

    @Test
    fun `the authorize page asks Supabase for Google with PKCE and our return link`() {
        val url = BrowserAuth.authorizeUrl("https://abc.supabase.co/", "dBjftJeZ4CVP-mJ92K9qrSuLL2wd8xJjdkNNzpyCTiw")
        assertEquals(
            "https://abc.supabase.co/auth/v1/authorize?provider=google&redirect_to=islandsurvival%3A%2F%2Fauth-callback" +
                "&code_challenge=yT9M2JwaCxmzJ1fmL-nfRkjtasneMCoiTB-Hkra6zM8&code_challenge_method=s256",
            url,
        )
    }

    @Test
    fun `the return link gives a code, an error, or nothing`() {
        assertEquals(BrowserAuth.Callback.Code("abc-123"), BrowserAuth.parse("islandsurvival://auth-callback?code=abc-123"))
        assertEquals(BrowserAuth.Callback.Code("x y"), BrowserAuth.parse("islandsurvival://auth-callback?state=1&code=x%20y#"))
        assertEquals(
            BrowserAuth.Callback.Failed("access_denied", "User cancelled"),
            BrowserAuth.parse("islandsurvival://auth-callback#error=access_denied&error_description=User+cancelled"),
        )
        assertEquals(
            BrowserAuth.Callback.Failed("flow_state_expired", null),
            BrowserAuth.parse("islandsurvival://auth-callback?error=invalid_request&error_code=flow_state_expired"),
        )
        assertEquals(BrowserAuth.Callback.Invalid, BrowserAuth.parse("islandsurvival://auth-callback"))
        assertEquals(BrowserAuth.Callback.Invalid, BrowserAuth.parse("https://evil.example/?code=abc"))
    }

    @Test
    fun `errors read well`() {
        assertEquals("已取消登入", BrowserAuth.message("access_denied", null))
        assertEquals("登入逾時了，請再試一次", BrowserAuth.message("flow_state_expired", null))
        assertTrue(BrowserAuth.message("server_error", "Unable to exchange external code").startsWith("瀏覽器登入失敗（server_error："))
    }
}
