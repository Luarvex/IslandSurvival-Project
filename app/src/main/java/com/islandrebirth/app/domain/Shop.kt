package com.islandrebirth.app.domain

/** Diamond packs shown in the diamond shop. Prices are placeholders in NT$ until store pricing exists. */
data class DiamondPack(val id: String, val diamonds: Int, val bonus: Int, val priceTwd: Int, val tag: String? = null) {
    val total: Int get() = diamonds + bonus
}

object DiamondShop {
    /** 0.19.0: same diamonds, prices about 1.3× (NT$30 → 40 … 2,990 → 3,990). */
    val PACKS = listOf(
        DiamondPack("diamonds_60", 60, 0, 40),
        DiamondPack("diamonds_330", 300, 30, 190),
        DiamondPack("diamonds_680", 600, 80, 390, tag = "熱門"),
        DiamondPack("diamonds_1280", 1100, 180, 790),
        DiamondPack("diamonds_3280", 2800, 480, 1990),
        DiamondPack("diamonds_6480", 5400, 1080, 3990, tag = "最划算"),
    )
}
