package com.islandsurvival.app.domain

/**
 * 1.0.0: a card on 今日 asking a player who plays without an account to sign in with Google,
 * so the island is backed up. Only once the island is worth keeping ([MIN_LEVEL]), and
 * 之後再說 hides it for [SNOOZE_DAYS].
 */
object GuestBackupRules {
    const val MIN_LEVEL = 3
    const val SNOOZE_DAYS = 14
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun show(signedIn: Boolean, cloudConfigured: Boolean, level: Int, snoozedAtMs: Long, nowMs: Long): Boolean =
        !signedIn && cloudConfigured && level >= MIN_LEVEL &&
            (snoozedAtMs <= 0L || nowMs - snoozedAtMs >= SNOOZE_DAYS * DAY_MS || nowMs < snoozedAtMs)
}
