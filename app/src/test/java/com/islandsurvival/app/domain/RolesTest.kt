package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RolesTest {
    @Test
    fun `roles read from the server and anything unknown is the default`() {
        assertEquals(Role.ADMIN, Role.from("admin"))
        assertEquals(Role.GLORY, Role.from(" Glory "))
        assertEquals(Role.DEFAULT, Role.from("default"))
        assertEquals(Role.DEFAULT, Role.from(null))
        assertEquals(Role.DEFAULT, Role.from("owner"))
    }

    @Test
    fun `what each role gets`() {
        assertTrue(Role.ADMIN.canAnnounce && Role.ADMIN.unlimited && Role.ADMIN.freePremiumPass)
        assertTrue(Role.GLORY.freePremiumPass)
        assertFalse(Role.GLORY.canAnnounce || Role.GLORY.unlimited)
        assertFalse(Role.DEFAULT.canAnnounce || Role.DEFAULT.unlimited || Role.DEFAULT.freePremiumPass)
        assertTrue(Role.ADMIN.canAnnounce && Role.ADMIN.unranked)
        assertFalse(Role.DEFAULT.canAnnounce || Role.DEFAULT.unranked)
    }

    @Test
    fun `announcements need a title and a body within limits`() {
        assertNull(AnnouncementRules.problem("維護公告", "今晚 10 點更新"))
        assertEquals("請輸入標題", AnnouncementRules.problem(" ", "x"))
        assertEquals("請輸入內容", AnnouncementRules.problem("x", ""))
        assertTrue(AnnouncementRules.problem("x".repeat(41), "y")!!.startsWith("標題最多"))
        assertEquals("2026-11-05", Announcement(1, "t", "b", "2026-11-05T13:00:00.123+00:00").date)
        assertEquals("沒有權限做這件事", AccountRules.message("new row violates row-level security policy for table \"announcements\""))
    }

    @Test
    fun `a scheduled announcement is out only from its publish time`() {
        val now = java.time.OffsetDateTime.parse("2026-11-15T12:00:00+00:00").toInstant().toEpochMilli()
        val old = Announcement(1, "t", "b", "2026-11-05T13:00:00+00:00") // a server without publish_at
        assertTrue(old.isOut(now))
        assertEquals("2026-11-05", old.date)
        val later = Announcement(2, "t", "b", "2026-11-10T00:00:00+00:00", publishAt = "2026-11-20T12:00:00+00:00")
        assertFalse(later.isOut(now))
        assertEquals("2026-11-20", later.date) // players see it dated when it went out
        assertTrue(later.isOut(now + 5L * 86_400_000L))
    }

    @Test
    fun `a publish time must be in the future and within a year`() {
        val now = 1_800_000_000_000L
        assertTrue(AnnouncementRules.scheduleProblem(now - 1, now) != null)
        assertTrue(AnnouncementRules.scheduleProblem(now + 30_000L, now) != null) // not even a minute ahead
        assertNull(AnnouncementRules.scheduleProblem(now + 3_600_000L, now))
        assertNull(AnnouncementRules.scheduleProblem(now + 300L * 86_400_000L, now))
        assertTrue(AnnouncementRules.scheduleProblem(now + 400L * 86_400_000L, now) != null)
    }

    @Test
    fun `an announcement with a take-down time leaves when it comes`() {
        val now = java.time.OffsetDateTime.parse("2026-11-15T12:00:00+00:00").toInstant().toEpochMilli()
        val up = Announcement(1, "t", "b", "2026-11-10T00:00:00+00:00")
        assertNull(up.expireAtMs)
        assertTrue(up.isLive(now))
        val ends = up.copy(expireAt = "2026-11-20T00:00:00+00:00")
        assertFalse(ends.isExpired(now))
        assertTrue(ends.isLive(now))
        assertTrue(ends.isExpired(now + 5L * 86_400_000L))
        assertFalse(ends.isLive(now + 5L * 86_400_000L))
        assertFalse(ends.copy(retracted = true).isLive(now))
        // An unreadable time keeps it up rather than hiding it.
        assertNull(up.copy(expireAt = "whenever").expireAtMs)
        assertFalse(up.copy(expireAt = "whenever").isExpired(now))
    }

    @Test
    fun `a take-down time comes after the publish time`() {
        val now = 1_800_000_000_000L
        val hour = 3_600_000L
        assertNull(AnnouncementRules.expireProblem(now + hour, null, now))
        assertEquals("下架時間要晚於現在", AnnouncementRules.expireProblem(now - 1, null, now))
        assertTrue(AnnouncementRules.expireProblem(now + 60_000L, null, now)!!.contains("至少")) // up for only a minute
        // Scheduled: counted from when it goes out.
        assertTrue(AnnouncementRules.expireProblem(now + 2 * hour, now + 3 * hour, now) != null)
        assertNull(AnnouncementRules.expireProblem(now + 4 * hour, now + 3 * hour, now))
        assertTrue(AnnouncementRules.expireProblem(now + 400L * 86_400_000L, null, now) != null)
    }

    @Test
    fun `an edit keeps the take-down time after the publish time`() {
        val now = 1_800_000_000_000L
        val hour = 3_600_000L
        // Nothing to check: no take-down time, or an unchanged one on an announcement already out.
        assertNull(AnnouncementRules.editExpireProblem(null, now + hour, now + 2 * hour, now))
        assertNull(AnnouncementRules.editExpireProblem(now - hour, now - hour, null, now)) // already taken down, text edited
        // A scheduled one moved past its unchanged take-down time is caught before the server refuses it.
        assertTrue(AnnouncementRules.editExpireProblem(now + 2 * hour, now + 2 * hour, now + 3 * hour, now) != null)
        assertNull(AnnouncementRules.editExpireProblem(now + 5 * hour, now + 5 * hour, now + 3 * hour, now))
        // A changed one is checked as for a new post.
        assertTrue(AnnouncementRules.editExpireProblem(now - 1, null, null, now) != null)
        assertNull(AnnouncementRules.editExpireProblem(now + hour, null, null, now))
    }

    @Test
    fun `the confirmation rate counts signed-in players`() {
        assertEquals("50.00%", AnnouncementStats(confirmed = 7, confirmedSignedIn = 5, activeSince = 10).ratePercent)
        assertEquals("66.67%", AnnouncementStats(confirmed = 2, confirmedSignedIn = 2, activeSince = 3).ratePercent)
        assertEquals("67.67%", AnnouncementStats(confirmed = 203, confirmedSignedIn = 203, activeSince = 300).ratePercent)
        assertEquals("0.00%", AnnouncementStats(confirmed = 4, confirmedSignedIn = 0, activeSince = 9).ratePercent)
        assertNull(AnnouncementStats(confirmed = 2, confirmedSignedIn = 0, activeSince = 0).ratePercent)
        assertEquals("100.00%", AnnouncementStats(confirmed = 3, confirmedSignedIn = 3, activeSince = 2).ratePercent) // never over 100%
    }
}
