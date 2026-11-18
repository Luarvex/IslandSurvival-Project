package com.islandsurvival.app.domain

/**
 * Reporting and blocking players (Google Play's user-generated content policy). The names other
 * players see — 暱稱, 島名, 玩家 ID — are the app's only user-generated content. Server side:
 * docs/supabase/moderation.sql.
 */
enum class ReportReason(val wire: String, private val labelText: Txt) {
    NAME("name", Txt("暱稱不當", "Offensive nickname")),
    ISLAND("island", Txt("島名不當", "Offensive island name")),
    OTHER("other", Txt("其他（騷擾、冒充等）", "Other (harassment, impersonation…)")),
    ;

    val label: String get() = labelText.toString()


    companion object {
        fun of(wire: String): ReportReason? = entries.firstOrNull { it.wire == wire }
    }
}

/** Someone the player blocked: they can't send friend requests, and they're hidden from the board. */
data class BlockedPlayer(val username: String, val name: String)

/** Admin review: one reported player and their open reports. */
data class ReportedPlayer(
    val username: String,
    val name: String,
    val islandName: String?,
    val reports: Int,
    val reasons: List<ReportReason>,
)

/**
 * The same word list as the server's name_ok() (moderation.sql), so the player hears about a bad
 * 島名 right away instead of it silently not showing to others. Words that are never innocent
 * inside a longer name only (幹 alone would catch 幹部 and 能幹).
 */
object NameFilter {
    private val words = listOf(
        "幹你", "幹妳", "幹林", "幹拎", "操你", "操妳", "肏", "屌你",
        "雞掰", "機掰", "雞巴", "機巴", "靠北", "靠杯", "靠腰", "三小",
        "你娘", "妳娘", "他媽的", "你媽的", "婊子", "賤人", "傻逼", "煞筆",
        "智障", "去死", "自殺", "強姦", "強暴", "做愛", "性交", "色情",
        "援交", "陰莖", "陰道", "屁眼", "毒品", "納粹", "希特勒",
        "fuck", "fuk", "shit", "bitch", "cunt", "dick", "pussy", "porn",
        "nigger", "nigga", "faggot", "rape", "nazi", "hitler", "whore", "slut",
    )
    private val separators = Regex("[\\s._\\-·・*]+")

    fun isClean(name: String): Boolean {
        val s = name.lowercase().replace(separators, "")
        return words.none { s.contains(it) }
    }

    /** Blocked players' rows are left off the leaderboard (your own row always stays). */
    fun visible(rows: List<LeaderRow>, blocked: Set<String>): List<LeaderRow> =
        if (blocked.isEmpty()) rows else rows.filter { it.me || it.username == null || it.username !in blocked }
}

object ModerationErrors {
    fun message(code: String): String? = when {
        // The sign-in was ended on the server (0.85.4: signed out on another device, or expired).
        code.contains("session_expired") || code.contains("refresh_token_not_found") || code.contains("refresh_token_already_used") ->
            tr("登入已過期，請重新登入", "Your sign-in expired. Please sign in again")
        code.contains("account_banned") -> tr("你的帳號目前被停權，不能使用這個功能", "Your account is suspended and can’t use this right now")
        code.contains("cannot_report_self") -> tr("不能檢舉自己", "You can’t report yourself")
        code.contains("cannot_block_self") -> tr("不能封鎖自己", "You can’t block yourself")
        code.contains("too_many_reports") -> tr("今天檢舉太多次了，明天再試", "Too many reports today. Try again tomorrow")
        code.contains("too_many_blocks") -> tr("封鎖名單已滿", "Your blocked list is full")
        code.trim() == "blocked" -> tr("無法和這個玩家成為好友", "You can’t be friends with this player")
        code.contains("not_admin") -> tr("只有管理員可以處理檢舉", "Only admins can handle reports")
        // Only the moderation functions: any other missing function has its own message.
        (code.contains("PGRST202") || code.contains("Could not find the function")) &&
            Regex("report_player|block_player|blocked_players|admin_report|admin_resolve").containsMatchIn(code) ->
            tr("檢舉功能尚未啟用（伺服器還沒更新）", "Reports aren’t available yet (the server needs updating)")
        else -> null
    }
}
