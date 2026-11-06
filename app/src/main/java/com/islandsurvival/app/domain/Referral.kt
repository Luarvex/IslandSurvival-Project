package com.islandsurvival.app.domain

/**
 * 推薦碼: each account sets its own code; a new account can enter one code, only while
 * registering (帳號密碼 sign-up form). The one who shared it earns [FIRST_REWARD] diamonds at
 * [FIRST_COUNT] qualified sign-ups, then [EACH_AFTER] for each one after, up to [MAX_QUALIFIED].
 * A sign-up qualifies once its island reaches Lv [QUALIFY_LEVEL]; each phone counts once, and the
 * owner's own phones never do. The server (docs/supabase/referral.sql) decides and remembers what
 * was handed out.
 */
object ReferralRules {
    const val FIRST_COUNT = 2
    const val FIRST_REWARD = 100
    const val EACH_AFTER = 75
    const val QUALIFY_LEVEL = 5
    const val MAX_QUALIFIED = 20
    const val CODE_HINT = "4～16 個英文小寫、數字或底線"
    private val CODE = Regex("^[a-z0-9_]{4,16}$")

    fun cleanCode(raw: String): String? = raw.trim().lowercase().takeIf { CODE.matches(it) }

    /** Diamonds earned for [signUps] accounts made with your code. */
    fun earned(signUps: Int): Int {
        val n = signUps.coerceAtMost(MAX_QUALIFIED)
        return if (n >= FIRST_COUNT) FIRST_REWARD + (n - FIRST_COUNT) * EACH_AFTER else 0
    }

    /** One line on what the next sign-up brings. */
    fun nextStep(qualified: Int): String = when {
        qualified >= MAX_QUALIFIED -> "推薦獎勵已經領滿了，謝謝你！"
        qualified < FIRST_COUNT -> "再 ${FIRST_COUNT - qualified} 位朋友升到 Lv $QUALIFY_LEVEL，就能拿 $FIRST_REWARD 鑽石"
        else -> "每多 1 位朋友升到 Lv $QUALIFY_LEVEL，再拿 $EACH_AFTER 鑽石"
    }

    fun message(error: String?): String? {
        val e = error.orEmpty().lowercase()
        return when {
            "code_taken" in e -> "這個推薦碼已經有人用了"
            "invalid_code" in e -> "推薦碼要是 $CODE_HINT"
            "no_such_code" in e -> "找不到這個邀請碼"
            "own_code" in e -> "不能填自己的推薦碼"
            "already_redeemed" in e -> "這個帳號已經填過邀請碼了"
            "too_late" in e -> "邀請碼只能在註冊時填寫"
            "own_device" in e -> "不能用推薦人自己的手機填他的邀請碼"
            "device_used" in e -> "這支手機已經用這個邀請碼註冊過了"
            "no_device" in e -> "沒辦法確認這支手機，邀請碼沒有生效"
            else -> null
        }
    }
}

/** What the server says about your code. */
data class ReferralStatus(val code: String?, val count: Int, val qualified: Int, val earned: Int, val claimed: Int, val redeemed: Boolean)
