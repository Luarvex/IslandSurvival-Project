package com.islandsurvival.app.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * The certificate this installed copy of the app is signed with, as the SHA-1 Google Cloud asks
 * for when registering an Android OAuth client ("AB:CD:…"). Google sign-in only works when this
 * exact SHA-1 is registered. A copy from Google Play is signed with Play's app signing key, not
 * the key the AAB was uploaded with, so it shows a different SHA-1 from a test APK.
 */
object AppSignature {
    fun sha1(context: Context): String? = runCatching {
        val pm = context.packageManager
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val s = info.signingInfo ?: return null
            if (s.hasMultipleSigners()) s.apkContentsSigners else s.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        val cert = certs?.lastOrNull() ?: return null
        MessageDigest.getInstance("SHA-1").digest(cert.toByteArray()).joinToString(":") { "%02X".format(it) }
    }.getOrNull()
}
