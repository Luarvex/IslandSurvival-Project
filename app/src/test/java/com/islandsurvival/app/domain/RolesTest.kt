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
        assertEquals(Role.ADMIN, Role.from(" Admin "))
        // The full version's Glory role (a free premium pass) doesn't exist here: it reads as the default.
        assertEquals(Role.DEFAULT, Role.from("glory"))
        assertEquals(Role.DEFAULT, Role.from("default"))
        assertEquals(Role.DEFAULT, Role.from(null))
        assertEquals(Role.DEFAULT, Role.from("owner"))
    }

    @Test
    fun `what each role gets`() {
        assertTrue(Role.ADMIN.canAnnounce && Role.ADMIN.unlimited && Role.ADMIN.devTools)
        assertFalse(Role.DEFAULT.canAnnounce || Role.DEFAULT.unlimited || Role.DEFAULT.devTools)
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
}
