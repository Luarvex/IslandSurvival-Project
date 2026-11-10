package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VillageTest {
    @Test
    fun `stalls fill their till while the player focuses`() {
        assertEquals(0, HarvestRules.after(0, 60, 0)) // no stalls, nothing
        assertEquals(12, HarvestRules.after(0, 60, 1))
        assertEquals(36, HarvestRules.after(0, 60, 3))
        assertEquals(60, HarvestRules.after(50, 120, 1)) // capped per stall
        assertEquals(10, HarvestRules.after(10, 0, 1))
        // A stall moved away doesn't take coins already in the till.
        assertEquals(80, HarvestRules.after(80, 10, 1))
    }

    @Test
    fun `islanders move in with houses and ask for something new each day`() {
        assertEquals(listOf(Islander.FISHER), Islander.livingWith(1))
        assertEquals(Islander.CARPENTER, Islander.next(3))
        assertNull(Islander.next(100))
        assertEquals(Islander.entries.size, Islander.livingWith(100).size)
        val day = LocalDate.of(2026, 11, 5)
        for (who in Islander.entries) {
            val q = Islander.requestFor(who, day)
            assertFalse(q in DailyQuests.forDate(day))
            assertEquals(q, Islander.requestFor(who, day)) // same all day
        }
        // Portraits: 12×12 and all different.
        assertTrue(Islander.entries.all { it.art.size == 12 && it.art.all { r -> r.length == 12 } })
        assertEquals(Islander.entries.size, Islander.entries.map { it.art }.toSet().size)
    }

    @Test
    fun `achievements are reached by their own metric and claimed once`() {
        val s = AchievementStats(minutes = 75, sessions = 3, bestStreak = 3, level = 2, land = 25, collection = 12)
        assertTrue(AchievementRules.reached(Achievement.MINUTES_1, s))
        assertFalse(AchievementRules.reached(Achievement.MINUTES_2, s))
        assertEquals(0.5f, AchievementRules.progress(Achievement.SESSIONS_2, s.copy(sessions = 5)))
        val claimable = AchievementRules.claimable(s, setOf(Achievement.SESSIONS_1.key))
        assertEquals(
            listOf(Achievement.MINUTES_1, Achievement.STREAK_1, Achievement.COLLECTION_1),
            claimable,
        )
        assertEquals(Achievement.entries.size, Achievement.entries.map { it.key }.toSet().size)
        assertEquals(Achievement.entries.size, Achievement.entries.map { it.title }.toSet().size)
    }

    @Test
    fun `twenty more achievements, four on each of five new counts, harder as they go`() {
        val added = listOf(
            AchievementMetric.LONG_SESSIONS, AchievementMetric.BUILDINGS, AchievementMetric.ANIMALS,
            AchievementMetric.CUSTOMERS, AchievementMetric.QUESTS,
        )
        assertEquals(50, Achievement.entries.size)
        for (m in added) {
            val tier = Achievement.entries.filter { it.metric == m }
            assertEquals(4, tier.size)
            assertTrue(tier.zipWithNext().all { (a, b) -> a.target < b.target && a.coins < b.coins })
        }
        val s = AchievementStats(longSessions = 1, buildings = 10, animals = 5, customers = 99, quests = 10)
        val got = AchievementRules.claimable(s, emptySet())
        assertEquals(
            listOf(Achievement.LONG_1, Achievement.BUILDINGS_1, Achievement.ANIMALS_1, Achievement.ANIMALS_2, Achievement.CUSTOMERS_1, Achievement.QUESTS_1),
            got,
        )
    }
}
