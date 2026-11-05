package com.islandsurvival.app.domain

/**
 * Account roles (身份組), set on the server in profiles.role; players can't change their own.
 * - [ADMIN]: posts announcements, unlimited resources, 豪華通行證 every month.
 * - [GLORY]: 豪華通行證 every month for free.
 * - [DEFAULT]: everyone else (and anyone not signed in).
 */
enum class Role(val key: String, val label: String) {
    ADMIN("admin", "Admin"),
    GLORY("glory", "Glory"),
    DEFAULT("default", "一般"),
    ;

    /** 豪華通行證 comes with the role. */
    val freePremiumPass: Boolean get() = this == ADMIN || this == GLORY

    val unlimited: Boolean get() = this == ADMIN

    val canAnnounce: Boolean get() = this == ADMIN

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
    const val BODY_MAX = 1_000

    /** Null when it can be posted, otherwise what to fix. */
    fun problem(title: String, body: String): String? = when {
        title.isBlank() -> "請輸入標題"
        body.isBlank() -> "請輸入內容"
        title.trim().length > TITLE_MAX -> "標題最多 $TITLE_MAX 個字"
        body.trim().length > BODY_MAX -> "內容最多 $BODY_MAX 個字"
        else -> null
    }
}
