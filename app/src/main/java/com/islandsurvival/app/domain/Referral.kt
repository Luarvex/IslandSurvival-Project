package com.islandsurvival.app.domain

/**
 * 推薦碼: each account sets its own code; a new Google account can enter one code, only when it
 * is created (the first sign-in). Each account counts once. The one who shared it earns
 * [FIRST_REWARD] diamonds at [FIRST_COUNT] sign-ups, then [EACH_AFTER] for each one after, with no
 * limit. The server (docs/supabase/referral.sql) counts and remembers what was handed out.
 */
object ReferralRules {
    const val FIRST_COUNT = 2
    const val FIRST_REWARD = 100
    const val EACH_AFTER = 75
    val CODE_HINT: String get() = tr("4～16 個英文小寫、數字或底線", "4–16 lowercase letters, digits or underscores")
    private val CODE = Regex("^[a-z0-9_]{4,16}$")

    fun cleanCode(raw: String): String? = raw.trim().lowercase().takeIf { CODE.matches(it) }

    /** Diamonds earned for [signUps] accounts made with your code. */
    fun earned(signUps: Int): Int = if (signUps >= FIRST_COUNT) FIRST_REWARD + (signUps - FIRST_COUNT) * EACH_AFTER else 0

    /** One line on what the next sign-up brings. */
    fun nextStep(signUps: Int): String = when {
        signUps < FIRST_COUNT -> tr("再推薦 ${FIRST_COUNT - signUps} 人註冊，就能拿 $FIRST_REWARD 鑽石", "Invite ${FIRST_COUNT - signUps} more people to sign up and get $FIRST_REWARD diamonds")
        else -> tr("每多推薦 1 人註冊，再拿 $EACH_AFTER 鑽石", "Every extra person who signs up gives $EACH_AFTER more diamonds")
    }

    fun message(error: String?): String? {
        val e = error.orEmpty().lowercase()
        return when {
            "code_taken" in e -> tr("這個推薦碼已經有人用了", "That referral code is taken")
            "invalid_code" in e -> tr("推薦碼要是 $CODE_HINT", "A referral code is $CODE_HINT")
            "no_such_code" in e -> tr("找不到這個邀請碼", "That invite code doesn’t exist")
            "own_code" in e -> tr("不能填自己的推薦碼", "You can’t use your own referral code")
            "already_redeemed" in e -> tr("這個帳號已經填過邀請碼了", "This account already used an invite code")
            "too_late" in e -> tr("邀請碼只能在第一次登入、建立帳號時填寫", "Invite codes can only be entered when the account is first created")
            else -> null
        }
    }
}

/** What the server says about your code. */
data class ReferralStatus(val code: String?, val count: Int, val earned: Int, val claimed: Int, val redeemed: Boolean)
