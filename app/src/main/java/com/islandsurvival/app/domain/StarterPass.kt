package com.islandsurvival.app.domain

/**
 * 新手 14 天通行證 (1.0.0): 14 cells, one opened by every day with a finished focus session,
 * counted within [WINDOW_DAYS] days of making the island. Days 3 and 7 give buildings, day 14 an
 * exclusive one ([BuildingType.STARTER_BOAT]). Cells already opened can be claimed any time.
 */
data class StarterCell(
    val day: Int,
    val coins: Int = 0,
    val diamonds: Int = 0,
    val flags: Int = 0,
    val items: List<Pair<ShopItem, Int>> = emptyList(),
    val buildings: List<BuildingType> = emptyList(),
) {
    fun lines(): List<String> = buildList {
        buildings.forEach { add(it.label) }
        if (diamonds > 0) add(tr("鑽石 ×$diamonds", "Diamonds ×$diamonds"))
        if (coins > 0) add(tr("金幣 ×$coins", "Coins ×$coins"))
        if (flags > 0) add(tr("開拓旗 ×$flags", "Flags ×$flags"))
        items.forEach { (item, n) -> add("${item.label} ×$n") }
    }
}

data class StarterPassState(
    /** Days with a finished focus inside the window (0..14 counted). */
    val days: Int,
    val claimed: Set<Int>,
    val windowEndMs: Long,
) {
    val opened: Int get() = days.coerceAtMost(StarterPass.DAYS)
    val claimable: List<Int> get() = (1..opened).filter { it !in claimed }
    val finished: Boolean get() = claimed.size >= StarterPass.DAYS

    /** Shown while there's something left to earn or claim. */
    fun visible(nowMs: Long): Boolean = !finished && (nowMs < windowEndMs || claimable.isNotEmpty())
}

object StarterPass {
    const val DAYS = 14
    const val WINDOW_DAYS = 30L
    const val KEY = "starter14"

    val CELLS: List<StarterCell> = listOf(
        StarterCell(1, coins = 100),
        StarterCell(2, items = listOf(ShopItem.POTION_SMALL to 2)),
        StarterCell(3, coins = 100, buildings = listOf(BuildingType.LAMP)),
        StarterCell(4, coins = 150),
        StarterCell(5, items = listOf(ShopItem.FOCUS_TEA to 1)),
        StarterCell(6, diamonds = 10),
        StarterCell(7, coins = 200, buildings = listOf(BuildingType.CAPYBARA)),
        StarterCell(8, coins = 200),
        StarterCell(9, items = listOf(ShopItem.RICEBALL to 3)),
        StarterCell(10, flags = 2),
        StarterCell(11, coins = 250),
        StarterCell(12, items = listOf(ShopItem.XP_BOOK to 1)),
        StarterCell(13, diamonds = 20),
        StarterCell(14, coins = 500, diamonds = 30, buildings = listOf(BuildingType.STARTER_BOAT)),
    )

    fun cell(day: Int): StarterCell? = CELLS.getOrNull(day - 1)

    fun windowEnd(createdAtMs: Long): Long = createdAtMs + WINDOW_DAYS * 24 * 3_600_000L

    fun key(day: Int) = "$KEY:$day"

    /** Distinct local days with a finished focus between making the island and the window's end. */
    fun countDays(focusDays: Collection<java.time.LocalDate>): Int = focusDays.toSet().size
}
