package com.islandrebirth.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Focus cycles (番茄鐘): several sessions of the same length with a break between them.
 * [done] sessions are finished; while [breakUntilMs] > 0 the player is on the break before
 * round [done] + 1. A session that isn't completed ends the cycle.
 */
data class FocusCycle(
    val rounds: Int,
    val minutes: Int,
    val breakMinutes: Int,
    val done: Int = 0,
    val breakUntilMs: Long = 0,
) {
    /** 1-based number of the round that comes next (or is running). */
    val nextRound: Int get() = done + 1
    val onBreak: Boolean get() = breakUntilMs > 0

    fun breakLeftMs(nowMs: Long): Long = (breakUntilMs - nowMs).coerceAtLeast(0)
}

object CycleRules {
    /** 1 = no cycle. */
    val ROUND_OPTIONS = listOf(1, 2, 3, 4)
    val BREAK_OPTIONS = listOf(5, 10, 15)
    const val DEFAULT_BREAK = 5

    fun start(rounds: Int, minutes: Int, breakMinutes: Int): FocusCycle? =
        if (rounds <= 1) null else FocusCycle(rounds.coerceAtMost(ROUND_OPTIONS.max()), minutes, breakMinutes)

    /**
     * A round just settled. Completed with rounds left: the break starts. Completed on the last
     * round, or not completed at all: the cycle is over (null).
     */
    fun afterSession(c: FocusCycle, completed: Boolean, nowMs: Long): FocusCycle? {
        if (!completed) return null
        val done = c.done + 1
        if (done >= c.rounds) return null
        return c.copy(done = done, breakUntilMs = nowMs + c.breakMinutes * 60_000L)
    }

    /** The next round starts: the break is over. */
    fun nextRoundStarted(c: FocusCycle): FocusCycle = c.copy(breakUntilMs = 0)

    /** Text for a break countdown: "4:05". */
    fun formatLeft(ms: Long): String {
        val s = (ms + 999) / 1000
        return "${s / 60}:${"%02d".format(s % 60)}"
    }
}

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
        minutesToday == 0 -> "今天還沒專注，花 $goal 分鐘就能達成目標"
        else -> "今天還差 ${goal - minutesToday} 分鐘就達成目標"
    }

    fun dayOf(nowMs: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
}
