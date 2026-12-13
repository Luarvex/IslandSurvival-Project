package com.islandsurvival.app.domain

import java.time.YearMonth

/**
 * Themed months for the pass (1.0.0). The free track never changes; 豪華版 adds one limited
 * building at tiers [TIERS] (15, 30, 50) from the month's theme. Coins, diamonds, XP and flags
 * stay on the [MonthlyPass] formula, so the admin save check still knows what each tier gave.
 *
 * The month's theme comes from the server (`pass_themes`, edited on the admin site) and is
 * cached on the phone ([overrides]); without one, [builtIn] picks by calendar month, and a
 * month with no theme gives no limited buildings. A theme can come back in a later year.
 */
enum class PassTheme(val zh: String, val en: String, val buildings: List<BuildingType>) {
    NEW_YEAR("新春", "Lunar New Year", listOf(BuildingType.PASS_NY_LANTERNS, BuildingType.PASS_NY_LION, BuildingType.PASS_NY_GATE)),
    VALENTINE("情人節", "Valentine's", listOf(BuildingType.PASS_VAL_ROSES, BuildingType.PASS_VAL_SWING, BuildingType.PASS_VAL_ARCH)),
    SPRING("春日花園", "Spring Garden", listOf(BuildingType.PASS_SPRING_KITE, BuildingType.PASS_SPRING_BUNNY, BuildingType.PASS_SPRING_BLOSSOM)),
    GRADUATION("畢業季", "Graduation", listOf(BuildingType.PASS_GRAD_CAP, BuildingType.PASS_GRAD_PODIUM, BuildingType.PASS_GRAD_FLAME_TREE)),
    ;

    val title: String get() = tr(zh, en)

    companion object {
        fun from(name: String?): PassTheme? = entries.firstOrNull { it.name == name }
    }
}

/** One month's theme as the server sends it: a title and the three buildings (tiers 15, 30, 50). */
/** [buildings]: one per tier in [PassThemes.TIERS]; null leaves that tier without one (a building this version lacks). */
data class MonthTheme(val month: YearMonth, val titleZh: String, val titleEn: String, val buildings: List<BuildingType?>) {
    val title: String get() = tr(titleZh, titleEn)
}

object PassThemes {
    /** 豪華版 tiers that give the month's limited buildings, in order. */
    val TIERS = listOf(15, 30, 50)

    /** Themes from the server, by month (set from the phone's cache and after each sync). */
    @Volatile var overrides: Map<YearMonth, MonthTheme> = emptyMap()

    /** The built-in fallback: January 新春, February 情人節, March and April 春日, June 畢業季. */
    fun builtIn(month: YearMonth): MonthTheme? {
        val theme = when (month.monthValue) {
            1 -> PassTheme.NEW_YEAR
            2 -> PassTheme.VALENTINE
            3, 4 -> PassTheme.SPRING
            6 -> PassTheme.GRADUATION
            else -> return null
        }
        return MonthTheme(month, theme.zh, theme.en, theme.buildings)
    }

    fun forMonth(month: YearMonth): MonthTheme? = overrides[month] ?: builtIn(month)

    /** The limited building 豪華版 [tier] gives in [month], if any. */
    fun building(month: YearMonth, tier: Int): BuildingType? {
        val i = TIERS.indexOf(tier)
        if (i < 0) return null
        return forMonth(month)?.buildings?.getOrNull(i)
    }

    /** Every building a theme can give: never sold, earned only from the pass. */
    val ALL: Set<BuildingType> = PassTheme.entries.flatMap { it.buildings }.toSet()
}
