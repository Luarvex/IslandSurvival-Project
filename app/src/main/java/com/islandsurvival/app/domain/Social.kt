package com.islandsurvival.app.domain

import java.time.LocalDate
import java.time.ZoneId

/** What the leaderboard ranks by. */
enum class LeaderBy(val wire: String, private val labelText: Txt) {
    LEVEL("level", Txt("等級", "Level")),
    FOCUS("focus", Txt("專注時間", "Focus time")),
    /**
     * 島嶼繁榮度 (0.84.0, docs/supabase/leaderboard_prosperity.sql): buildings and land. It
     * replaces 島嶼面積 (owned tiles only), which flags saved up from quests could top.
     */
    PROSPERITY("prosperity", Txt("繁榮度", "Prosperity")),
    /** How much the 繁榮度 grew this calendar month (Taiwan time); starts again each month. */
    MONTH("month", Txt("本月成長", "This month")),
    ;

    val label: String get() = labelText.toString()
}

/** One island owner on the leaderboard ([me]: the player). */
data class LeaderRow(
    val place: Int,
    val name: String,
    val username: String?,
    val islandName: String?,
    val level: Int,
    val focusMinutes: Long,
    val me: Boolean,
    /** Owned tiles; 0 from a server without leaderboard_land.sql. */
    val land: Int = 0,
    /** 島嶼繁榮度; 0 from a server without leaderboard_prosperity.sql. */
    val prosperity: Int = 0,
    /** 繁榮度 gained this month. */
    val monthGain: Int = 0,
)

object Leaderboard {
    const val TOP = 500

    /** The main number for [by] and the one beside it, as shown on a row. */
    fun figures(r: LeaderRow, by: LeaderBy): Pair<String, String> = when (by) {
        LeaderBy.LEVEL -> "Lv ${r.level}" to FocusStats.formatMinutes(r.focusMinutes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        LeaderBy.FOCUS -> FocusStats.formatMinutes(r.focusMinutes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) to "Lv ${r.level}"
        LeaderBy.PROSPERITY -> tr("繁榮度 ${formatPoints(r.prosperity)}", "${formatPoints(r.prosperity)} pts") to Prosperity.name(Prosperity.tier(r.prosperity))
        LeaderBy.MONTH -> "+${formatPoints(r.monthGain)}" to tr("繁榮度 ${formatPoints(r.prosperity)}", "${formatPoints(r.prosperity)} pts")
    }

    private fun formatPoints(n: Int): String = "%,d".format(n)
}

/** A player's focus record as friends see it: the last [FocusShareRules.DAYS] days and totals. */
data class FocusShare(
    val days: List<DayTotal>,
    val totalMinutes: Int,
    val sessions: Int,
    val streak: Int,
    val goal: Int,
    /** When it was last shared (the server's timestamp), if known. */
    val updatedAt: String? = null,
) {
    val recentMinutes: Int get() = days.sumOf { it.minutes }
    val weekMinutes: Int get() = days.takeLast(7).sumOf { it.minutes }
    val activeDays: Int get() = days.count { it.minutes > 0 }
}

object FocusShareRules {
    const val DAYS = 30

    /** The summary shared with friends, from the player's own sessions. */
    fun build(records: List<SessionRecord>, today: LocalDate, zone: ZoneId, goal: Int): FocusShare {
        val recent = FocusStats.summarize(records, today.minusDays(DAYS - 1L), today, zone)
        return FocusShare(
            days = recent.days,
            totalMinutes = records.sumOf { it.minutes },
            sessions = records.count { it.completed },
            streak = streak(recent.days),
            goal = goal,
        )
    }

    /** Days in a row with focus, up to the last day (or the day before, when the last has none yet). */
    fun streak(days: List<DayTotal>): Int {
        val list = if (days.lastOrNull()?.minutes == 0) days.dropLast(1) else days
        return list.asReversed().takeWhile { it.minutes > 0 }.size
    }
}
