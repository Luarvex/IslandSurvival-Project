package com.islandsurvival.app.domain

import java.time.DayOfWeek
import java.time.LocalDate

/** 1.0.0: last week in one card on 今日 (Monday to Wednesday), with a picture to share. */
data class WeeklyRecap(
    val weekStart: LocalDate,
    val minutes: Int,
    val sessions: Int,
    val focusDays: Int,
    val bestDay: DayOfWeek?,
    val bestMinutes: Int,
    val placed: Int,
    val previousMinutes: Int,
) {
    val weekEnd: LocalDate get() = weekStart.plusDays(6)

    /** Change against the week before, in percent; null when that week had nothing to compare. */
    val changePercent: Int? get() =
        if (previousMinutes <= 0) null else ((minutes - previousMinutes) * 100.0 / previousMinutes).let { Math.round(it).toInt() }

    val hoursText: String get() = WeeklyRecaps.hours(minutes)

    val range: String get() = "${weekStart.monthValue}/${weekStart.dayOfMonth} – ${weekEnd.monthValue}/${weekEnd.dayOfMonth}"

    /** One line for the card and the picture. */
    val headline: String get() {
        val change = changePercent
        return when {
            change == null -> tr("新的開始！上週專注了 $hoursText", "A fresh start: $hoursText of focus last week")
            change >= 10 -> tr("比前一週多了 $change%，繼續保持！", "$change% more than the week before. Keep it up!")
            change <= -10 -> tr("比前一週少了 ${-change}%，這週再加油", "${-change}% less than the week before. This week's a new one")
            else -> tr("和前一週差不多，很穩定", "About the same as the week before: steady")
        }
    }
}

object WeeklyRecaps {
    /** The card shows on the first [SHOW_DAYS] days of the week (Monday to Wednesday). */
    const val SHOW_DAYS = 3

    fun showing(today: LocalDate): Boolean = today.dayOfWeek.value <= SHOW_DAYS

    /** The Monday of the week the recap is about. */
    fun lastWeek(today: LocalDate): LocalDate = WeeklyGoals.weekStart(today).minusDays(7)

    /** Null when nothing was focused last week (no card). */
    fun build(weekStart: LocalDate, last: WeekDigest, previous: WeekDigest): WeeklyRecap? {
        val done = last.sessions.filter { it.completed }
        val minutes = done.sumOf { it.effectiveMinutes }
        if (minutes <= 0) return null
        val perDay = done.groupBy { it.day }.mapValues { (_, s) -> s.sumOf { it.effectiveMinutes } }
        val best = perDay.maxWithOrNull(compareBy<Map.Entry<LocalDate, Int>> { it.value }.thenBy { -it.key.toEpochDay() })
        return WeeklyRecap(
            weekStart = weekStart,
            minutes = minutes,
            sessions = done.size,
            focusDays = perDay.count { it.value > 0 },
            bestDay = best?.key?.dayOfWeek,
            bestMinutes = best?.value ?: 0,
            placed = last.placed,
            previousMinutes = previous.sessions.filter { it.completed }.sumOf { it.effectiveMinutes },
        )
    }

    fun hours(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> tr("$m 分鐘", "$m min")
            m == 0 -> tr("$h 小時", "$h h")
            else -> tr("$h 小時 $m 分", "$h h $m min")
        }
    }

    fun dayName(d: DayOfWeek): String = when (d) {
        DayOfWeek.MONDAY -> tr("星期一", "Monday")
        DayOfWeek.TUESDAY -> tr("星期二", "Tuesday")
        DayOfWeek.WEDNESDAY -> tr("星期三", "Wednesday")
        DayOfWeek.THURSDAY -> tr("星期四", "Thursday")
        DayOfWeek.FRIDAY -> tr("星期五", "Friday")
        DayOfWeek.SATURDAY -> tr("星期六", "Saturday")
        DayOfWeek.SUNDAY -> tr("星期日", "Sunday")
    }
}
