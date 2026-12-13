package com.islandsurvival.app.domain

import com.islandsurvival.app.platform.CloudClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class PassSeasonsTest {
    @After fun reset() { PassSeasons.server = emptyList() }

    private val zone = ZoneOffset.ofHours(8)
    private val day = LocalDate.of(2026, 12, 12) // a Saturday
    private fun at(h: Int, m: Int = 0) = LocalDateTime.of(day, java.time.LocalTime.of(h, m))
    private fun season(vararg rules: PassRule) = PassSeasons.monthly(YearMonth.of(2026, 12), zone).copy(rules = rules.toList())

    @Test
    fun `the built-in rules give what the monthly pass always gave`() {
        val s = PassSeasons.monthly(YearMonth.of(2026, 12), zone)
        assertEquals(50, s.tiers)
        assertEquals(MonthlyPass.free(7, YearMonth.of(2026, 12)), s.gift(7, false))
        assertEquals(PassGift(), s.gift(51, false))
        // 45 minutes → 9 steps of 5 → 27; the old key format (focus:<day>:<session>).
        val a = PassRulesEngine.focus(s, PassFocus(at(9), 45), 7, emptyList(), 45) { 0 }
        assertEquals(listOf(PassAward("focus", 27, "focus:$day:7")), a)
        // Up to 200 a day.
        assertEquals(10, PassRulesEngine.focus(s, PassFocus(at(20), 60), 8, emptyList(), 400) { 190 }.sumOf { it.points })
        assertEquals(listOf(PassAward("quest", 15, "quest:$day:FOCUS")), PassRulesEngine.event(s, PassRuleKind.QUEST, at(10), day, "FOCUS") { 0 })
        assertEquals("quest:$day:all", PassRulesEngine.event(s, PassRuleKind.ALL_QUESTS, at(10), day, "all") { 0 }.single().source)
        assertEquals(200, s.focusCap(day))
    }

    @Test
    fun `several rules add up, each in its own hours and days`() {
        val s = season(
            PassRule("f", PassRuleKind.FOCUS_RATE, minutes = 10, points = 5),
            PassRule("night", PassRuleKind.FOCUS_RATE, minutes = 10, points = 5, fromHour = 22, toHour = 2),
            PassRule("long", PassRuleKind.SESSION_BONUS, minutes = 60, points = 30),
            PassRule("first", PassRuleKind.FIRST_FOCUS, points = 10),
            PassRule("wkend", PassRuleKind.BONUS_PERCENT, percent = 50, days = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
        )
        // A 60-minute morning session: 30 (every 10 min) + 30 (60-minute session) + 10 (first) = 70, +50% on Saturday.
        val morning = PassRulesEngine.focus(s, PassFocus(at(9), 60), 1, emptyList(), 60) { 0 }
        assertEquals(mapOf("f" to 30, "long" to 30, "first" to 10, "wkend" to 35), morning.associate { it.ruleId to it.points })
        // 23:00: the night rule counts only the night's sessions; first focus was already given.
        val given = mapOf("f" to 30, "first" to 10, "wkend" to 35)
        val night = PassRulesEngine.focus(s, PassFocus(at(23), 20), 2, listOf(PassFocus(at(9), 60)), 80) { given[it] ?: 0 }
        assertEquals(mapOf("f" to 10, "night" to 10, "wkend" to 10), night.associate { it.ruleId to it.points })
        // Weekdays don't get the weekend bonus; the night window wraps past midnight.
        assertTrue(PassRule("x", PassRuleKind.FOCUS_RATE, fromHour = 22, toHour = 2).at(at(1)))
        assertTrue(!PassRule("x", PassRuleKind.FOCUS_RATE, fromHour = 22, toHour = 2).at(at(3)))
        assertTrue(!s.rules.last().onDay(day.plusDays(2)))
        assertEquals(0, s.focusCap(day)) // no cap
    }

    @Test
    fun `quests, weekly goals and the daily open, with an all-points bonus and date limits`() {
        val s = season(
            PassRule("q", PassRuleKind.QUEST, points = 20),
            PassRule("open", PassRuleKind.DAILY_OPEN, points = 5, from = day, to = day),
            PassRule("bonus", PassRuleKind.BONUS_PERCENT, percent = 100, allPoints = true, cap = 30),
        )
        assertEquals(listOf(PassAward("q", 20, "q:$day:FOCUS"), PassAward("bonus", 20, "bonus:$day:quest-FOCUS")),
            PassRulesEngine.event(s, PassRuleKind.QUEST, at(10), day, "FOCUS") { 0 })
        assertEquals(10, PassRulesEngine.event(s, PassRuleKind.QUEST, at(11), day, "STEPS") { if (it == "bonus") 20 else 0 }.single { it.ruleId == "bonus" }.points)
        assertEquals(5, PassRulesEngine.event(s, PassRuleKind.DAILY_OPEN, at(8), day, "open") { 30 }.sumOf { it.points })
        assertTrue(PassRulesEngine.event(s, PassRuleKind.DAILY_OPEN, at(8).plusDays(1), day.plusDays(1), "open") { 0 }.isEmpty())
        assertTrue(PassRulesEngine.event(s, PassRuleKind.WEEKLY_GOAL, at(8), day, "LONG") { 0 }.isEmpty())
    }

    @Test
    fun `the server's passes - a monthly one with more tiers and a special one`() {
        val json = """
        [{"key":"2026-12","kind":"monthly","title_zh":"聖誕通行證","title_en":"Christmas pass","tiers":3,"points_per_tier":80,
          "free":[{"coins":100},{"items":{"POTION_SMALL":2}},{"buildings":{"BENCH":1,"HUT":1,"NOPE":1}}],
          "rules":[{"id":"focus","kind":"focus_rate","minutes":5,"points":4,"cap":240},{"id":"BAD ID","kind":"quest","points":1},{"id":"zz","kind":"nope"}]},
         {"key":"2027-01","kind":"monthly","tiers":60},
         {"key":"sp-anniv","kind":"special","title_zh":"一週年慶","starts_at":"2026-12-10T00:00:00+08:00","ends_at":"2026-12-20T00:00:00+08:00",
          "tiers":2,"has_premium":true,"free":[{"diamonds":5},{"flags":1}],"premium":[{"xp":100,"maxHp":99},{"coins":999}],
          "rules":[{"id":"open","kind":"daily_open","points":10,"days":[6,7],"from_hour":8,"to_hour":12,"label":"週末早上打開"}],"note":"一起慶祝"},
         {"key":"sp-nofree","kind":"special","starts_at":"2026-12-10T00:00:00+08:00","ends_at":"2026-12-20T00:00:00+08:00","title_zh":"x"}]
        """
        val list = CloudClient.parsePassSeasons(json, zone)
        assertEquals(listOf("2026-12", "sp-anniv"), list.map { it.key }) // 60 tiers without rewards, and a special one without rewards, are dropped
        PassSeasons.server = list
        val dec = PassSeasons.monthly(YearMonth.of(2026, 12), zone)
        assertEquals("聖誕通行證", dec.titleZh)
        assertEquals(3, dec.tiers)
        assertEquals(3, dec.tier(10_000))
        assertEquals(PassGift(coins = 100), dec.gift(1, false))
        assertEquals(listOf(BuildingType.BENCH), dec.gift(3, false).buildings)
        // No deluxe list: the formula's deluxe rewards.
        assertEquals(MonthlyPass.premium(2, YearMonth.of(2026, 12)), dec.gift(2, true))
        assertEquals(listOf("focus"), dec.rules.map { it.id })
        val sp = PassSeasons.find("sp-anniv")!!
        assertTrue(sp.special && sp.hasPremium)
        assertEquals(20, sp.gift(1, true).maxHp) // clamped
        assertEquals("週末早上打開", sp.rules.single().describe())
        assertEquals(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), sp.rules.single().days)
        assertEquals("一起慶祝", sp.noteZh)
        val inside = at(9).atZone(zone).toInstant().toEpochMilli()
        assertEquals(listOf("2026-12", "sp-anniv"), PassSeasons.earning(inside, zone).map { it.key })
        val after = LocalDateTime.of(2026, 12, 22, 9, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(listOf("2026-12"), PassSeasons.earning(after, zone).map { it.key })
        assertEquals(listOf("sp-anniv"), PassSeasons.shown(after).map { it.key }) // still claimable for a week
        assertTrue(PassSeasons.shown(after + 7 * 86_400_000L).isEmpty())
        assertNull(PassSeasons.find("sp-gone"))
        assertNotNull(PassSeasons.find("2027-03")) // months not set use the built-in pass
        assertTrue(CloudClient.parsePassSeasons("oops").isEmpty())
    }
}
