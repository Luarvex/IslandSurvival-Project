package com.islandsurvival.app.domain

/**
 * 1.0.0: 封印加成. Sealing apps for a focus session adds to its coins and XP: +2% for each sealed
 * app the player really used this week (at least [USED_MIN_MINUTES] on screen), at most +10%;
 * sealing every app they use most (their heavy apps) makes it +20%, the same as membership.
 * Sealing apps nobody opens gives nothing. Fixed when the session starts, and only paid when it
 * finishes without opening a sealed app, with usage access on to check that.
 */
data class SealBoost(
    val percent: Int = 0,
    /** Every heavy app was sealed (the +25% tier). */
    val allHeavy: Boolean = false,
    val sealedCount: Int = 0,
) {
    val none: Boolean get() = percent <= 0

    /** "封印加成 +25%（常用 App 全部封印）". */
    val label: String get() = tr("封印加成 +$percent%", "Seal bonus +$percent%") +
        if (allHeavy) tr("（常用 App 全部封印）", " (all your most-used apps)") else ""

    /** "15|1|5": kept with the running session. */
    fun encode(): String = "$percent|${if (allHeavy) 1 else 0}|$sealedCount"

    companion object {
        fun decode(s: String?): SealBoost? {
            val p = s?.split('|')?.takeIf { it.size == 3 } ?: return null
            val pct = p[0].toIntOrNull() ?: return null
            return SealBoost(pct.coerceIn(0, SealBonus.MAX_ALL_HEAVY), p[1] == "1", p[2].toIntOrNull() ?: 0)
        }
    }
}

object SealBonus {
    const val PER_APP = 2
    const val MAX_SOME = 10
    const val MAX_ALL_HEAVY = 20

    /** A sealed app counts when it was on screen at least this long in the last week. */
    const val USED_MIN_MINUTES = 30

    /** The week of screen time that picks the heavy apps. */
    const val WINDOW_DAYS = 7

    /** At least this much time on screen in that week to count as heavy. */
    const val HEAVY_MIN_MINUTES = 60

    /** At most this many heavy apps (the top of the list). */
    const val HEAVY_TOP = 5

    /** The player's heavy apps from each app's time on screen [usageMs] (system apps already left out), most used first. */
    fun heavyApps(usageMs: Map<String, Long>): List<String> =
        usageMs.filter { it.value >= HEAVY_MIN_MINUTES * 60_000L }
            .entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .take(HEAVY_TOP)
            .map { it.key }

    /** The apps on screen at least [USED_MIN_MINUTES] in the week ([usageMs] without system apps). */
    fun usedApps(usageMs: Map<String, Long>): Set<String> =
        usageMs.filterValues { it >= USED_MIN_MINUTES * 60_000L }.keys

    /** [used]: the apps really used this week ([usedApps]); only those count. */
    fun boost(sealed: Set<String>, heavy: List<String>, used: Set<String>): SealBoost {
        val counted = sealed.count { it in used }
        if (counted == 0) return SealBoost()
        val all = heavy.isNotEmpty() && heavy.all { it in sealed }
        val pct = if (all) MAX_ALL_HEAVY else minOf(MAX_SOME, PER_APP * counted)
        return SealBoost(pct, all, counted)
    }

    /** The heavy apps still to seal for +25%. */
    fun missing(sealed: Set<String>, heavy: List<String>): List<String> = heavy.filter { it !in sealed }
}
