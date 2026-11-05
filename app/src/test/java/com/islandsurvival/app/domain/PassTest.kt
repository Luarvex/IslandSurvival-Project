package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class PassTest {

    @Test
    fun `tiers open every 100 points and stop at 50`() {
        assertEquals(0, MonthlyPass.tier(99))
        assertEquals(1, MonthlyPass.tier(100))
        assertEquals(12, MonthlyPass.tier(1_234))
        assertEquals(34, MonthlyPass.pointsIntoTier(1_234))
        assertEquals(50, MonthlyPass.tier(9_999))
        assertEquals(0, MonthlyPass.pointsIntoTier(9_999))
    }

    @Test
    fun `a month of every quest and weekly goal reaches the last tier`() {
        val perDay = 3 * MonthlyPass.QUEST_POINTS + MonthlyPass.ALL_QUESTS_POINTS
        val perWeek = WeeklyGoals.PER_WEEK * WeeklyGoals.POINTS
        val month = 30 * perDay + 4 * perWeek
        assertTrue("month total $month", month >= MonthlyPass.TIERS * MonthlyPass.POINTS_PER_TIER)
        // Daily quests alone are not enough.
        assertTrue(30 * perDay < MonthlyPass.TIERS * MonthlyPass.POINTS_PER_TIER)
    }

    @Test
    fun `every tier gives something and the premium track is always richer`() {
        for (t in 1..MonthlyPass.TIERS) {
            val free = MonthlyPass.free(t)
            val plus = MonthlyPass.premium(t)
            assertTrue("free $t", free.lines().isNotEmpty())
            assertTrue("plus $t", plus.lines().size >= free.lines().size)
            assertTrue("plus coins $t", plus.coins >= free.coins)
            assertTrue("plus diamonds $t", plus.diamonds >= free.diamonds)
        }
        assertEquals(200, MonthlyPass.premium(50).diamonds)
    }

    @Test
    fun `the season is the calendar month`() {
        assertEquals(YearMonth.of(2026, 11), MonthlyPass.season(LocalDate.of(2026, 11, 30)))
        assertEquals(30, MonthlyPass.daysLeft(LocalDate.of(2026, 11, 1)))
        assertEquals(1, MonthlyPass.daysLeft(LocalDate.of(2026, 11, 30)))
    }

    @Test
    fun `weekly goals change on Monday and are the same all week`() {
        val wed = LocalDate.of(2026, 11, 4)
        val start = WeeklyGoals.weekStart(wed)
        assertEquals(DayOfWeek.MONDAY, start.dayOfWeek)
        assertEquals(LocalDate.of(2026, 11, 2), start)
        assertEquals(start, WeeklyGoals.weekStart(LocalDate.of(2026, 11, 8))) // Sunday
        assertEquals(1, WeeklyGoals.daysToRefresh(LocalDate.of(2026, 11, 8)))
        assertEquals(7, WeeklyGoals.daysToRefresh(start))
        val goals = WeeklyGoals.forWeek(start)
        assertEquals(WeeklyGoals.PER_WEEK, goals.toSet().size)
        assertEquals(goals, WeeklyGoals.forWeek(start))
        val weeks = (0L until 8L).map { WeeklyGoals.forWeek(start.plusWeeks(it)) }.toSet()
        assertTrue("goals vary between weeks", weeks.size > 1)
    }

    @Test
    fun `weekly progress counts the week's sessions`() {
        val mon = LocalDate.of(2026, 11, 2)
        fun s(day: Long, minutes: Int, hour: Int = 15, pauses: Int = 0, done: Boolean = true) =
            WeekSession(mon.plusDays(day), done, minutes, if (done) minutes else 5, pauses, hour)
        val w = WeekDigest(
            sessions = listOf(s(0, 60, hour = 9), s(0, 25), s(1, 45, pauses = 1), s(3, 30, done = false), s(4, 30)),
            placed = 2,
            questsDone = 7,
            dailyGoal = 60,
        )
        assertEquals(4, WeeklyGoals.progress(WeeklyGoal.SESSIONS, w).current)
        assertEquals(165, WeeklyGoals.progress(WeeklyGoal.MINUTES, w).current)
        assertEquals(1, WeeklyGoals.progress(WeeklyGoal.GOAL_DAYS, w).current) // Monday: 85 ≥ 60
        assertEquals(2, WeeklyGoals.progress(WeeklyGoal.LONG, w).current)
        assertEquals(3, WeeklyGoals.progress(WeeklyGoal.NO_PAUSE, w).current)
        assertEquals(1, WeeklyGoals.progress(WeeklyGoal.MORNING, w).current)
        assertEquals(3, WeeklyGoals.progress(WeeklyGoal.ACTIVE_DAYS, w).current)
        assertEquals(7, WeeklyGoals.progress(WeeklyGoal.QUESTS, w).current)
        assertFalse(WeeklyGoals.progress(WeeklyGoal.BUILD, w).done)
    }
}
