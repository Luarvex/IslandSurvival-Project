package com.islandsurvival.app.domain

/**
 * Hunger rises while the player is not focusing and focus feeds the island again.
 * When it reaches the cap (which grows with level), the island starves: −10 HP (scaled) every
 * 10 minutes (20 up to Lv10, 15 up to Lv20) until the player focuses. HP reaching 0 this way starts the wildfire too.
 * 1.0.0: the island's [Defense] stretches those intervals (up to 2.5× at 60%).
 *
 * Time is consumed exactly: [HungerState.updatedAtMs] only advances by the time that was
 * turned into hunger points or starvation ticks, so applying it often or rarely gives the
 * same result.
 */
data class HungerState(
    val hunger: Int = 0,
    /** Wall time up to which hunger has been applied. 0 = not started (older saves). */
    val updatedAtMs: Long = 0,
    /** Time already spent starving that has not yet cost a full tick of HP. */
    val starveCarryMs: Long = 0,
)

data class HungerTick(val state: HungerState, val hpLoss: Int)

object HungerRules {
    /** Hunger points gained per hour without focus at Lv1 (half that for subscribers). */
    const val PER_HOUR = 5
    /** Hunger removed per focused minute at Lv1. */
    const val FEED_PER_MINUTE = 2
    const val STARVE_INTERVAL_MS = 10 * 60_000L

    /**
     * Time per starving tick (1.0.0: gentler for new islands): every 20 minutes up to Lv10, every
     * 15 up to Lv20, then every [STARVE_INTERVAL_MS].
     */
    fun starveIntervalMs(level: Int): Long = when {
        level <= 10 -> 20 * 60_000L
        level <= 20 -> 15 * 60_000L
        else -> STARVE_INTERVAL_MS
    }
    const val STARVE_HP = 10

    /**
     * 1.0.0 防禦值: the island's [Defense] slows the starving ticks down (60% defense: a tick every
     * 2.5× as long), so each tick still costs the same HP but they come less often.
     */
    fun starveIntervalMs(level: Int, defensePercent: Int): Long = Defense.slowed(starveIntervalMs(level), defensePercent)

    /** Cap rises with level: Lv1 100, Lv10 190, Lv20 290, Lv100 1,090. */
    fun max(level: Int): Int = 100 + 10 * (level.coerceIn(1, Progression.MAX_LEVEL) - 1)

    /**
     * Hours from empty to starving without focus, before the level-up gifts' extra cap: 48 at
     * Lv1 up to 78 at Lv100 (0.71.1; was 20 to 30). With the extra cap a player who levelled up
     * normally lasts about 2 days at Lv1, 3 at Lv50 and 4 at Lv100 ([HUNGER_DAYS_NOTE]). The cap
     * grows much faster than this, so each point comes sooner at high levels.
     */
    fun hoursToFull(level: Int): Double = 48.0 + 30.0 * (level.coerceIn(1, Progression.MAX_LEVEL) - 1) / (Progression.MAX_LEVEL - 1)

    /** For docs and tests: roughly how long a full stomach lasts, with the level-up gifts' cap. */
    const val HUNGER_DAYS_NOTE = "Lv1 ≈ 2 days, Lv50 ≈ 3 days, Lv100 ≈ 4 days"

    /** Wall time per hunger point (12 minutes at Lv1). */
    fun msPerPoint(level: Int): Long = Math.round(hoursToFull(level) * 3_600_000.0 / max(level))

    /** Feeding and food scale with the cap, so they keep their share of it (×1 at Lv1). */
    fun scaled(amount: Int, level: Int): Int = Math.round(amount * max(level) / 100.0).toInt()

    /**
     * Brings hunger up to [nowMs]. Never moves time backwards (a clock set back just pauses it).
     * Time before [restUntilMs] (a rest ticket's day) doesn't count; [slow] halves the rate.
     */
    fun advance(s: HungerState, nowMs: Long, level: Int, restUntilMs: Long = 0, slow: Boolean = false, capBonus: Int = 0, defensePercent: Int = 0): HungerTick {
        if (s.updatedAtMs <= 0L) return HungerTick(s.copy(updatedAtMs = nowMs), 0)
        if (restUntilMs > s.updatedAtMs) {
            // Resting: skip that time entirely, starvation included.
            val resumed = s.copy(updatedAtMs = minOf(restUntilMs, nowMs), starveCarryMs = 0)
            if (restUntilMs >= nowMs) return HungerTick(resumed, 0)
            return advance(resumed, nowMs, level, 0, slow, capBonus, defensePercent)
        }
        val elapsed = nowMs - s.updatedAtMs
        if (elapsed <= 0L) return HungerTick(s, 0)
        // The pass bonus raises the cap without speeding up hunger: it is extra time.
        val msPerPoint = msPerPoint(level).let { if (slow) it * 2 else it }
        val cap = max(level) + capBonus
        val hunger = s.hunger.coerceAtMost(cap)
        val msToFull = (cap - hunger) * msPerPoint
        if (elapsed < msToFull) {
            val gained = (elapsed / msPerPoint).toInt()
            return HungerTick(
                HungerState(hunger + gained, s.updatedAtMs + gained * msPerPoint, 0),
                0,
            )
        }
        val starving = s.starveCarryMs + (elapsed - msToFull)
        val interval = starveIntervalMs(level, defensePercent)
        val ticks = starving / interval
        return HungerTick(
            HungerState(cap, nowMs, starving % interval),
            (ticks * starveHp(level)).toInt(),
        )
    }

    /** Food items lower hunger directly ([amount] at Lv1, scaled with the cap). */
    fun eat(s: HungerState, amount: Int, level: Int = 1): HungerState =
        s.copy(hunger = (s.hunger - scaled(amount, level)).coerceAtLeast(0), starveCarryMs = 0)

    /** Focus feeds the island: hunger drops ([FEED_PER_MINUTE] a minute at Lv1, scaled) and starvation stops. */
    fun feed(s: HungerState, focusedMinutes: Int, level: Int = 1): HungerState =
        if (focusedMinutes <= 0) s
        else s.copy(hunger = (s.hunger - scaled(focusedMinutes * FEED_PER_MINUTE, level)).coerceAtLeast(0), starveCarryMs = 0)

    fun starving(s: HungerState, level: Int, capBonus: Int = 0): Boolean = s.hunger >= max(level) + capBonus

    /** HP lost per starving tick: [STARVE_HP] at Lv1, scaled with max HP ([LevelScale]). */
    fun starveHp(level: Int): Int = LevelScale.hp(STARVE_HP, level).coerceAtLeast(1)

    /**
     * When, if nothing changes from [nowMs] on, the island becomes starving ([HungerOutlook.fullAtMs])
     * and when starvation would bring [hp] to 0 ([HungerOutlook.zeroHpAtMs]). Used to schedule the
     * hunger reminders; both are ≥ [nowMs].
     */
    fun outlook(s: HungerState, hp: Int, nowMs: Long, level: Int, restUntilMs: Long = 0, slow: Boolean = false, capBonus: Int = 0, defensePercent: Int = 0): HungerOutlook {
        val tick = advance(s, nowMs, level, restUntilMs, slow, capBonus, defensePercent)
        val st = tick.state
        val hpNow = (hp - tick.hpLoss).coerceAtLeast(0)
        val cap = max(level) + capBonus
        val msPerPoint = msPerPoint(level).let { if (slow) it * 2 else it }
        val fullAt: Long
        val carry: Long
        if (st.hunger >= cap) {
            fullAt = nowMs
            carry = st.starveCarryMs
        } else {
            val start = maxOf(st.updatedAtMs, restUntilMs)
            fullAt = maxOf(nowMs, start + (cap - st.hunger) * msPerPoint)
            carry = 0L
        }
        val tickHp = starveHp(level)
        val ticks = (hpNow + tickHp - 1) / tickHp
        val zeroAt = if (hpNow <= 0) fullAt else maxOf(fullAt, fullAt + ticks * starveIntervalMs(level, defensePercent) - carry)
        return HungerOutlook(fullAt, zeroAt)
    }
}

/** See [HungerRules.outlook]. */
data class HungerOutlook(val fullAtMs: Long, val zeroHpAtMs: Long)
