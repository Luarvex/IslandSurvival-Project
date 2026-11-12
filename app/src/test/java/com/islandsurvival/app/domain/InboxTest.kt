package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxTest {
    private fun msg(i: Int, read: Boolean = false) = InboxMessage("m$i", InboxKind.REMINDER, "t$i", "b$i", 1_000L * i, read)

    @Test
    fun `keeps the newest twenty, newest first, each id once`() {
        var list = emptyList<InboxMessage>()
        (1..25).forEach { list = Inbox.add(list, msg(it)) }
        assertEquals(Inbox.MAX, list.size)
        assertEquals("m25", list.first().id)
        assertEquals("m6", list.last().id)
        assertEquals(list, Inbox.add(list, msg(25).copy(title = "again")))
        // An old one doesn't push out newer ones.
        assertEquals(list, Inbox.add(list, msg(1)))
    }

    @Test
    fun `reading one or all`() {
        val list = listOf(msg(2), msg(1))
        assertEquals(2, Inbox.unread(list))
        assertEquals(1, Inbox.unread(Inbox.markRead(list, "m2")))
        assertEquals(0, Inbox.unread(Inbox.markAllRead(list)))
    }

    @Test
    fun `only the newest few unconfirmed announcements pop up, oldest first`() {
        val all = (1L..6L).map { Announcement(it, "公告$it", "內容", "2026-11-0${it}T08:00:00+00:00") }
        assertEquals(listOf(4L, 5L, 6L), Inbox.popups(all, emptySet()).map { it.id })
        assertEquals(listOf(4L, 6L), Inbox.popups(all, setOf(5L, 1L)).let { p -> p.map { it.id }.filter { it >= 4 } })
        assertTrue(Inbox.popups(all, (1L..6L).toSet()).isEmpty())
    }

    @Test
    fun `server timestamps read as times`() {
        assertEquals(java.time.OffsetDateTime.parse("2026-11-05T08:30:00+00:00").toInstant().toEpochMilli(), Inbox.timeOf("2026-11-05T08:30:00+00:00", 0))
        assertEquals(7L, Inbox.timeOf("nope", 7))
    }

    @Test
    fun `messages can be deleted one by one or all the read ones`() {
        val list = listOf(
            InboxMessage("a", InboxKind.ANNOUNCEMENT, "A", "", 3, read = true),
            InboxMessage("b", InboxKind.GIFT, "B", "", 2, read = false),
            InboxMessage("c", InboxKind.REMINDER, "C", "", 1, read = true),
        )
        assertEquals(listOf("b", "c"), Inbox.delete(list, "a").map { it.id })
        assertEquals(list, Inbox.delete(list, "nope"))
        assertEquals(listOf("b"), Inbox.deleteRead(list).map { it.id })
    }

    @Test
    fun `edited announcements get the new text and retracted ones go`() {
        val list = listOf(
            InboxMessage("ann:1", InboxKind.ANNOUNCEMENT, "舊標題", "舊內容", 3, read = true),
            InboxMessage("ann:2", InboxKind.ANNOUNCEMENT, "b", "b", 2),
            InboxMessage("note:1", InboxKind.GIFT, "c", "c", 1),
        )
        val edited = Inbox.updateContent(list, "ann:1", "新標題", "新內容")
        assertEquals("新標題", edited[0].title)
        assertEquals("新內容", edited[0].body)
        assertTrue(edited[0].read) // still read: no new popup or badge
        assertEquals(listOf("ann:1", "note:1"), Inbox.withoutAnnouncements(list, setOf(2L, 9L)).map { it.id })
        assertEquals(list, Inbox.withoutAnnouncements(list, emptySet()))
    }
}
