package com.islandsurvival.app.domain

/**
 * Accounts (Supabase): Google sign-in only (0.49.0). Each account sets a 玩家 ID once, which
 * friends search for. Playing never needs an account; it only adds the cloud save.
 */
object AccountRules {
    /** Addresses of the username + password accounts from before 0.49.0 (shown as their username). */
    const val EMAIL_DOMAIN = "users.islandsurvival.app"
    const val LEGACY_EMAIL_DOMAIN = "users.islandrebirth.app"
    const val USERNAME_HINT = "3～20 個英文小寫、數字、底線或點（點不能在頭尾，也不能連續）"

    /** 3–20 of a–z, 0–9, _ and dots; a dot never first, last or next to another (c.c_630). */
    private val USERNAME = Regex("^(?=.{3,20}$)[a-z0-9_]+(\\.[a-z0-9_]+)*$")

    /** Lower-cased, trimmed; null when it isn't a valid 玩家 ID ([USERNAME_HINT]). */
    fun cleanUsername(raw: String): String? = raw.trim().lowercase().takeIf { USERNAME.matches(it) }

    /** The username behind one of the old username addresses, or null for a real email (Google). */
    fun usernameOf(email: String?): String? =
        email?.takeIf { it.endsWith("@$EMAIL_DOMAIN") || it.endsWith("@$LEGACY_EMAIL_DOMAIN") }?.substringBefore('@')

    /** What to tell the player for an error from Supabase (its error code or message). */
    fun message(error: String?): String {
        ReferralRules.message(error)?.let { return it }
        GiftCodeRules.message(error)?.let { return it }
        ModerationErrors.message(error.orEmpty())?.let { return it }
        FeedbackRules.message(error.orEmpty())?.let { return it }
        val e = error.orEmpty().lowercase()
        googleMessage(e)?.let { return it }
        return when {
            "username_taken" in e -> "這個玩家 ID 已經有人用了"
            "username_set" in e -> "玩家 ID 設定後就不能更改"
            "invalid_username" in e -> "玩家 ID 要是 $USERNAME_HINT"
            "provider_disabled" in e || "provider is not enabled" in e -> "這種登入方式還沒在伺服器開啟"
            "row-level security" in e || "permission denied" in e -> "沒有權限做這件事"
            "over_request_rate_limit" in e || "rate limit" in e -> "嘗試太多次了，等一下再試"
            "save_conflict" in e -> "雲端有另一支手機存的島"
            "save_too_large" in e -> "存檔太大，上傳不了"
            "not_signed_in" in e || "jwt expired" in e || "invalid jwt" in e -> "登入過期了，請重新登入"
            "network" in e || "unable to resolve host" in e || "timeout" in e || "failed to connect" in e -> "連不上網路，等一下再試"
            // Keep the code: it is what tells a sign-in problem apart (shown to the player, who can pass it on).
            e.isBlank() -> "發生錯誤，請稍後再試"
            else -> "發生錯誤，請稍後再試（${error.orEmpty().take(80)}）"
        }
    }

    /**
     * Google sign-in problems, by where they happen. On the phone (Credential Manager, "google: …"):
     * no account, or this build's signing key isn't registered as an Android OAuth client in Google
     * Cloud (every key needs one: the test key, an Android Studio release key, Play's app-signing
     * key). At Supabase: the Web client ID isn't in the Google provider's Authorized Client IDs.
     */
    private fun googleMessage(e: String): String? = when {
        "28444" in e || "developer console" in e || "apiexception: 10" in e ->
            "Google 登入設定不符：這個版本的簽章還沒在 Google Cloud 登記（簽章 SHA-1 在「我的 → 設定 → 關於」）（$e）"
        e.startsWith("google:") && "no_credential" in e ->
            "找不到可以用的 Google 帳號。手機上要先登入 Google 帳號；如果已經登入，通常是這個版本的簽章還沒在 Google Cloud 登記（簽章 SHA-1 在「我的 → 設定 → 關於」）"
        e.startsWith("google:") ->
            "Google 登入失敗（${e.removePrefix("google:").trim().take(80)}）"
        "audience" in e || "invalid client" in e ->
            "伺服器的 Google 登入設定不符（Client ID），請檢查 Supabase 的 Google provider"
        "nonce" in e -> "Google 登入驗證失敗（nonce），請再試一次"
        else -> null
    }
}

/** What a cloud save looks like from the phone. */
data class CloudSave(val revision: Long, val level: Int, val islandName: String?, val updatedAt: String, val data: String)

/** After signing in: what to do with the island on this phone and the one in the cloud. */
enum class FirstSync {
    /** Nothing in the cloud yet: upload this island. */
    UPLOAD,
    /** The account already has an island: ask whether to use it or this phone's. */
    ASK,
    /** This phone already follows the cloud save. */
    NOTHING,
}

object SyncRules {
    /**
     * [localRevision]: the cloud revision this phone last synced (0 = never), [cloud]: the cloud
     * save or null. The player always chooses when the account already has a different island.
     */
    fun afterSignIn(localRevision: Long, cloud: CloudSave?): FirstSync = when {
        cloud == null -> FirstSync.UPLOAD
        localRevision == cloud.revision -> FirstSync.NOTHING
        else -> FirstSync.ASK
    }

}
