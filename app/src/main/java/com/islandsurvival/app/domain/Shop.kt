package com.islandsurvival.app.domain

/** Diamond packs shown in the diamond shop. Prices are placeholders in NT$ until store pricing exists. */
data class DiamondPack(val id: String, val diamonds: Int, val bonus: Int, val priceTwd: Int, val tag: Txt? = null) {
    val total: Int get() = diamonds + bonus
}

object DiamondShop {
    /** 0.32.0: same diamonds, about a quarter cheaper (NT$40 → 30 … 3,990 → 2,990). */
    val PACKS = listOf(
        // The smallest pack: NT$40, so even its first-purchase price stays at Google Play's NT$30 minimum (0.55.1).
        DiamondPack("diamonds_80", 80, 0, 40),
        DiamondPack("diamonds_330", 300, 30, 150),
        DiamondPack("diamonds_680", 600, 80, 290, tag = Txt("熱門", "Popular")),
        DiamondPack("diamonds_1280", 1100, 180, 590),
        DiamondPack("diamonds_3280", 2800, 480, 1490),
        DiamondPack("diamonds_6480", 5400, 1080, 2990, tag = Txt("最划算", "Best value")),
    )
}

/**
 * Discount on real-money purchases by how many were made before: the first one is 25% off
 * (75 折), the second 20% off (8 折), every later one full price. Applies to every paid product.
 */
object FirstPurchase {
    /** 島主月卡 members pay this percent for diamond and coin top-ups (儲值). */
    const val MEMBER_TOP_UP_PERCENT = 80

    /**
     * Percent of the full price to pay. [memberTopUp]: a 島主月卡 member buying diamonds or coins;
     * the better of the two discounts applies (they don't add up).
     */
    fun percent(paidBefore: Int, memberTopUp: Boolean = false): Int = minOf(
        when (paidBefore) {
            0 -> 75
            1 -> 80
            else -> 100
        },
        if (memberTopUp) MEMBER_TOP_UP_PERCENT else 100,
    )

    /** The price to pay, rounded to whole NT$. */
    fun price(base: Int, paidBefore: Int, memberTopUp: Boolean = false): Int =
        Math.round(base * percent(paidBefore, memberTopUp) / 100.0).toInt().coerceAtLeast(1)

    /** "首購 75 折" / "第二次 8 折" / "島主月卡 8 折", or null at full price. */
    fun label(paidBefore: Int, memberTopUp: Boolean = false): String? = when {
        paidBefore == 0 -> tr("首購 75 折", "First purchase 25% off")
        paidBefore == 1 -> tr("第二次 8 折", "Second purchase 20% off")
        memberTopUp -> tr("島主月卡 8 折", "Members 20% off")
        else -> null
    }
}
