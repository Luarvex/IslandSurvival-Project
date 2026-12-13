package com.islandsurvival.app.domain

/**
 * Bundles: a fixed mix of coins, diamonds, flags, rest tickets and items for one price.
 * The price is not set by hand: see [BundlePricing]. [limit] caps how many times one island can
 * buy it (null = no cap).
 */
data class Bundle(
    val id: String,
    val name: Txt,
    val blurb: Txt,
    val coins: Int = 0,
    val diamonds: Int = 0,
    val flags: Int = 0,
    val restTickets: Int = 0,
    val items: List<Pair<ShopItem, Int>> = emptyList(),
    val limit: Int? = null,
    val tag: Txt? = null,
) {
    /** What the player gets, one line each, in display order. */
    val contents: List<String>
        get() = buildList {
            if (coins > 0) add(tr("金幣 ×${"%,d".format(coins)}", "Coins ×${"%,d".format(coins)}"))
            if (diamonds > 0) add(tr("鑽石 ×$diamonds", "Diamonds ×$diamonds"))
            if (flags > 0) add(tr("開拓旗 ×$flags", "Flags ×$flags"))
            if (restTickets > 0) add(tr("休息券 ×$restTickets", "Rest tickets ×$restTickets"))
            items.forEach { (item, n) -> add("${item.label} ×$n") }
        }

    /** The ledger reason recorded for each purchase; counting them enforces [limit]. */
    val ledgerReason: String get() = "BUNDLE_$id"

    /** Everything except diamonds, valued at shop prices in coins. */
    val coinValue: Int
        get() = coins + flags * ShopItem.FLAG.coinCost + restTickets * ShopItem.REST_TICKET.coinCost +
            items.sumOf { (item, n) -> item.coinCost * n }

    val priceTwd: Int get() = BundlePricing.price(this)
}

/**
 * Bundle price = what the contents would cost through the top-up shop, × [DISCOUNT]:
 * coin value (shop prices) at the base coin pack's NT$ per coin, plus diamonds at the base
 * diamond pack's NT$ per diamond, then rounded to the nearest NT$5.
 */
object BundlePricing {
    const val DISCOUNT = 0.8

    fun twdPerCoin(): Double = CoinShop.PACKS.first().let { it.priceTwd.toDouble() / it.total }

    fun twdPerDiamond(): Double = DiamondShop.PACKS.first().let { it.priceTwd.toDouble() / it.total }

    /** NT$ the contents are worth at top-up prices, before the discount. */
    fun fullValue(bundle: Bundle): Double = bundle.coinValue * twdPerCoin() + bundle.diamonds * twdPerDiamond()

    fun price(bundle: Bundle): Int = (Math.round(fullValue(bundle) * DISCOUNT / 5.0) * 5).toInt().coerceAtLeast(5)
}

/**
 * Ten bundles whose prices climb step by step (each about 1.2–1.8× the one before, NT$40 → 1,240),
 * so there is no big jump anywhere along the list. Prices still come from the contents
 * ([BundlePricing]); the contents were chosen to land on that ladder.
 */
object BundleShop {
    val BUNDLES = listOf(
        Bundle(
            "bundle_pouch", Txt("小小補給袋", "Little Supply Pouch"), Txt("一點金幣和食物，墊墊肚子", "A few coins and snacks to tide you over"),
            coins = 300,
            items = listOf(ShopItem.POTION_SMALL to 1, ShopItem.RICEBALL to 2),
        ),
        Bundle(
            "bundle_starter", Txt("新手禮包", "Starter Pack"), Txt("剛上島的第一份補給", "Your first supplies on the island"),
            coins = 100, diamonds = 10, flags = 3,
            items = listOf(ShopItem.POTION_SMALL to 2, ShopItem.RICEBALL to 3),
            limit = 1, tag = Txt("限購 1 次", "Limit 1"),
        ),
        Bundle(
            "bundle_survival", Txt("生存補給包", "Survival Kit"), Txt("HP 和飢餓都顧好", "Keeps HP and hunger in check"),
            items = listOf(ShopItem.POTION_MEDIUM to 2, ShopItem.BENTO to 2, ShopItem.FIRE_CHARM to 1, ShopItem.FULLNESS_PILL to 1),
        ),
        Bundle(
            "bundle_explorer", Txt("開拓者禮包", "Explorer Pack"), Txt("一口氣把島擴大", "Grow your island in one go"),
            coins = 400, flags = 8,
            items = listOf(ShopItem.FERTILIZER_SMALL to 2, ShopItem.FLAG_COUPON to 1),
        ),
        Bundle(
            "bundle_focus", Txt("專注衝刺包", "Focus Sprint Pack"), Txt("考試週、趕報告的好夥伴", "A study buddy for exam week and deadlines"),
            coins = 1_000,
            items = listOf(
                ShopItem.FOCUS_TEA to 2, ShopItem.XP_BOOK to 2, ShopItem.COIN_MAGNET to 1, ShopItem.GRIT_BADGE to 1,
                ShopItem.VACATION_TICKET to 1,
            ),
            tag = Txt("熱門", "Popular"),
        ),
        Bundle(
            "bundle_daily", Txt("日常補給箱", "Daily Supply Box"), Txt("金幣、鑽石和一點好運", "Coins, diamonds and a little luck"),
            coins = 2_700, diamonds = 30, restTickets = 1,
            items = listOf(ShopItem.CAKE to 1, ShopItem.LUCKY_CLOVER to 1, ShopItem.VACATION_TICKET to 1),
        ),
        Bundle(
            "bundle_rebuild", Txt("焦土重建包", "Rebuild Pack"), Txt("大火過後，很快把島救回來", "Save your island fast after a fire"),
            coins = 1_900, diamonds = 60,
            items = listOf(ShopItem.FERTILIZER_MEDIUM to 3, ShopItem.FERTILIZER_LARGE to 2, ShopItem.POTION_LARGE to 2, ShopItem.ELIXIR to 2),
        ),
        Bundle(
            "bundle_winter", Txt("暖冬禮包", "Warm Winter Pack"), Txt("冬天的暖心補給，吃飽睡好", "Cozy winter supplies: eat well, sleep well"),
            coins = 3_700, diamonds = 90, restTickets = 2,
            items = listOf(
                ShopItem.CAKE to 3, ShopItem.BENTO to 3, ShopItem.FULLNESS_PILL to 2, ShopItem.VITALITY_DEW to 2,
                ShopItem.VACATION_TICKET to 2,
            ),
            tag = Txt("冬日", "Winter"),
        ),
        Bundle(
            "bundle_gems", Txt("鑽石寶箱", "Diamond Chest"), Txt("一次補足鑽石，買鑽石建築剛好", "Diamonds for a diamond building in one go"),
            coins = 2_900, diamonds = 900,
            items = listOf(ShopItem.MINER_LAMP to 1, ShopItem.LUCKY_CLOVER to 1, ShopItem.GUARD_SHIELD to 1),
        ),
        Bundle(
            "bundle_deluxe", Txt("豪華島主禮包", "Deluxe Island Pack"), Txt("金幣、鑽石、旗子和珍貴道具一次到位", "Coins, diamonds, flags and rare items, all at once"),
            coins = 5_000, diamonds = 600, flags = 10,
            items = listOf(
                ShopItem.FIRE_CHARM to 2, ShopItem.ELIXIR to 3, ShopItem.GUARD_SHIELD to 1, ShopItem.MINER_LAMP to 1,
                ShopItem.POTION_MEDIUM to 1, ShopItem.VACATION_TICKET to 3,
            ),
            tag = Txt("最豪華", "Most deluxe"),
        ),
    )

    fun byId(id: String): Bundle? = BUNDLES.firstOrNull { it.id == id }

    fun canBuy(bundle: Bundle, bought: Int): Boolean = bundle.limit == null || bought < bundle.limit
}
