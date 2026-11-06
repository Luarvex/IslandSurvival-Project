package com.islandsurvival.app.platform

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.security.MessageDigest

/**
 * A stable, anonymous id for this phone, used only so one phone can't farm 推薦碼 rewards: a
 * SHA-256 of the app-scoped Android ID (it survives reinstalls, differs per app). The raw id
 * never leaves the phone.
 */
object DeviceHash {
    @SuppressLint("HardwareIds")
    fun of(context: Context): String {
        val id = runCatching { Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) }.getOrNull()
            ?: CloudStore(context).deviceId
        return hash("islandsurvival:$id")
    }

    fun hash(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}
