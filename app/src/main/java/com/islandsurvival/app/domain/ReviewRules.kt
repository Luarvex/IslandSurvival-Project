package com.islandsurvival.app.domain

/**
 * 1.0.0: when to ask for a Google Play rating. Only after a finished focus session (a good
 * moment), once the player has finished a few, and at most once a week. Google decides on its
 * own whether the card really shows (it has its own quota), so this only limits how often we ask.
 */
object ReviewRules {
    const val COOLDOWN_DAYS = 7
    const val MIN_SESSIONS = 3
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Ask now? [lastAskedMs] is 0 when never asked; [completedSessions] counts finished focus sessions. */
    fun due(nowMs: Long, lastAskedMs: Long, completedSessions: Int): Boolean =
        completedSessions >= MIN_SESSIONS && (lastAskedMs <= 0L || nowMs - lastAskedMs >= COOLDOWN_DAYS * DAY_MS || nowMs < lastAskedMs)
}
