package com.islandsurvival.app.platform

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.util.UUID

/**
 * "Sign in with Google" through Android's Credential Manager: the system sheet picks the Google
 * account, we get an ID token and hand it to Supabase. [context] must be an Activity.
 */
object GoogleSignIn {
    /**
     * The account sheet can't sign in here (no Play services, no Google account on the phone, or
     * this build's signing key not registered); the browser still can (BrowserAuth), so the one
     * Google button falls back to it.
     */
    const val UNAVAILABLE = "google_unavailable"

    /**
     * Whether Google Play services is installed and enabled. Without it (Huawei and some other
     * phones) sign-in goes straight to the browser. Needs the <queries> entry in the manifest.
     */
    fun servicesAvailable(context: Context): Boolean = runCatching {
        context.packageManager.getApplicationInfo("com.google.android.gms", 0).enabled
    }.getOrDefault(false)

    /** Opens [url] in the phone's default browser; false when nothing can open it. */
    fun openInBrowser(context: Context, url: String): Boolean = runCatching {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addCategory(android.content.Intent.CATEGORY_BROWSABLE)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.isSuccess

    /** The ID token and the raw nonce (Google gets its SHA-256), or null when the player cancelled. */
    suspend fun idToken(context: Context): Pair<String, String>? {
        val nonce = UUID.randomUUID().toString()
        val hashed = MessageDigest.getInstance("SHA-256").digest(nonce.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val option = GetSignInWithGoogleOption.Builder(CloudConfig.googleClientId)
            .setNonce(hashed)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val result = try {
            CredentialManager.create(context).getCredential(context, request)
        } catch (_: GetCredentialCancellationException) {
            return null
        } catch (e: androidx.credentials.exceptions.GetCredentialProviderConfigurationException) {
            // No Google Play services (or too old) to show the account sheet: use the browser.
            throw CloudException(UNAVAILABLE, e)
        } catch (e: androidx.credentials.exceptions.GetCredentialUnsupportedException) {
            throw CloudException(UNAVAILABLE, e)
        } catch (e: androidx.credentials.exceptions.NoCredentialException) {
            // No Google account on the phone, or this build's key isn't registered in Google Cloud:
            // the browser signs in either way (it needs neither).
            throw CloudException(UNAVAILABLE, e)
        } catch (e: GetCredentialException) {
            val text = "${e.type} ${e.message}"
            if ("28444" in text || "developer console" in text.lowercase()) throw CloudException(UNAVAILABLE, e)
            throw CloudException("google: $text", e)
        }
        val credential = result.credential
        if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return GoogleIdTokenCredential.createFrom(credential.data).idToken to nonce
        }
        throw CloudException("google: unexpected credential ${credential.type}")
    }
}
