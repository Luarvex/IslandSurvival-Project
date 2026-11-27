package com.islandsurvival.app.domain

/**
 * 度假模式 (0.71.1): while it is on, the island doesn't get hungry, and the app shows only the
 * vacation page (end the vacation, nothing else: no focus, building or rewards), so it can't be
 * used to play on without hunger.
 *
 * Kept in the player row as a rest that never ends ([PlayerState.restUntilMs] = [ON]): hunger
 * already skips rest time everywhere (HungerRules.advance, the settlement, the reminders'
 * outlook), it goes with the cloud save and backups, and needs no new column. Ending it sets the
 * rest to end now, so hunger carries on from there; the vacation time is never counted.
 */
object VacationRules {
    /** 9999-12-31: "until the player ends it". */
    const val ON: Long = 253_402_300_799_000L

    fun on(restUntilMs: Long): Boolean = restUntilMs >= ON

    /**
     * Ending: hunger brought up to [nowMs] through the vacation (so none of it counts), then the
     * rest ends now.
     */
    fun end(p: PlayerState, nowMs: Long): PlayerState {
        val level = Progression.levelFor(p.xp)
        val paused = HungerRules.advance(p.hunger, nowMs, level, ON, capBonus = p.hungerCapBonus).state
        return p.copy(hunger = paused, restUntilMs = nowMs)
    }
}

val PlayerState.onVacation: Boolean get() = VacationRules.on(restUntilMs)
