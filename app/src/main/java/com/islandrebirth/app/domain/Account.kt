package com.islandrebirth.app.domain

/**
 * Accounts (Supabase): Google, or a username + password. Supabase's password sign-in needs an
 * email, so a username maps to a fixed address that never receives mail ([emailFor]).
 * Playing never needs an account; it only adds the cloud save.
 */
object AccountRules {
    const val EMAIL_DOMAIN = "users.islandrebirth.app"
    const val MIN_PASSWORD = 6
    private val USERNAME = Regex("^[a-z0-9_]{3,20}$")

    /** Lower-cased, trimmed; null when it isn't 3–20 of a–z, 0–9 and _. */
    fun cleanUsername(raw: String): String? = raw.trim().lowercase().takeIf { USERNAME.matches(it) }

    fun emailFor(username: String): String = "$username@$EMAIL_DOMAIN"

    /** The username behind one of our addresses, or null for a real email (e.g. Google). */
    fun usernameOf(email: String?): String? =
        email?.takeIf { it.endsWith("@$EMAIL_DOMAIN") }?.substringBefore('@')

    fun passwordOk(password: String): Boolean = password.length >= MIN_PASSWORD

    /** What to tell the player for an error from Supabase (its error code or message). */
    fun message(error: String?): String {
        val e = error.orEmpty().lowercase()
        return when {
            "invalid_credentials" in e || "invalid login credentials" in e -> "帳號或密碼不對"
            "user_already_exists" in e || "already registered" in e || "username_taken" in e -> "這個帳號已經有人用了"
            "weak_password" in e || "password should be at least" in e -> "密碼至少要 $MIN_PASSWORD 個字"
            "email_not_confirmed" in e -> "帳號還沒啟用：請到 Supabase 關掉 Confirm email"
            "provider_disabled" in e || "provider is not enabled" in e -> "這種登入方式還沒在伺服器開啟"
            "over_request_rate_limit" in e || "rate limit" in e -> "嘗試太多次了，等一下再試"
            "save_conflict" in e -> "雲端有另一支手機存的島"
            "save_too_large" in e -> "存檔太大，上傳不了"
            "not_signed_in" in e || "jwt expired" in e || "invalid jwt" in e -> "登入過期了，請重新登入"
            "network" in e || "unable to resolve host" in e || "timeout" in e || "failed to connect" in e -> "連不上網路，等一下再試"
            else -> "發生錯誤，請稍後再試"
        }
    }
}

/** What a cloud save looks like from the phone. */
data class CloudSave(val revision: Long, val level: Int, val islandName: String?, val updatedAt: String, val data: String)

/** After signing in: what to do with the island on this phone and the one in the cloud. */
enum class FirstSync {
    /** Nothing in the cloud yet: upload this island. */
    UPLOAD,
    /** A fresh island here, a real one in the cloud: take the cloud one. */
    DOWNLOAD,
    /** Both have progress: ask which one to keep. */
    ASK,
    /** This phone already follows the cloud save. */
    NOTHING,
}

object SyncRules {
    /**
     * [localRevision]: the cloud revision this phone last synced (0 = never), [localFresh]: the
     * island here has no progress yet, [cloud]: the cloud save or null.
     */
    fun afterSignIn(localRevision: Long, localFresh: Boolean, cloud: CloudSave?): FirstSync = when {
        cloud == null -> FirstSync.UPLOAD
        localRevision == cloud.revision -> FirstSync.NOTHING
        localFresh -> FirstSync.DOWNLOAD
        else -> FirstSync.ASK
    }

}
