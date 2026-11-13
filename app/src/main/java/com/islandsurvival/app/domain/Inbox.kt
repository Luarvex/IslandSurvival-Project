package com.islandsurvival.app.domain

/** What a 信箱 message is. */
enum class InboxKind(private val labelText: Txt) {
    ANNOUNCEMENT(Txt("公告", "Announcement")),
    GIFT(Txt("禮物", "Gift")),
    REMINDER(Txt("提醒", "Reminder")),
    /** 0.80.3: an admin's reply to the player's 問題回報 or 建議回饋. */
    REPLY(Txt("回覆", "Reply")),
    /** 0.81.8: friends — requests, new friends, help building, board messages, friendship levels, focusing together. */
    FRIENDS(Txt("朋友", "Friends")),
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

/**
 * 0.81.8: what's new among friends, worth a note in the 信箱. Each notice has a stable id, so it
 * is put in once ([UiPrefs.noticeSeen]).
 */
object SocialNews {
    data class Notice(val id: String, val title: String, val body: String)

    /** Board messages newer than this are news. */
    const val BOARD_DAYS = 7L

    /** Friend requests waiting for the player, and friends newly made. */
    fun friends(list: List<Friend>): List<Notice> = list.mapNotNull { f ->
        when {
            !f.accepted && f.incoming -> Notice(
                "friendreq:${f.userId}",
                tr("${f.name} 想加你為朋友", "${f.name} wants to be friends"),
                tr("到「朋友」頁接受或拒絕。", "Accept or decline on the Friends page."),
            )
            f.accepted -> Notice(
                "friendok:${f.userId}",
                tr("你和 ${f.name} 成為朋友了", "You and ${f.name} are now friends"),
                tr("可以去拜訪對方的島、幫忙蓋建築、一起專注。", "Visit their island, help them build and focus together."),
            )
            else -> null
        }
    }

    /** Others' messages on the player's own board, from the last [BOARD_DAYS] days. */
    fun board(messages: List<BoardMessage>, nowMs: Long): List<Notice> =
        messages.filter { !it.mine && it.atMs >= nowMs - BOARD_DAYS * 86_400_000L }.map { m ->
            Notice("board:${m.id}", tr("${m.author} 在你的留言板留言", "${m.author} wrote on your board"), m.body)
        }

    /** Asks to help build on the player's island, and friends who said yes to the player's ask. */
    fun builds(perms: List<BuildPermission>, names: Map<String, String>): List<Notice> = perms.mapNotNull { p ->
        val who = names[p.friendId] ?: return@mapNotNull null
        when {
            p.mine && !p.accepted -> Notice("buildreq:${p.friendId}", tr("$who 想幫你蓋建築", "$who wants to help build on your island"), tr("到「朋友」頁同意或拒絕。", "Agree or decline on the Friends page."))
            !p.mine && p.accepted -> Notice("buildok:${p.friendId}", tr("$who 同意讓你幫忙蓋建築", "$who lets you help build"), tr("到「朋友」頁按「拜訪島嶼」就能去幫忙蓋。", "Tap “Visit island” on the Friends page to go and build."))
            else -> null
        }
    }

    /** Friendship levels whose gift is waiting. */
    fun bonds(bonds: Collection<Bond>, names: Map<String, String>): List<Notice> = bonds.flatMap { b ->
        b.unclaimed.map { lv ->
            val who = names[b.friendId] ?: tr("朋友", "a friend")
            Notice("bondlv:${b.friendId}:$lv", tr("和 $who 的友誼升到 Lv$lv", "Friendship with $who reached Lv$lv"), tr("到「朋友」頁領取友誼禮物。", "Collect the friendship gift on the Friends page."))
        }
    }
}
