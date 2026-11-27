package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class DailyTest {
    private val today = LocalDate.of(2026, 11, 3)

    @Test
    fun `reward tiers split a session that crosses the goal`() {
        // goal 60: 30 already, then 100 more = 30 in goal, 60 over, 10 far over
        val r = DailyRules.focusReward(30, 100, 60)
        assertEquals(30 * 3 + 60 * 1 + 10 * 0, r.coins)
        assertEquals(90 * 2 + 10 * 1, r.xp)
        assertTrue(r.overGoal)
        assertTrue(r.farOver)
    }

    @Test
    fun `one binge day is worth less than spreading the same time`() {
        val binge = DailyRules.focusReward(0, 240, 60).coins
        val spread = 4 * DailyRules.focusReward(0, 60, 60).coins
        assertTrue(spread > binge)
    }

    @Test
    fun `streak buildings come round every 14 days`() {
        val c = BuildingType.CAMPFIRE
        val l = BuildingType.LIGHTHOUSE
        val w = BuildingType.WINDMILL
        val got = (1..45).mapNotNull { d -> StreakRules.milestone(d)?.let { d to it } }
        assertEquals(listOf(3 to c, 7 to l, 14 to w, 17 to c, 21 to l, 28 to w, 31 to c, 35 to l, 42 to w, 45 to c), got)
        assertEquals(null, StreakRules.milestone(0))
        // The next one is always shown, also after the windmill.
        assertEquals(3 to c, StreakRules.nextMilestone(0))
        assertEquals(17 to c, StreakRules.nextMilestone(14))
        assertEquals(21 to l, StreakRules.nextMilestone(17))
        assertEquals(3, StreakRules.firstDay(c))
        assertEquals(14, StreakRules.firstDay(w))
    }

    @Test
    fun `streak grows once per day and grants a rest ticket every 7 days`() {
        var s = Streak(restTickets = 0)
        for (d in 0 until 7) {
            val day = today.plusDays(d.toLong())
            s = StreakRules.rollover(s, day).streak
            s = StreakRules.countDay(s, day)
            s = StreakRules.countDay(s, day) // same day again: no change
        }
        assertEquals(7, s.count)
        assertEquals(1, s.restTickets)
        assertEquals(7, s.best)
    }

    @Test
    fun `a vacation day neither counts nor breaks the streak`() {
        val s = Streak(count = 5, best = 5, lastDate = today.minusDays(1))
        val (ok, onHoliday) = StreakRules.takeVacation(s, today, onVacation = false)
        assertEquals(ItemCheck.OK, ok)
        assertEquals(5, onHoliday.count) // today doesn't count
        assertTrue(StreakRules.reachedToday(onHoliday, today)) // ...and can't be counted later today
        assertEquals(onHoliday, StreakRules.countDay(onHoliday, today))
        // Tomorrow the streak carries on.
        val tomorrow = today.plusDays(1)
        val next = StreakRules.rollover(onHoliday, tomorrow)
        assertFalse(next.broken)
        assertEquals(6, StreakRules.countDay(next.streak, tomorrow).count)
        // Without the ticket, missing today would have broken it.
        assertTrue(StreakRules.rollover(s, tomorrow).broken)

        assertEquals(ItemCheck.ALREADY_ON_VACATION, StreakRules.takeVacation(onHoliday, today, onVacation = true).first)
        val counted = StreakRules.countDay(s, today)
        assertEquals(ItemCheck.ALREADY_COUNTED, StreakRules.takeVacation(counted, today, onVacation = false).first)
        assertEquals(ItemCheck.NO_STREAK, StreakRules.takeVacation(Streak(), today, onVacation = false).first)
    }

    @Test
    fun `a missed day restarts the streak even with rest tickets, and tickets cap at 3`() {
        val s = Streak(count = 5, best = 5, restTickets = 2, lastDate = today.minusDays(2))
        val r = StreakRules.rollover(s, today)
        assertTrue(r.broken)
        assertEquals(0, r.streak.count)
        assertEquals(2, r.streak.restTickets) // tickets now pause hunger instead
        assertEquals(r.streak, StreakRules.rollover(r.streak, today).streak) // idempotent
        assertEquals(3, StreakRules.addTickets(Streak(restTickets = 2), 5).restTickets)
    }

    @Test
    fun `too many missed days restart the streak but keep the best`() {
        val s = Streak(count = 9, best = 9, restTickets = 1, lastDate = today.minusDays(4))
        val r = StreakRules.rollover(s, today)
        assertTrue(r.broken)
        assertEquals(0, r.streak.count)
        assertEquals(9, r.streak.best)
    }

    @Test
    fun `yesterday counted means nothing to settle today`() {
        val s = Streak(count = 3, lastDate = today.minusDays(1))
        assertEquals(s, StreakRules.rollover(s, today).streak)
    }

    @Test
    fun `daily quests are stable per date, three distinct, never both session lengths`() {
        val q = DailyQuests.forDate(today)
        assertEquals(q, DailyQuests.forDate(today))
        assertEquals(3, q.toSet().size)
        for (d in 0 until 60) {
            val qs = DailyQuests.forDate(today.plusDays(d.toLong()))
            assertFalse(QuestType.SESSION_25 in qs && QuestType.SESSION_45 in qs)
        }
        assertNotEquals(DailyQuests.forDate(today), DailyQuests.forDate(today.plusDays(1)))
    }

    @Test
    fun `quest progress reads the day's sessions`() {
        val day = DayDigest(
            sessions = listOf(
                SessionDigest(completed = true, targetMinutes = 25, pauseCount = 0, startHour = 9, blockedCount = 2),
                SessionDigest(completed = true, targetMinutes = 45, pauseCount = 1, startHour = 14, blockedCount = 0),
                SessionDigest(completed = false, targetMinutes = 60, pauseCount = 0, startHour = 8, blockedCount = 0),
            ),
            focusMinutes = 70,
            placed = 0,
        )
        assertTrue(DailyQuests.progress(QuestType.TWO_SESSIONS, day).done)
        assertTrue(DailyQuests.progress(QuestType.MORNING, day).done)
        assertTrue(DailyQuests.progress(QuestType.NO_PAUSE, day).done)
        assertTrue(DailyQuests.progress(QuestType.NOT_BLOCKED, day).done)
        assertTrue(DailyQuests.progress(QuestType.TOTAL_45, day).done)
        assertEquals(45, DailyQuests.progress(QuestType.TOTAL_45, day).shown)
        assertFalse(DailyQuests.progress(QuestType.BUILD, day).done)
    }

    @Test
    fun `chest loot follows the published odds`() {
        assertEquals(100, DriftLoot.TABLE.sumOf { DriftLoot.percent(it.first) })
        val rnd = Random(42)
        val counts = (0 until 10_000).groupingBy { DriftLoot.roll(rnd) }.eachCount()
        val shell = counts[BuildingType.SHELL] ?: 0
        val castle = counts[BuildingType.SANDCASTLE] ?: 0
        assertTrue(shell in 2_300..2_700)
        assertTrue(castle in 350..650)
    }

    @Test
    fun `level gates the shop and collected items are placed from the collection`() {
        assertEquals(PlaceCheck.LOCKED, IslandRules.checkPlace(BuildingType.WELL, 4, 4, emptyList(), emptySet(), 999, level = 4))
        assertEquals(PlaceCheck.OK, IslandRules.checkPlace(BuildingType.WELL, 4, 4, emptyList(), emptySet(), 999, level = 5))
        assertEquals(PlaceCheck.NOT_IN_COLLECTION, IslandRules.checkPlaceCollected(BuildingType.SHELL, 4, 4, emptyList(), emptySet(), 0))
        assertEquals(PlaceCheck.OK, IslandRules.checkPlaceCollected(BuildingType.SHELL, 4, 4, emptyList(), emptySet(), 1))
        // Shop buildings bought into the bag are placed from it too; the hut never is.
        assertEquals(PlaceCheck.OK, IslandRules.checkPlaceCollected(BuildingType.PALM, 4, 4, emptyList(), emptySet(), 1))
        assertEquals(PlaceCheck.NOT_PURCHASABLE, IslandRules.checkPlaceCollected(BuildingType.HUT, 4, 4, emptyList(), emptySet(), 1))
        assertEquals(0, IslandRules.removeRefund(BuildingType.SHELL))
    }
}
