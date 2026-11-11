package com.islandsurvival.app.domain

/**
 * 問題回報 and 建議回饋 sent from the app, and what admins read in the app instead of the
 * Supabase dashboard (docs/supabase/feedback.sql).
 */
enum class FeedbackKind(val wire: String, val label: String, val hint: String) {
    BUG("bug", "問題回報", "發生了什麼？在哪個畫面、做了什麼之後？"),
    IDEA("idea", "建議回饋", "想要什麼功能，或哪裡可以更好？"),
    ;

    companion object {
        fun of(wire: String): FeedbackKind? = entries.firstOrNull { it.wire == wire }
    }
}

data class FeedbackItem(
    val id: Long,
    val kind: FeedbackKind,
    val body: String,
    /** The sender's 玩家 ID and name; null when they weren't signed in. */
    val username: String?,
    val name: String?,
    val appVersion: String,
    val android: Int,
    val device: String,
    /** The last crash, attached to a 問題回報. */
    val crash: String?,
    val done: Boolean,
    val createdAt: String,
)

/** The same crash, grouped by the server (admin_crashes in feedback.sql). */
data class CrashGroup(
    val signature: String,
    val reports: Int,
    val installs: Int,
    val versions: List<String>,
    val devices: List<String>,
    val lastAt: String,
    /** The newest report in full. */
    val sample: String,
)

/** The admin page's tabs. */
enum class AdminFeedbackTab(val label: String) {
    BUG("問題回報"), IDEA("建議回饋"), CRASH("閃退紀錄"),
}

object FeedbackRules {
    const val MAX = 2000

    /** Why [body] can't be sent, or null. */
    fun problem(body: String): String? = when {
        body.isBlank() -> "請先寫下內容"
        body.trim().length > MAX -> "最多 $MAX 字"
        else -> null
    }

    fun message(code: String): String? = when {
        code.contains("too_many_feedback") -> "今天送出太多次了，明天再試"
        code.contains("empty_feedback") -> "請先寫下內容"
        code.contains("feedback_not_found") -> "這筆回報已經不在了"
        (code.contains("PGRST202") || code.contains("Could not find the function")) &&
            Regex("send_feedback|admin_feedback|admin_set_feedback_done|admin_crashes").containsMatchIn(code) ->
            "回報功能尚未啟用（伺服器還沒更新）"
        else -> null
    }

    /** A server time (timestamptz) as the phone's local "2026/11/11 14:05". */
    fun time(createdAt: String, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String =
        runCatching {
            java.time.OffsetDateTime.parse(createdAt).atZoneSameInstant(zone)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"))
        }.getOrDefault(createdAt.take(16))
}
