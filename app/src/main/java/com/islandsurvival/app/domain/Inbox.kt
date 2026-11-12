package com.islandsurvival.app.domain

/** What a 信箱 message is. */
enum class InboxKind(private val labelText: Txt) {
    ANNOUNCEMENT(Txt("公告", "Announcement")),
    GIFT(Txt("禮物", "Gift")),
    REMINDER(Txt("提醒", "Reminder")),
    /** 0.80.3: an admin's reply to the player's 問題回報 or 建議回饋. */
    REPLY(Txt("回覆", "Reply")),
    ;

    val label: String get() = labelText.toString()
}

/** One message in the 信箱: an admin announcement, or a note the game left (gifts, reminders). */
data class InboxMessage(
    val id: String,
    val kind: InboxKind,
    val title: String,
    val body: String,
    val atMs: Long,
    val read: Boolean = false,
)

/** The 信箱 keeps the [MAX] newest messages. */
object Inbox {
    const val MAX = 20

    /** [m] added (once per id), newest first, keeping at most [MAX]. */
    fun add(list: List<InboxMessage>, m: InboxMessage): List<InboxMessage> =
        if (list.any { it.id == m.id }) list else (list + m).sortedByDescending { it.atMs }.take(MAX)

    fun markRead(list: List<InboxMessage>, id: String): List<InboxMessage> =
        list.map { if (it.id == id && !it.read) it.copy(read = true) else it }

    fun markAllRead(list: List<InboxMessage>): List<InboxMessage> = list.map { if (it.read) it else it.copy(read = true) }

    fun delete(list: List<InboxMessage>, id: String): List<InboxMessage> = list.filterNot { it.id == id }

    /** An admin edited the announcement: the new title and text, read or not as before. */
    fun updateContent(list: List<InboxMessage>, id: String, title: String, body: String): List<InboxMessage> =
        list.map { if (it.id == id && (it.title != title || it.body != body)) it.copy(title = title, body = body) else it }

    /** Taken back ([ids] of announcements): their messages go. */
    fun withoutAnnouncements(list: List<InboxMessage>, ids: Set<Long>): List<InboxMessage> =
        if (ids.isEmpty()) list else list.filterNot { m -> ids.any { m.id == announcementId(it) } }

    /** 刪除已讀: the read ones go, the unread stay. */
    fun deleteRead(list: List<InboxMessage>): List<InboxMessage> = list.filterNot { it.read }

    fun unread(list: List<InboxMessage>): Int = list.count { !it.read }

    fun announcementId(id: Long) = "ann:$id"

    /** Milliseconds out of Supabase's timestamp ("2026-11-05T08:30:00.123+00:00"); [fallback] when it can't be read. */
    fun timeOf(createdAt: String, fallback: Long): Long =
        runCatching { java.time.OffsetDateTime.parse(createdAt).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.LocalDate.parse(createdAt.take(10)).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
            ?: fallback

    /** At most this many announcements pop up at one app start (the rest wait in the 信箱). */
    const val POPUPS = 3

    /**
     * Announcements to pop up, oldest first: those never confirmed ([seen]), only the newest
     * [POPUPS] of them.
     */
    fun popups(announcements: List<Announcement>, seen: Set<Long>): List<Announcement> =
        announcements.filter { it.id !in seen }.sortedByDescending { it.id }.take(POPUPS).sortedBy { it.id }
}
