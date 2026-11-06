package com.islandsurvival.app.domain

/**
 * Accounts (Supabase): Google, or a username + password. Supabase's password sign-in needs an
 * email, so a username maps to a fixed address that never receives mail ([emailFor]).
 * Playing never needs an account; it only adds the cloud save.
 */
object AccountRules {
    const val EMAIL_DOMAIN = "users.islandsurvival.app"
    /** Accounts made before the 0.36.0 rename use this domain; sign-in tries it second. */
    const val LEGACY_EMAIL_DOMAIN = "users.islandrebirth.app"
    /** New passwords (sign-up, change, reset): at least this long, with a letter and a digit. */
    const val MIN_PASSWORD = 8
    const val USERNAME_HINT = "3～20 個英文小寫、數字、底線或點（點不能在頭尾，也不能連續）"
    const val DISPLAY_NAME_MAX = 20
    const val ANSWER_MIN = 2

    /** 3–20 of a–z, 0–9, _ and dots; a dot never first, last or next to another (c.c_630). */
    private val USERNAME = Regex("^(?=.{3,20}$)[a-z0-9_]+(\\.[a-z0-9_]+)*$")

    /** Lower-cased, trimmed; null when it isn't a valid username ([USERNAME_HINT]). */
    fun cleanUsername(raw: String): String? = raw.trim().lowercase().takeIf { USERNAME.matches(it) }

    /** Questions for resetting a forgotten password (帳號密碼 accounts). */
    val SECURITY_QUESTIONS = listOf(
        "你讀的第一所小學叫什麼？",
        "你第一隻寵物叫什麼名字？",
        "你出生在哪個城市？",
        "你最好的朋友小名是什麼？",
        "你最喜歡的老師姓什麼？",
        "你最喜歡的食物是什麼？",
    )

    /** Answers compare without case or extra spaces (the server does the same before hashing). */
    fun normalizeAnswer(raw: String): String = raw.trim().lowercase().replace(Regex("\\s+"), " ")

    /** Null when [password] can be used as a new password and matches [confirm]; otherwise why not. */
    fun newPasswordProblem(password: String, confirm: String): String? = when {
        password.length < MIN_PASSWORD -> "密碼至少要 $MIN_PASSWORD 個字"
        password.none { it.isLetter() } || password.none { it.isDigit() } -> "密碼要同時有英文字母和數字"
        password != confirm -> "兩次輸入的密碼不一樣"
        else -> null
    }

    /** Everything a 帳號密碼 sign-up needs; null when it can be sent. */
    fun signUpProblem(username: String, displayName: String, password: String, confirm: String, question: String?, answer: String): String? = when {
        cleanUsername(username) == null -> "帳號要是 $USERNAME_HINT"
        displayName.isBlank() -> "請輸入暱稱"
        displayName.trim().length > DISPLAY_NAME_MAX -> "暱稱最多 $DISPLAY_NAME_MAX 個字"
        newPasswordProblem(password, confirm) != null -> newPasswordProblem(password, confirm)
        question == null -> "請選一個安全提問"
        normalizeAnswer(answer).length < ANSWER_MIN -> "安全提問的答案至少 $ANSWER_MIN 個字"
        else -> null
    }

    fun emailFor(username: String): String = "$username@$EMAIL_DOMAIN"

    fun legacyEmailFor(username: String): String = "$username@$LEGACY_EMAIL_DOMAIN"

    /** The username behind one of our addresses, or null for a real email (e.g. Google). */
    fun usernameOf(email: String?): String? =
        email?.takeIf { it.endsWith("@$EMAIL_DOMAIN") || it.endsWith("@$LEGACY_EMAIL_DOMAIN") }?.substringBefore('@')

    /** What to tell the player for an error from Supabase (its error code or message). */
    fun message(error: String?): String {
        ReferralRules.message(error)?.let { return it }
        val e = error.orEmpty().lowercase()
        return when {
            "invalid_credentials" in e || "invalid login credentials" in e -> "帳號或密碼不對"
            "user_already_exists" in e || "already registered" in e || "username_taken" in e -> "這個帳號已經有人用了"
            "same_password" in e -> "新密碼不能和原本的一樣"
            "weak_password" in e || "password should be at least" in e -> "密碼太簡單：至少 $MIN_PASSWORD 個字，要有英文字母和數字"
            "wrong_answer" in e -> "答案不對"
            "answer_too_short" in e -> "答案至少 $ANSWER_MIN 個字"
            "recovery_locked" in e -> "答錯太多次了，請 15 分鐘後再試"
            "no_recovery" in e -> "這個帳號沒有設定安全提問，沒辦法自己重設，請聯絡管理員"
            "no_such_user" in e -> "沒有這個帳號"
            "wrong_current_password" in e -> "目前的密碼不對"
            "email_not_confirmed" in e -> "帳號還沒啟用：請到 Supabase 關掉 Confirm email"
            "provider_disabled" in e || "provider is not enabled" in e -> "這種登入方式還沒在伺服器開啟"
            "row-level security" in e || "permission denied" in e -> "沒有權限做這件事"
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
