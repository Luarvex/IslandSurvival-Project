package com.islandrebirth.app.domain

/** Diamond packs shown in the diamond shop. Prices are placeholders in NT$ until store pricing exists. */
data class DiamondPack(val id: String, val diamonds: Int, val bonus: Int, val priceTwd: Int, val tag: String? = null) {
    val total: Int get() = diamonds + bonus
}

object DiamondShop {
    val PACKS = listOf(
        DiamondPack("diamonds_60", 60, 0, 30),
        DiamondPack("diamonds_330", 300, 30, 150),
        DiamondPack("diamonds_680", 600, 80, 300, tag = "熱門"),
        DiamondPack("diamonds_1280", 1100, 180, 590),
        DiamondPack("diamonds_3280", 2800, 480, 1490),
        DiamondPack("diamonds_6480", 5400, 1080, 2990, tag = "最划算"),
    )
}
