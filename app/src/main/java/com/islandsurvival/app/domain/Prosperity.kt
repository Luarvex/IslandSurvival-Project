package com.islandsurvival.app.domain

import kotlin.math.roundToInt
import kotlin.math.sqrt

/** What a 繁榮等級 gives every completed focus session. */
data class ProsperityBonus(val coinPercent: Int = 0, val xpPercent: Int = 0, val healPercent: Int = 0) {
    val none: Boolean get() = coinPercent == 0 && xpPercent == 0 && healPercent == 0
}

/**
 * 島嶼繁榮度 (0.84.0): every building on the island and every tile of land adds points; the
 * score gives a 繁榮等級 with lasting bonuses, and the leaderboard ranks by it (and by how much
 * it grew this month).
 *
 * A building is worth about the square root of its price, so a few costly pieces don't drown
 * out a well-filled island: a 5-coin path is 1, a 3,000-coin house 27, a 40,000-coin palace 100.
 * Diamonds count as [COINS_PER_DIAMOND] coins. Pieces that are earned, not sold, have set values.
 */
object Prosperity {
    const val LAND_POINTS = 5
    const val COINS_PER_DIAMOND = 150

    /** Daily chest finds (貝殼, 海星…). */
    const val DRIFT_POINTS = 10

    /** Streak milestones and friendship gifts. */
    const val MILESTONE_POINTS = 40

    private val DRIFT = setOf(
        BuildingType.SHELL, BuildingType.STARFISH, BuildingType.CRAB,
        BuildingType.BOTTLE, BuildingType.FLAG, BuildingType.SANDCASTLE,
    )

    /** What one [type] on the island adds (the owner's hut adds nothing). */
    fun points(type: BuildingType): Int = when {
        type == BuildingType.HUT -> 0
        type in DRIFT -> DRIFT_POINTS
        !type.purchasable -> MILESTONE_POINTS
        else -> {
            val coins = maxOf(type.cost, type.diamondCost * COINS_PER_DIAMOND)
            (sqrt(coins.toDouble()) / 2).roundToInt().coerceAtLeast(1)
        }
    }

    fun score(buildings: List<BuildingType>, ownedTiles: Int): Int =
        buildings.sumOf { points(it) } + ownedTiles.coerceAtLeast(0) * LAND_POINTS

    /** Score needed for each 繁榮等級, from 0. */
    val THRESHOLDS = listOf(0, 100, 300, 600, 1_000, 1_500, 2_200, 3_000, 4_000, 5_500, 7_500)
    val MAX_TIER: Int get() = THRESHOLDS.size - 1

    private val NAMES = listOf(
        Txt("荒島", "Bare isle"), Txt("小聚落", "Hamlet"), Txt("漁村", "Fishing village"), Txt("村莊", "Village"),
        Txt("小鎮", "Small town"), Txt("市集小鎮", "Market town"), Txt("港口城鎮", "Harbour town"), Txt("繁華城鎮", "Busy town"),
        Txt("島嶼之都", "Island capital"), Txt("傳說之島", "Legendary isle"), Txt("海上樂園", "Ocean paradise"),
    )

    fun tier(score: Int): Int = THRESHOLDS.indexOfLast { score >= it }.coerceAtLeast(0)

    fun name(tier: Int): String = NAMES[tier.coerceIn(0, MAX_TIER)].toString()

    /** Score for the next 繁榮等級; null at the top. */
    fun nextAt(score: Int): Int? = THRESHOLDS.getOrNull(tier(score) + 1)

    /** Coins and XP +2% a level; completion HP +10% at levels 3, 6 and 9. */
    fun bonus(tier: Int): ProsperityBonus {
        val t = tier.coerceIn(0, MAX_TIER)
        return ProsperityBonus(coinPercent = 2 * t, xpPercent = 2 * t, healPercent = 10 * (t / 3))
    }

    fun bonusFor(buildings: List<BuildingType>, ownedTiles: Int): ProsperityBonus = bonus(tier(score(buildings, ownedTiles)))

    /** "金幣 +10%、經驗 +10%、專注回復 HP +10%"; empty for none. */
    fun describe(b: ProsperityBonus): String = listOfNotNull(
        tr("金幣 +${b.coinPercent}%", "coins +${b.coinPercent}%").takeIf { b.coinPercent > 0 },
        tr("經驗 +${b.xpPercent}%", "XP +${b.xpPercent}%").takeIf { b.xpPercent > 0 },
        tr("專注回復 HP +${b.healPercent}%", "focus HP back +${b.healPercent}%").takeIf { b.healPercent > 0 },
    ).joinToString(tr("、", ", "))
}
