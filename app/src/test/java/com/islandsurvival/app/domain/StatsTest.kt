package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsTest {
    private val zone = ZoneOffset.ofHours(8)
    private fun at(day: LocalDate, hour: Int) = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private val mon = LocalDate.of(2026, 11, 2)

    @Test
    fun `days are totalled in local time with empty days kept`() {
        val records = listOf(
            SessionRecord(at(mon, 9), 25, true, FocusTag.STUDY),
            SessionRecord(at(mon, 23), 30, true, FocusTag.WORK),
            SessionRecord(at(mon.plusDays(2), 0), 45, true, FocusTag.STUDY), // just after midnight: Wednesday
            SessionRecord(at(mon.plusDays(2), 10), 0, false, null),
            SessionRecord(at(mon.minusDays(1), 10), 60, true, null), // before the range
        )
        val s = FocusStats.summarize(records, mon, mon.plusDays(6), zone)
        assertEquals(7, s.days.size)
        assertEquals(listOf(55, 0, 45, 0, 0, 0, 0), s.days.map { it.minutes })
        assertEquals(100, s.totalMinutes)
        assertEquals(4, s.sessions)
        assertEquals(3, s.completed)
        assertEquals(75, s.completionPercent)
        assertEquals(2, s.activeDays)
        assertEquals(45, s.longestSession)
        assertEquals(14, s.averagePerDay)
        assertEquals(mon, s.bestDay?.day)
        assertEquals(listOf(FocusTag.STUDY, FocusTag.WORK, null), s.byTag.map { it.tag })
        assertEquals(70, s.byTag.first().minutes)
    }

    @Test
    fun `nothing yet`() {
        val s = FocusStats.summarize(emptyList(), mon, mon.plusDays(6), zone)
        assertEquals(0, s.completionPercent)
        assertEquals(0, s.averagePerDay)
        assertNull(s.bestDay)
    }

    @Test
    fun `ranges and heat levels`() {
        val thu = mon.plusDays(3)
        assertEquals(thu.minusDays(6), FocusStats.rangeStart(StatsRange.WEEK, thu))
        assertEquals(mon.minusWeeks(11), FocusStats.rangeStart(StatsRange.QUARTER, thu))
        assertEquals(listOf(0, 1, 2, 3, 4), listOf(0, 20, 30, 60, 120).map { FocusStats.heat(it, 60) })
        assertEquals("1 小時 25 分", FocusStats.formatMinutes(85))
        assertEquals("2 小時", FocusStats.formatMinutes(120))
        assertEquals("40 分", FocusStats.formatMinutes(40))
        assertEquals(FocusTag.WORK, FocusTag.from("WORK"))
        assertNull(FocusTag.from("nope"))
    }
}
