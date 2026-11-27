package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoFocusTest {
    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L

    @Test
    fun `only recent completed sessions are uploaded, newest first`() {
        val records = listOf(
            SessionRecord(now - 2 * hour, 50, completed = true),
            SessionRecord(now - 1 * hour, 25, completed = true),
            SessionRecord(now - 30 * hour, 30, completed = true),
            SessionRecord(now - 3 * hour, 0, completed = false), // failed
            SessionRecord(now - 72 * hour, 60, completed = true), // too old
            SessionRecord(now + hour, 60, completed = true), // the clock is off
            SessionRecord(now - 4 * hour, 400, completed = true), // capped
        )
        assertEquals(
            listOf(now - hour to 25, now - 2 * hour to 50, now - 4 * hour to 240, now - 30 * hour to 30),
            CoFocusRules.uploads(records, now),
        )
        val many = (1..50).map { SessionRecord(now - it * 60_000L, 20, completed = true) }
        assertEquals(CoFocusRules.UPLOAD_MAX, CoFocusRules.uploads(many, now).size)
    }

    @Test
    fun `the rules match the server and pay something worth it`() {
        assertEquals(20, CoFocusRules.MIN_OVERLAP)
        assertEquals(3, CoFocusRules.MAX_FRIENDS_A_DAY)
        assertTrue(CoFocusRules.REWARD.coins > 0 && CoFocusRules.REWARD.diamonds > 0)
        assertEquals("cofocus:u1:2026-11-13", CoFocusRules.key("u1", LocalDate.of(2026, 11, 13)))
        assertEquals(CoFocusRules.BOND, BondSource.TOGETHER.points)
    }
}

/** Parsing needs Android's org.json (Robolectric). */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class CoFocusParsingTest {
    @Test
    fun `the server's overlaps are read`() {
        val json = """[{"friend":"u1","day":"2026-11-13","minutes":35,"started":"2026-11-13T06:00:00+00:00","claimed":false},
            {"friend":"u2","day":"2026-11-12","minutes":20,"claimed":true},{"friend":"u3","day":"bad","minutes":30},{"day":"2026-11-13"}]"""
        assertEquals(
            listOf(CoFocus("u1", LocalDate.of(2026, 11, 13), 35, false), CoFocus("u2", LocalDate.of(2026, 11, 12), 20, true)),
            com.islandsurvival.app.platform.CloudClient.parseCofocus(json),
        )
        assertEquals(emptyList<CoFocus>(), com.islandsurvival.app.platform.CloudClient.parseCofocus("nope"))
    }
}
