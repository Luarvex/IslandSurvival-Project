package com.islandrebirth.app.domain

/**
 * Bundles: a fixed mix of coins, diamonds, flags, rest tickets and items for one price.
 * [limit] caps how many times one island can buy it (null = no cap).
 */
data class Bundle(
    val id: String,
    val name: String,
    val blurb: String,
    val priceTwd: Int,
    val coins: Int = 0,
    val diamonds: Int = 0,
    val flags: Int = 0,
    val restTickets: Int = 0,
    val items: List<Pair<ShopItem, Int>> = emptyList(),
    val limit: Int? = null,
    val tag: String? = null,
) {
    /** What the player gets, one line each, in display order. */
    val contents: List<String>
        get() = buildList {
            if (coins > 0) add("金幣 ×${"%,d".format(coins)}")
            if (diamonds > 0) add("鑽石 ×$diamonds")
            if (flags > 0) add("開拓旗 ×$flags")
            if (restTickets > 0) add("休息券 ×$restTickets")
            items.forEach { (item, n) -> add("${item.label} ×$n") }
        }

    /** The ledger reason recorded for each purchase; counting them enforces [limit]. */
    val ledgerReason: String get() = "BUNDLE_$id"
}

object BundleShop {
    val BUNDLES = listOf(
        Bundle(
            "bundle_starter", "新手禮包", "剛上島的第一份補給",
            priceTwd = 30, coins = 1_500, diamonds = 30, flags = 3, restTickets = 1,
            items = listOf(ShopItem.POTION_SMALL to 2, ShopItem.RICEBALL to 3),
            limit = 1, tag = "限購 1 次",
        ),
        Bundle(
            "bundle_explorer", "開拓者禮包", "一口氣把島擴大",
            priceTwd = 90, coins = 2_000, flags = 8,
            items = listOf(ShopItem.FERTILIZER_SMALL to 2, ShopItem.FLAG_COUPON to 1),
        ),
        Bundle(
            "bundle_focus", "專注衝刺包", "考試週、趕報告的好夥伴",
            priceTwd = 120, coins = 3_000,
            items = listOf(ShopItem.FOCUS_TEA to 2, ShopItem.XP_BOOK to 2, ShopItem.COIN_MAGNET to 1, ShopItem.GRIT_BADGE to 1),
            tag = "熱門",
        ),
        Bundle(
            "bundle_survival", "生存補給包", "HP 和飢餓都顧好",
            priceTwd = 60,
            items = listOf(ShopItem.POTION_MEDIUM to 3, ShopItem.BENTO to 3, ShopItem.FIRE_CHARM to 1, ShopItem.FULLNESS_PILL to 1),
        ),
        Bundle(
            "bundle_daily", "日常補給箱", "便宜又實用的小補給",
            priceTwd = 45, coins = 2_500, diamonds = 20, restTickets = 1,
            items = listOf(ShopItem.CAKE to 1, ShopItem.LUCKY_CLOVER to 1),
        ),
        Bundle(
            "bundle_deluxe", "豪華島主禮包", "金幣、鑽石、旗子和珍貴道具一次到位",
            priceTwd = 390, coins = 20_000, diamonds = 600, flags = 10,
            items = listOf(ShopItem.FIRE_CHARM to 2, ShopItem.ELIXIR to 3, ShopItem.GUARD_SHIELD to 1, ShopItem.MINER_LAMP to 1),
            tag = "最豪華",
        ),
    )

    fun byId(id: String): Bundle? = BUNDLES.firstOrNull { it.id == id }

    fun canBuy(bundle: Bundle, bought: Int): Boolean = bundle.limit == null || bought < bundle.limit
}
