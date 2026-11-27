package com.islandsurvival.app.domain

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Google sign-in in the phone's default browser, for phones without Google Play services (or
 * when Google's account sheet can't open): Supabase's own Google login page, then back to the
 * app through [REDIRECT] with a one-time code. PKCE: the code is only worth anything together
 * with the verifier this phone kept, so another app catching the link gets nothing.
 *
 * Supabase must list [REDIRECT] under Authentication → URL Configuration → Redirect URLs.
 */
object BrowserAuth {
    const val SCHEME = "islandsurvival"
    const val HOST = "auth-callback"
    const val REDIRECT = "$SCHEME://$HOST"

    /** A fresh PKCE verifier: 32 random bytes, base64url without padding (43 characters). */
    fun newVerifier(random: SecureRandom = SecureRandom()): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))

    /** S256 challenge: base64url(SHA-256(verifier)) without padding. */
    fun challenge(verifier: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
        )

    /** Supabase's Google login page for [verifier]. */
    fun authorizeUrl(supabaseUrl: String, verifier: String): String {
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        return supabaseUrl.trimEnd('/') + "/auth/v1/authorize" +
            "?provider=google" +
            "&redirect_to=" + enc(REDIRECT) +
            "&code_challenge=" + enc(challenge(verifier)) +
            "&code_challenge_method=s256"
    }

    sealed interface Callback {
        data class Code(val code: String) : Callback
        /** Supabase or Google said no (cancelled, misconfigured, …). */
        data class Failed(val error: String, val description: String?) : Callback
        /** Not our link, or nothing usable in it. */
        data object Invalid : Callback
    }

    /** Reads the link the browser came back with (query or fragment, as Supabase may use either). */
    fun parse(uri: String): Callback {
        if (!uri.startsWith(REDIRECT)) return Callback.Invalid
        val params = (uri.substringAfter('?', "").substringBefore('#') + "&" + uri.substringAfter('#', ""))
            .split('&')
            .filter { '=' in it }
            .associate { p -> p.substringBefore('=') to runCatching { URLDecoder.decode(p.substringAfter('='), "UTF-8") }.getOrDefault("") }
        params["code"]?.takeIf { it.isNotBlank() }?.let { return Callback.Code(it) }
        val error = params["error_code"]?.takeIf { it.isNotBlank() } ?: params["error"]?.takeIf { it.isNotBlank() }
        if (error != null) return Callback.Failed(error, params["error_description"]?.takeIf { it.isNotBlank() })
        return Callback.Invalid
    }

    /** What the player reads when the browser came back with an error. */
    fun message(error: String, description: String?): String = when {
        "access_denied" in error -> tr("已取消登入", "Sign-in cancelled")
        "flow_state" in error || "bad_code_verifier" in error || "expired" in error -> tr("登入逾時了，請再試一次", "Sign-in timed out. Please try again.")
        else -> tr("瀏覽器登入失敗（$error${description?.let { "：${it.take(80)}" } ?: ""}）", "Browser sign-in failed ($error${description?.let { ": ${it.take(80)}" } ?: ""})")
    }
}
