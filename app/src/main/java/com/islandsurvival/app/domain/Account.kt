package com.islandsurvival.app.domain

/**
 * Accounts (Supabase): Google sign-in only (0.49.0). Each account sets a 玩家 ID once, which
 * friends search for. Playing never needs an account; it only adds the cloud save.
 */
object AccountRules {
    /** Addresses of the username + password accounts from before 0.49.0 (shown as their username). */
    const val EMAIL_DOMAIN = "users.islandsurvival.app"
    const val LEGACY_EMAIL_DOMAIN = "users.islandrebirth.app"
    val USERNAME_HINT: String get() = tr(
        "3～20 個英文小寫、數字、底線或點（點不能在頭尾，也不能連續）",
        "3–20 lowercase letters, digits, underscores or dots (no dot at either end, no two dots in a row)",
    )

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
            "username_taken" in e -> tr("這個玩家 ID 已經有人用了", "That player ID is taken")
            "username_set" in e -> tr("玩家 ID 設定後就不能更改", "A player ID can’t be changed once set")
            "invalid_username" in e -> tr("玩家 ID 要是 $USERNAME_HINT", "A player ID is $USERNAME_HINT")
            "provider_disabled" in e || "provider is not enabled" in e -> tr("這種登入方式還沒在伺服器開啟", "This sign-in method isn’t enabled on the server")
            "row-level security" in e || "permission denied" in e -> tr("沒有權限做這件事", "You’re not allowed to do that")
            "over_request_rate_limit" in e || "rate limit" in e -> tr("嘗試太多次了，等一下再試", "Too many tries. Wait a moment and try again")
            "save_conflict" in e -> tr("雲端有另一支手機存的島", "The cloud has an island saved from another phone")
            "save_too_large" in e -> tr("存檔太大，上傳不了", "The save is too large to upload")
            "not_signed_in" in e || "jwt expired" in e || "invalid jwt" in e || "session_expired" in e || "refresh_token_not_found" in e -> tr("登入過期了，請重新登入", "Your sign-in expired. Please sign in again")
            "network" in e || "unable to resolve host" in e || "timeout" in e || "failed to connect" in e -> tr("連不上網路，等一下再試", "No connection. Try again in a moment")
            // Keep the code: it is what tells a sign-in problem apart (shown to the player, who can pass it on).
            e.isBlank() -> tr("發生錯誤，請稍後再試", "Something went wrong. Please try again later")
            else -> tr("發生錯誤，請稍後再試（${error.orEmpty().take(80)}）", "Something went wrong. Please try again later (${error.orEmpty().take(80)})")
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
            tr("Google 登入暫時無法使用，請稍後再試（$e）", "Google sign-in isn't available right now. Please try again later ($e)")
        e.startsWith("google:") && "no_credential" in e ->
            tr("找不到可以用的 Google 帳號，請先在手機上登入 Google 帳號", "No usable Google account. Sign in to a Google account on the phone first")
        e.startsWith("google:") ->
            tr("Google 登入失敗（${e.removePrefix("google:").trim().take(80)}）", "Google sign-in failed (${e.removePrefix("google:").trim().take(80)})")
        "audience" in e || "invalid client" in e ->
            tr("Google 登入暫時無法使用，請稍後再試（client）", "Google sign-in isn't available right now. Please try again later (client)")
        "nonce" in e -> tr("Google 登入驗證失敗，請再試一次", "Google sign-in check failed. Please try again")
        else -> null
    }
}

/** What a cloud save looks like from the phone. */
data class CloudSave(
    val revision: Long,
    val level: Int,
    val islandName: String?,
    val updatedAt: String,
    val data: String,
    /** The phone that wrote it (CloudStore.deviceId); null for saves from before it was sent. */
    val deviceId: String? = null,
)

/** After signing in: what to do with the island on this phone and the one in the cloud. */
enum class FirstSync {
    /** Nothing in the cloud yet: upload this island. */
    UPLOAD,
    /** The account already has an island: ask whether to use it or this phone's. */
    ASK,
    /**
     * This phone's island belongs to another account, and this account has none yet: it starts
     * on a new island. Another account's island never goes into this one.
     */
    NEW_ISLAND,
    /**
     * Load this account's own island: the one here belongs to another account, or is brand new
     * with nothing to lose.
     */
    LOAD_CLOUD,
    /** This phone already follows the cloud save. */
    NOTHING,
}

object SyncRules {
    /** The device id on a cloud save an admin put back (管理後台 → 存檔回復; admin_restore_save). */
    const val ADMIN_RESTORE = "admin-restore"

    /**
     * 1.0.12: the cloud's newest save ([cloudRevision], written by [cloudDevice]) is one an admin
     * wrote (回復 or 手動調整) that this phone ([syncedRevision]) hasn't taken yet.
     */
    fun adminSaveWaiting(cloudRevision: Long, cloudDevice: String?, syncedRevision: Long): Boolean =
        cloudDevice == ADMIN_RESTORE && cloudRevision != syncedRevision

    /**
     * [localRevision]: the cloud revision this phone last synced (0 = never), [cloud]: the cloud
     * save or null. The player always chooses when the account already has a different island.
     * [islandOwner]: the account this phone's island belongs to (null: never signed in with it);
     * [me]: the account now signed in. [localFresh]: the island here is brand new (no XP yet, e.g.
     * right after signing out cleared the phone), so there is nothing to choose: the account's
     * island is loaded rather than offering to overwrite it with an empty one.
     */
    fun afterSignIn(
        localRevision: Long,
        cloud: CloudSave?,
        islandOwner: String? = null,
        me: String? = null,
        localFresh: Boolean = false,
        thisDevice: String? = null,
    ): FirstSync {
        val foreign = foreign(islandOwner, me)
        return when {
            foreign -> if (cloud == null) FirstSync.NEW_ISLAND else FirstSync.LOAD_CLOUD
            cloud == null -> FirstSync.UPLOAD
            localRevision == cloud.revision -> FirstSync.NOTHING
            localFresh -> FirstSync.LOAD_CLOUD
            // 0.80.11: this account's island, and the cloud's newest save came from this very phone
            // (an upload whose answer never arrived): this phone's island carries on from it.
            me != null && islandOwner == me && ownSave(cloud.deviceId, thisDevice) -> FirstSync.UPLOAD
            else -> FirstSync.ASK
        }
    }

    /**
     * The cloud's newest save was written by this phone ([thisDevice]), so a "save_conflict" is
     * not two phones disagreeing: the island here simply carries on from it. Happens when an
     * upload reached the server but its answer was lost, or two uploads from this phone crossed.
     */
    fun ownSave(cloudDevice: String?, thisDevice: String?): Boolean =
        cloudDevice != null && thisDevice != null && cloudDevice == thisDevice

    /**
     * The island on this phone belongs to another account than the one signed in ([me]), so it
     * must never be uploaded to [me]'s account.
     */
    fun foreign(islandOwner: String?, me: String?): Boolean = islandOwner != null && me != null && islandOwner != me
}
