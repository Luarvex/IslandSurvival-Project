package com.islandsurvival.app.domain

/**
 * Account roles (身份組), set on the server in profiles.role; players can't change their own.
 * - [ADMIN]: posts announcements, unlimited resources.
 * - [DEFAULT]: everyone else (and anyone not signed in).
 */
enum class Role(val key: String, private val labelText: Txt) {
    ADMIN("admin", Txt("Admin", "Admin")),
    DEFAULT("default", Txt("一般", "Regular")),
    ;

    val label: String get() = labelText.toString()

    val unlimited: Boolean get() = this == ADMIN

    val canAnnounce: Boolean get() = this == ADMIN

    /** The test tools (set the level, 1-minute sessions, skip a session) are for admins only. */
    val devTools: Boolean get() = this == ADMIN

    companion object {
        fun from(key: String?): Role = entries.firstOrNull { it.key == key?.trim()?.lowercase() } ?: DEFAULT
    }
}

/** "Unlimited" for admins: coins, diamonds and flags are topped up to this, items to [ITEMS]. */
object AdminRules {
    const val AMOUNT = 999_999
    const val ITEMS = 99
}

/** A message from an admin, shown to everyone on the 今日 page. */
data class Announcement(
    val id: Long,
    val title: String,
    val body: String,
    val createdAt: String,
    /** When it goes out (docs/supabase/announcements_schedule.sql); null from a server without it = when it was made. */
    val publishAt: String? = null,
    /** Last edit of the title or text (docs/supabase/announcements_admin.sql); null = never edited. */
    val updatedAt: String? = null,
    /** Taken back (only admins get these rows). */
    val retracted: Boolean = false,
) {
    /** The moment players get it. */
    val shownAt: String get() = publishAt ?: createdAt

    /** "2026-11-05" out of Supabase's timestamp. */
    val date: String get() = shownAt.take(10)

    /** Out by [nowMs]: players see it (only admins get the scheduled ones from the server). */
    fun isOut(nowMs: Long): Boolean = Inbox.timeOf(shownAt, 0L) <= nowMs
}

/** Admins: how many confirmed an announcement (announcements_admin.sql). */
data class AnnouncementStats(
    val confirmed: Int,
    /** Of [confirmed], the signed-in accounts. */
    val confirmedSignedIn: Int,
    /** Signed-in players who have been on since it went out (their cloud save was updated after it). */
    val activeSince: Int,
) {
    /** Signed-in confirmations over signed-in players on since, in percent; null when nobody has been on yet. */
    val rate: Double? get() = if (activeSince <= 0) null else 100.0 * minOf(confirmedSignedIn, activeSince) / activeSince

    /** "67.67%": two decimal places, rounded half up; null when nobody has been on yet. */
    val ratePercent: String?
        get() = rate?.let { java.math.BigDecimal(it).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() + "%" }
}

object AnnouncementRules {
    const val TITLE_MAX = 40
    /** Markdown files can be long (docs/supabase/announcements_md.sql raises the server's limit to match). */
    const val BODY_MAX = 10_000

    /** How far ahead an announcement can be scheduled. */
    const val SCHEDULE_MAX_DAYS = 366

    /** Null when [atMs] works as a publish time, otherwise what to fix. */
    fun scheduleProblem(atMs: Long, nowMs: Long): String? = when {
        atMs <= nowMs + 60_000L -> tr("發布時間要晚於現在", "Pick a time in the future")
        atMs > nowMs + SCHEDULE_MAX_DAYS * 86_400_000L -> tr("最多只能排程一年內", "Schedule at most a year ahead")
        else -> null
    }

    /** Null when it can be posted, otherwise what to fix. */
    fun problem(title: String, body: String): String? = when {
        title.isBlank() -> tr("請輸入標題", "Enter a title")
        body.isBlank() -> tr("請輸入內容", "Enter the text")
        title.trim().length > TITLE_MAX -> tr("標題最多 $TITLE_MAX 個字", "The title can be at most $TITLE_MAX characters")
        body.trim().length > BODY_MAX -> tr("內容最多 $BODY_MAX 個字", "The text can be at most $BODY_MAX characters")
        else -> null
    }
}
