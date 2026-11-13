package com.islandsurvival.app.domain

import kotlin.math.abs

enum class FocusStatus {
    RUNNING,
    PAUSED,

    /** Reached the target with verifiable monotonic time. */
    COMPLETED,

    /** User gave up. */
    ABANDONED,

    /** User used the emergency exit (no HP penalty, no rewards). */
    EMERGENCY,

    /** Reached the target, but the device rebooted mid-session so time can't be fully verified. */
    UNVERIFIED;

    val isActive: Boolean get() = this == RUNNING || this == PAUSED
    val isTerminal: Boolean get() = !isActive
}

data class PauseInterval(val startWallMs: Long, val endWallMs: Long)

data class FocusSession(
    val id: Long = 0,
    val targetMinutes: Int,
    val status: FocusStatus,
    val wallStartMs: Long,
    val elapsedStartMs: Long,
    val bootCount: Int,
    /** Sum of all closed pauses. */
    val pausedTotalMs: Long = 0,
    val pauseCount: Int = 0,
    val pauseStartElapsedMs: Long? = null,
    val pauseStartWallMs: Long? = null,
    /** Closed pauses in wall time, used to exclude them from violation checks. */
    val pauses: List<PauseInterval> = emptyList(),
    val endWallMs: Long? = null,
    val activeMsAtEnd: Long? = null,
    val crossedReboot: Boolean = false,
    val clockChanged: Boolean = false,
    val emergencyReason: String? = null,
) {
    val targetMs: Long get() = targetMinutes * 60_000L
}

object FocusRules {
    const val MAX_PAUSES = 2
    const val PAUSE_BUDGET_MS = 5 * 60_000L
    const val CLOCK_DRIFT_TOLERANCE_MS = 2 * 60_000L
    val PRESET_MINUTES = listOf(15, 25, 30, 45, 60, 90, 120, 180)
    const val MAX_MINUTES = 180

    /** [FocusSession.emergencyReason] of a session that failed because a sealed app was used anyway. */
    const val SEALED_PREFIX = "sealed:"

    fun sealedAppLabel(s: FocusSession): String? = s.emergencyReason?.takeIf { it.startsWith(SEALED_PREFIX) }?.removePrefix(SEALED_PREFIX)
}

/**
 * Pure focus-timer state machine.
 *
 * Elapsed time is never counted down tick by tick: every value is derived from the stored
 * anchors (monotonic + wall + boot count) and a fresh [TimeReading]. That makes the timer
 * immune to process death and lets it be reconstructed after a restart.
 */
object FocusEngine {

    fun start(targetMinutes: Int, now: TimeReading): FocusSession {
        require(targetMinutes in 1..FocusRules.MAX_MINUTES) { "targetMinutes out of range: $targetMinutes" }
        return FocusSession(
            targetMinutes = targetMinutes,
            status = FocusStatus.RUNNING,
            wallStartMs = now.wallMs,
            elapsedStartMs = now.elapsedMs,
            bootCount = now.bootCount,
        )
    }

    /** True while the monotonic anchor is still valid (no reboot since start). */
    fun sameBoot(s: FocusSession, now: TimeReading): Boolean {
        if (s.crossedReboot) return false
        if (now.elapsedMs < s.elapsedStartMs) return false
        return if (s.bootCount >= 0 && now.bootCount >= 0) s.bootCount == now.bootCount else true
    }

    fun pauseBudgetLeftMs(s: FocusSession): Long =
        (FocusRules.PAUSE_BUDGET_MS - s.pausedTotalMs).coerceAtLeast(0)

    fun canPause(s: FocusSession): Boolean =
        s.status == FocusStatus.RUNNING && s.pauseCount < FocusRules.MAX_PAUSES && pauseBudgetLeftMs(s) > 0

    private fun rawOpenPauseMs(s: FocusSession, now: TimeReading): Long {
        if (s.status != FocusStatus.PAUSED) return 0
        val raw = if (sameBoot(s, now) && s.pauseStartElapsedMs != null) {
            now.elapsedMs - s.pauseStartElapsedMs
        } else {
            now.wallMs - (s.pauseStartWallMs ?: now.wallMs)
        }
        return raw.coerceAtLeast(0)
    }

    /** Length of the currently open pause, capped by the remaining pause budget. */
    fun openPauseMs(s: FocusSession, now: TimeReading): Long =
        rawOpenPauseMs(s, now).coerceAtMost(pauseBudgetLeftMs(s))

    private fun rawActiveMs(s: FocusSession, now: TimeReading): Long {
        val total = if (sameBoot(s, now)) now.elapsedMs - s.elapsedStartMs else now.wallMs - s.wallStartMs
        return (total - s.pausedTotalMs - openPauseMs(s, now)).coerceAtLeast(0)
    }

    /** Focused (non-paused) time so far, capped at the target. */
    fun activeMs(s: FocusSession, now: TimeReading): Long =
        if (s.status.isTerminal) s.activeMsAtEnd ?: 0 else rawActiveMs(s, now).coerceAtMost(s.targetMs)

    fun remainingMs(s: FocusSession, now: TimeReading): Long =
        (s.targetMs - activeMs(s, now)).coerceAtLeast(0)

    /** How much longer the current pause can last before it auto-resumes (0 when running). */
    fun pauseLeftNowMs(s: FocusSession, now: TimeReading): Long =
        if (s.status == FocusStatus.PAUSED) (pauseBudgetLeftMs(s) - openPauseMs(s, now)).coerceAtLeast(0) else 0

    /** Time until the session would complete if left alone (a running pause included). */
    fun projectedEndInMs(s: FocusSession, now: TimeReading): Long =
        if (s.status.isActive) pauseLeftNowMs(s, now) + remainingMs(s, now) else 0

    /**
     * Brings a stored session up to date: detects reboot / clock changes, auto-resumes a pause
     * whose budget ran out, and completes the session when the target is reached.
     */
    fun normalize(s: FocusSession, now: TimeReading): FocusSession {
        if (s.status.isTerminal) return s
        var cur = s
        if (!cur.crossedReboot && !sameBoot(cur, now)) {
            cur = cur.copy(crossedReboot = true)
        }
        if (sameBoot(cur, now) && !cur.clockChanged) {
            val drift = (now.wallMs - cur.wallStartMs) - (now.elapsedMs - cur.elapsedStartMs)
            if (abs(drift) > FocusRules.CLOCK_DRIFT_TOLERANCE_MS) cur = cur.copy(clockChanged = true)
        }
        if (cur.status == FocusStatus.PAUSED && rawOpenPauseMs(cur, now) >= pauseBudgetLeftMs(cur)) {
            cur = closePause(cur, pauseBudgetLeftMs(cur))
        }
        val raw = rawActiveMs(cur, now)
        if (raw >= cur.targetMs) {
            val overshoot = raw - cur.targetMs
            return cur.copy(
                status = if (cur.crossedReboot) FocusStatus.UNVERIFIED else FocusStatus.COMPLETED,
                endWallMs = now.wallMs - overshoot,
                activeMsAtEnd = cur.targetMs,
            )
        }
        return cur
    }

    fun pause(s: FocusSession, now: TimeReading): FocusSession {
        val n = normalize(s, now)
        if (!canPause(n)) return n
        return n.copy(
            status = FocusStatus.PAUSED,
            pauseCount = n.pauseCount + 1,
            pauseStartElapsedMs = now.elapsedMs,
            pauseStartWallMs = now.wallMs,
        )
    }

    fun resume(s: FocusSession, now: TimeReading): FocusSession {
        val n = normalize(s, now)
        if (n.status != FocusStatus.PAUSED) return n
        return closePause(n, openPauseMs(n, now))
    }

    fun abandon(s: FocusSession, now: TimeReading): FocusSession = end(s, now, FocusStatus.ABANDONED, null)

    /** The player chose to use a sealed app from the shield: the session fails (like giving up). */
    fun failForSealedApp(s: FocusSession, now: TimeReading, appLabel: String): FocusSession =
        end(s, now, FocusStatus.ABANDONED, FocusRules.SEALED_PREFIX + appLabel)

    /** A stopwatch run (星期一礦坑) stopped by the player: done, with the time focused so far. */
    fun finish(s: FocusSession, now: TimeReading): FocusSession {
        val n = normalize(s, now)
        return end(n, now, if (n.crossedReboot) FocusStatus.UNVERIFIED else FocusStatus.COMPLETED, null)
    }

    fun emergencyExit(s: FocusSession, now: TimeReading, reason: String): FocusSession =
        end(s, now, FocusStatus.EMERGENCY, reason)

    private fun end(s: FocusSession, now: TimeReading, status: FocusStatus, reason: String?): FocusSession {
        var n = normalize(s, now)
        if (n.status.isTerminal) return n
        if (n.status == FocusStatus.PAUSED) n = closePause(n, openPauseMs(n, now))
        val active = rawActiveMs(n, now).coerceAtMost(n.targetMs)
        return n.copy(status = status, endWallMs = now.wallMs, activeMsAtEnd = active, emergencyReason = reason)
    }

    private fun closePause(s: FocusSession, durationMs: Long): FocusSession {
        val startWall = s.pauseStartWallMs ?: return s.copy(status = FocusStatus.RUNNING)
        return s.copy(
            status = FocusStatus.RUNNING,
            pausedTotalMs = s.pausedTotalMs + durationMs,
            pauseStartElapsedMs = null,
            pauseStartWallMs = null,
            pauses = s.pauses + PauseInterval(startWall, startWall + durationMs),
        )
    }
}
