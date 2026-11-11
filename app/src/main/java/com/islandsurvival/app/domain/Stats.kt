package com.islandsurvival.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** What a focus session was for (picked before starting; optional). */
enum class FocusTag(private val labelText: Txt) {
    STUDY(Txt("讀書", "Study")),
    WORK(Txt("工作", "Work")),
    READING(Txt("閱讀", "Reading")),
    WRITING(Txt("寫作", "Writing")),
    CREATIVE(Txt("創作", "Creative")),
    EXERCISE(Txt("運動", "Exercise")),
    CHORES(Txt("家事", "Chores")),
    OTHER(Txt("其他", "Other")),
    ;

    val label: String get() = labelText.toString()


    companion object {
        fun from(name: String?): FocusTag? = entries.firstOrNull { it.name == name }
    }
}

/** One settled session, as the statistics see it. */
data class SessionRecord(
    val startMs: Long,
    /** Focused minutes that counted (0 unless the session was completed). */
    val minutes: Int,
    val completed: Boolean,
    val tag: FocusTag? = null,
)

data class DayTotal(val day: LocalDate, val minutes: Int, val sessions: Int)

data class TagTotal(val tag: FocusTag?, val minutes: Int, val sessions: Int)

data class StatsSummary(
    /** Every day from the first to the last of the range, empty days included. */
    val days: List<DayTotal>,
    val totalMinutes: Int,
    val sessions: Int,
    val completed: Int,
    val activeDays: Int,
    val longestSession: Int,
    val byTag: List<TagTotal>,
) {
    val averagePerDay: Int get() = if (days.isEmpty()) 0 else totalMinutes / days.size
    val completionPercent: Int get() = if (sessions == 0) 0 else completed * 100 / sessions
    val bestDay: DayTotal? get() = days.filter { it.minutes > 0 }.maxWithOrNull(compareBy<DayTotal> { it.minutes }.thenBy { it.day })
}

/** Ranges the statistics page offers. */
enum class StatsRange(private val labelText: Txt, val days: Int) {
    WEEK(Txt("近 7 天", "Last 7 days"), 7),
    MONTH(Txt("近 30 天", "Last 30 days"), 30),
    QUARTER(Txt("近 12 週", "Last 12 weeks"), 84),
    ;

    val label: String get() = labelText.toString()

}

object FocusStats {
    fun dayOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    /** First day of [range] ending [today]; the 12-week view starts on a Monday so its grid lines up. */
    fun rangeStart(range: StatsRange, today: LocalDate): LocalDate = when (range) {
        StatsRange.QUARTER -> today.with(DayOfWeek.MONDAY).minusWeeks(11)
        else -> today.minusDays(range.days - 1L)
    }

    fun summarize(records: List<SessionRecord>, from: LocalDate, to: LocalDate, zone: ZoneId): StatsSummary {
        val inRange = records.filter { dayOf(it.startMs, zone) in from..to }
        val byDay = inRange.groupBy { dayOf(it.startMs, zone) }
        val n = ChronoUnit.DAYS.between(from, to).toInt() + 1
        val days = (0 until n.coerceAtLeast(0)).map { i ->
            val d = from.plusDays(i.toLong())
            val rs = byDay[d].orEmpty()
            DayTotal(d, rs.sumOf { it.minutes }, rs.size)
        }
        val byTag = inRange.groupBy { it.tag }
            .map { (tag, rs) -> TagTotal(tag, rs.sumOf { it.minutes }, rs.size) }
            .sortedWith(compareByDescending<TagTotal> { it.minutes }.thenBy { it.tag?.ordinal ?: Int.MAX_VALUE })
        return StatsSummary(
            days = days,
            totalMinutes = inRange.sumOf { it.minutes },
            sessions = inRange.size,
            completed = inRange.count { it.completed },
            activeDays = days.count { it.minutes > 0 },
            longestSession = inRange.maxOfOrNull { it.minutes } ?: 0,
            byTag = byTag,
        )
    }

    /** Heat level 0–4 for a day's minutes against the daily [goal]: none, some, half, goal, double. */
    fun heat(minutes: Int, goal: Int): Int = when {
        minutes <= 0 -> 0
        minutes * 2 < goal -> 1
        minutes < goal -> 2
        minutes < goal * 2 -> 3
        else -> 4
    }

    /** Minutes as "1 小時 25 分" / "40 分". */
    fun formatMinutes(m: Int): String = when {
        m >= 60 && m % 60 == 0 -> tr("${m / 60} 小時", "${m / 60} h")
        m >= 60 -> tr("${m / 60} 小時 ${m % 60} 分", "${m / 60} h ${m % 60} min")
        else -> tr("$m 分", "$m min")
    }
}
