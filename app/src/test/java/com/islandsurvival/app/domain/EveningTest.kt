package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class EveningTest {
    @Test
    fun `the evening reminder fires at the chosen time and only when the goal is missing`() {
        val zone = ZoneOffset.ofHours(8)
        val day = LocalDate.of(2026, 11, 5)
        val at = { h: Int, m: Int -> day.atTime(h, m).atZone(zone).toInstant().toEpochMilli() }
        assertEquals(at(21, 0), EveningReminder.nextAt(at(9, 0), 21 * 60, zone))
        assertEquals(at(21, 0) + 86_400_000L, EveningReminder.nextAt(at(21, 0), 21 * 60, zone))
        assertEquals("今天還差 20 分鐘就達成目標", EveningReminder.message(40, 60, false))
        assertTrue(EveningReminder.message(0, 60, false)!!.startsWith("今天還沒專注"))
        assertNull(EveningReminder.message(60, 60, false))
        assertNull(EveningReminder.message(10, 60, true))
    }
}
