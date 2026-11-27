package com.islandsurvival.app.domain

import java.time.LocalDate

/**
 * Seasonal buildings can only be bought while their season is open. Ones already bought stay
 * in the bag and can be placed, moved or removed all year.
 */
enum class Season(private val labelText: Txt, val months: Set<Int>, private val windowText: Txt) {
    /** Winter runs from November to February. */
    WINTER(Txt("冬季", "Winter"), setOf(11, 12, 1, 2), Txt("每年 11 月到 2 月", "November to February every year")),
    ;

    val label: String get() = labelText.toString()
    val window: String get() = windowText.toString()

    fun isOpen(day: LocalDate): Boolean = day.monthValue in months
}
