package com.islandsurvival.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The optional evening reminder ("今天還差 N 分鐘"), off by default. */
object EveningReminder {
    const val DEFAULT_MINUTE = 21 * 60

    /** The next time the reminder should fire at [minuteOfDay], strictly after [nowMs]. */
    fun nextAt(nowMs: Long, minuteOfDay: Int, zone: ZoneId): Long {
        val now = Instant.ofEpochMilli(nowMs).atZone(zone)
        var at = now.toLocalDate().atStartOfDay(zone).plusMinutes(minuteOfDay.toLong())
        if (!at.isAfter(now)) at = now.toLocalDate().plusDays(1).atStartOfDay(zone).plusMinutes(minuteOfDay.toLong())
        return at.toInstant().toEpochMilli()
    }

    /** What to say, or null when there is nothing to remind (goal reached, or a vacation day). */
    fun message(minutesToday: Int, goal: Int, vacation: Boolean): String? = when {
        vacation -> null
        minutesToday >= goal -> null
        minutesToday == 0 -> tr("今天還沒專注，花 $goal 分鐘就能達成目標", "No focus yet today: $goal minutes reaches your goal")
        else -> tr("今天還差 ${goal - minutesToday} 分鐘就達成目標", "${goal - minutesToday} more minutes to reach today’s goal")
    }

    fun dayOf(nowMs: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
}

/** The day-2 reminder's time: [HOUR] o'clock on the day after the island was made. */
object Day2Reminder {
    const val HOUR = 19

    fun at(createdAtMs: Long, zone: java.time.ZoneId): Long =
        java.time.Instant.ofEpochMilli(createdAtMs).atZone(zone).toLocalDate().plusDays(1)
            .atTime(HOUR, 0).atZone(zone).toInstant().toEpochMilli()
}
