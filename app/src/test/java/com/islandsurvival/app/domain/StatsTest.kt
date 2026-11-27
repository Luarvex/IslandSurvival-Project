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

    // ---- 0.80.3: subcategories ----------------------------------------------------------

    @Test
    fun `labels carry an optional subcategory`() {
        assertEquals(FocusLabel(FocusTag.STUDY, "數學"), FocusLabel.parse("STUDY/數學"))
        assertEquals(FocusLabel(FocusTag.STUDY), FocusLabel.parse("STUDY"))
        assertEquals("STUDY/數學", FocusLabel(FocusTag.STUDY, "數學").key)
        assertEquals("讀書・數學", FocusLabel(FocusTag.STUDY, "數學").label)
        assertNull(FocusLabel.parse("nope/數學"))
        assertNull(FocusLabel.parse(""))
        assertEquals(FocusLabel(FocusTag.WORK), FocusLabel.parse("WORK/ "))
    }

    @Test
    fun `subcategory names are short, unique and slash-free`() {
        assertNull(FocusSubs.problem("數學", listOf("英文")))
        org.junit.Assert.assertNotNull(FocusSubs.problem(" ", emptyList()))
        org.junit.Assert.assertNotNull(FocusSubs.problem("數學", listOf("數學")))
        org.junit.Assert.assertNotNull(FocusSubs.problem("a/b", emptyList()))
        org.junit.Assert.assertNotNull(FocusSubs.problem("一二三四五六七八九十十", emptyList()))
        org.junit.Assert.assertNotNull(FocusSubs.problem("x", (1..FocusSubs.MAX_PER_TAG).map { "s$it" }))
    }

    @Test
    fun `the statistics break a category down by subcategory`() {
        val records = listOf(
            SessionRecord(at(mon, 9), 25, true, FocusTag.STUDY, "數學"),
            SessionRecord(at(mon, 10), 50, true, FocusTag.STUDY, "英文"),
            SessionRecord(at(mon, 11), 30, true, FocusTag.STUDY, "數學"),
            SessionRecord(at(mon, 12), 15, true, FocusTag.STUDY),
        )
        val s = FocusStats.summarize(records, mon, mon, zone)
        val study = s.byTag.single()
        assertEquals(120, study.minutes)
        assertEquals(listOf(SubTotal("數學", 55, 2), SubTotal("英文", 50, 1)), study.subs)
    }
}
