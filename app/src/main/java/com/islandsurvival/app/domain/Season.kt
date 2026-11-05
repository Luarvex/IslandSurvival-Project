package com.islandsurvival.app.domain

import java.time.LocalDate

/**
 * Seasonal buildings can only be bought while their season is open. Ones already bought stay
 * in the bag and can be placed, moved or removed all year.
 */
enum class Season(val label: String, val months: Set<Int>, val window: String) {
    /** Winter runs from November to February. */
    WINTER("冬季", setOf(11, 12, 1, 2), "每年 11 月到 2 月"),
    ;

    fun isOpen(day: LocalDate): Boolean = day.monthValue in months
}
