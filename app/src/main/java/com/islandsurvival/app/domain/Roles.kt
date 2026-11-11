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
data class Announcement(val id: Long, val title: String, val body: String, val createdAt: String) {
    /** "2026-11-05" out of Supabase's timestamp. */
    val date: String get() = createdAt.take(10)
}

object AnnouncementRules {
    const val TITLE_MAX = 40
    /** Markdown files can be long (docs/supabase/announcements_md.sql raises the server's limit to match). */
    const val BODY_MAX = 10_000

    /** Null when it can be posted, otherwise what to fix. */
    fun problem(title: String, body: String): String? = when {
        title.isBlank() -> tr("請輸入標題", "Enter a title")
        body.isBlank() -> tr("請輸入內容", "Enter the text")
        title.trim().length > TITLE_MAX -> tr("標題最多 $TITLE_MAX 個字", "The title can be at most $TITLE_MAX characters")
        body.trim().length > BODY_MAX -> tr("內容最多 $BODY_MAX 個字", "The text can be at most $BODY_MAX characters")
        else -> null
    }
}
