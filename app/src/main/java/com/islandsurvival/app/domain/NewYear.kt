package com.islandsurvival.app.domain

import java.time.LocalDate

/**
 * 1.0.15: the 2027 new-year animation. It plays once, the first time the game is opened (or is
 * on screen) on 2027-01-01 by the phone's clock, and never again: not on 1-2, not on later new
 * years. All that day fireworks go off over the island too ([fireworks]). Holidays' 新年快樂
 * card on 今日 is separate and stays.
 */
object NewYear2027 {
    val DAY: LocalDate = LocalDate.of(2027, 1, 1)

    /** The year it counts down from and the year it rolls to. */
    const val FROM = 2026
    const val TO = 2027

    /** Show it now: it's [DAY] and it hasn't been seen yet. */
    fun show(today: LocalDate, seen: Boolean): Boolean = today == DAY && !seen

    /** Fireworks over the island: all of [DAY], before and after the animation. */
    fun fireworks(today: LocalDate): Boolean = today == DAY
}
