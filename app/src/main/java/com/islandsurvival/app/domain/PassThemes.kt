package com.islandsurvival.app.domain

import java.time.YearMonth

/**
 * Themed months for the pass (1.0.0). The free track never changes; 豪華版 adds one limited
 * building at tiers [TIERS] (15, 30, 50) from the month's theme. Coins, diamonds, XP and flags
 * stay on the [MonthlyPass] formula, so the admin save check still knows what each tier gave.
 *
 * The month's theme comes from the server (`pass_themes`, edited on the admin site) and is
 * cached on the phone ([overrides]); without one, [builtIn] picks by calendar month (one theme
 * for every month from 1.0.0). A theme comes back the same month the next year.
 *
 * Once a building's month is over, members (島主月卡) can buy it with diamonds ([buyable],
 * [price]), except in a month whose theme gives it again.
 */
enum class PassTheme(val zh: String, val en: String, val buildings: List<BuildingType>) {
    NEW_YEAR("新春", "Lunar New Year", listOf(BuildingType.PASS_NY_LANTERNS, BuildingType.PASS_NY_LION, BuildingType.PASS_NY_GATE)),
    VALENTINE("情人節", "Valentine's", listOf(BuildingType.PASS_VAL_ROSES, BuildingType.PASS_VAL_SWING, BuildingType.PASS_VAL_ARCH)),
    SPRING("春日花園", "Spring Garden", listOf(BuildingType.PASS_SPRING_KITE, BuildingType.PASS_SPRING_BUNNY, BuildingType.PASS_SPRING_BLOSSOM)),
    GRADUATION("畢業季", "Graduation", listOf(BuildingType.PASS_GRAD_CAP, BuildingType.PASS_GRAD_PODIUM, BuildingType.PASS_GRAD_FLAME_TREE)),
    KIDS("童趣樂園", "Kids' Playland", listOf(BuildingType.PASS_KID_BALLOONS, BuildingType.PASS_KID_SLIDE, BuildingType.PASS_KID_TEACUPS)),
    MOTHER("母親節", "Mother's Day", listOf(BuildingType.PASS_MOM_CARNATION, BuildingType.PASS_MOM_TEA, BuildingType.PASS_MOM_GIFT)),
    SUMMER("夏日海灘", "Summer Beach", listOf(BuildingType.PASS_SUM_WATERMELON, BuildingType.PASS_SUM_SHAVED_ICE, BuildingType.PASS_SUM_CASTLE)),
    QIXI("七夕", "Qixi Festival", listOf(BuildingType.PASS_QX_MAGPIE, BuildingType.PASS_QX_STAR_LANTERN, BuildingType.PASS_QX_BRIDGE)),
    MID_AUTUMN("中秋", "Mid-Autumn", listOf(BuildingType.PASS_MOON_POMELO, BuildingType.PASS_MOON_BBQ, BuildingType.PASS_MOON_PAVILION)),
    HALLOWEEN("萬聖節", "Halloween", listOf(BuildingType.PASS_HW_GHOST, BuildingType.PASS_HW_CAULDRON, BuildingType.PASS_HW_JACK)),
    AUTUMN("秋日豐收", "Autumn Harvest", listOf(BuildingType.PASS_AUT_LEAVES, BuildingType.PASS_AUT_PERSIMMON, BuildingType.PASS_AUT_PERSIMMON_TREE)),
    WINTER_FEST("冬日慶典", "Winter Festival", listOf(BuildingType.PASS_DEC_TANGYUAN, BuildingType.PASS_DEC_WISH_TREE, BuildingType.PASS_DEC_COUNTDOWN)),
    ;

    val title: String get() = tr(zh, en)

    companion object {
        fun from(name: String?): PassTheme? = entries.firstOrNull { it.name == name }
    }
}

/** One month's theme as the server sends it: a title and the three buildings (tiers 15, 30, 50). */
/** [buildings]: one per tier in [PassThemes.TIERS]; null leaves that tier without one (a building this version lacks). */
data class MonthTheme(
    val month: YearMonth,
    val titleZh: String,
    val titleEn: String,
    val buildings: List<BuildingType?>,
    /** The 豪華通行證 raid the admin picked for this month (null: the built-in one, [RaidItems.forMonth]). */
    val raid: RaidKind? = null,
) {
    val title: String get() = tr(titleZh, titleEn)
}

object PassThemes {
    /** 豪華版 tiers that give the month's limited buildings, in order. */
    val TIERS = listOf(15, 30, 50)

    /** Themes from the server, by month (set from the phone's cache and after each sync). */
    @Volatile var overrides: Map<YearMonth, MonthTheme> = emptyMap()

    /** The built-in calendar, one theme a month. */
    fun builtInTheme(month: Int): PassTheme = when (month) {
        1 -> PassTheme.NEW_YEAR
        2 -> PassTheme.VALENTINE
        3 -> PassTheme.SPRING
        4 -> PassTheme.KIDS
        5 -> PassTheme.MOTHER
        6 -> PassTheme.GRADUATION
        7 -> PassTheme.SUMMER
        8 -> PassTheme.QIXI
        9 -> PassTheme.MID_AUTUMN
        10 -> PassTheme.HALLOWEEN
        11 -> PassTheme.AUTUMN
        else -> PassTheme.WINTER_FEST
    }

    fun builtIn(month: YearMonth): MonthTheme {
        val theme = builtInTheme(month.monthValue)
        return MonthTheme(month, theme.zh, theme.en, theme.buildings)
    }

    fun forMonth(month: YearMonth): MonthTheme? = overrides[month] ?: builtIn(month)

    /** The limited building 豪華版 [tier] gives in [month], if any. */
    fun building(month: YearMonth, tier: Int): BuildingType? {
        val i = TIERS.indexOf(tier)
        if (i < 0) return null
        return forMonth(month)?.buildings?.getOrNull(i)
    }

    /** Every building a theme can give: from the pass, and later from the members' shop. */
    val ALL: Set<BuildingType> = PassTheme.entries.flatMap { it.buildings }.toSet()

    // ---- 過季限定 (members' shop) ----------------------------------------------------------------

    /** The first month the pass had themes (1.0.0). */
    val FIRST_MONTH: YearMonth = YearMonth.of(2026, 12)

    /** Diamond price by the tier a building is given at: 15, 30, 50. */
    val PRICES = listOf(100, 160, 240)

    /** What a past-season building costs members, or null for one that isn't a theme building. */
    fun price(b: BuildingType): Int? =
        PassTheme.entries.firstNotNullOfOrNull { t -> t.buildings.indexOf(b).takeIf { it >= 0 }?.let { PRICES[it] } }

    fun theme(b: BuildingType): PassTheme? = PassTheme.entries.firstOrNull { b in it.buildings }

    private fun given(b: BuildingType, month: YearMonth): Boolean = forMonth(month)?.buildings?.contains(b) == true

    /** The first month [b] was in the pass, before [before]; null if it hasn't been yet. */
    fun firstShown(b: BuildingType, before: YearMonth): YearMonth? =
        generateSequence(FIRST_MONTH) { it.plusMonths(1) }.takeWhile { it < before }.firstOrNull { given(b, it) }

    /** The next month the pass gives [b], from [from] on (looks a year ahead). */
    fun nextShown(b: BuildingType, from: YearMonth): YearMonth? =
        generateSequence(from) { it.plusMonths(1) }.take(13).firstOrNull { given(b, it) }

    /** Tests pin the day the 過季限定 shop sees; null in the app. */
    @Volatile var testToday: java.time.LocalDate? = null

    /** The day that decides what the 過季限定 shop sells. */
    fun today(nowMs: Long = System.currentTimeMillis(), zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): java.time.LocalDate =
        testToday ?: java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()

    /** Members can buy [b] now: its month has been, and this month's pass isn't giving it. */
    fun buyable(b: BuildingType, today: java.time.LocalDate): Boolean {
        val now = YearMonth.from(today)
        return price(b) != null && !given(b, now) && firstShown(b, now) != null
    }
}
