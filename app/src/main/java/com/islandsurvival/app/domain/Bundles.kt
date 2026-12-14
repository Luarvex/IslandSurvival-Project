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
    /** 1.0.0: sold only in this season's months (null = all year). */
    val season: BundleSeason? = null,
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

    /**
     * The Google Play product. 1.0.0: the four seasonal bundles share one, [BundleShop.SEASONAL_PRODUCT]
     * (same price); which contents it gives depends on the date. [id] stays per bundle, for the ledger.
     */
    val productId: String get() = if (season != null) BundleShop.SEASONAL_PRODUCT else id

    /** The ledger reason recorded for each purchase; counting them enforces [limit]. */
    val ledgerReason: String get() = "BUNDLE_$id"

    /** Everything except diamonds, valued at shop prices in coins. */
    val coinValue: Int
        get() = coins + flags * ShopItem.FLAG.coinCost + restTickets * ShopItem.REST_TICKET.coinCost +
            items.sumOf { (item, n) -> item.coinCost * n }

    val priceTwd: Int get() = BundlePricing.price(this)

    /** On the shop shelf on [day]: all-year bundles always, seasonal ones in their months. */
    fun onSale(day: java.time.LocalDate): Boolean = season?.isOpen(day) ?: true
}

/**
 * 1.0.0: the four seasonal bundles, one on sale at a time (Taiwan's usual seasons: spring is
 * March to May and so on). Separate from [Season], whose winter buildings run November to February.
 */
enum class BundleSeason(val months: Set<Int>, private val labelText: Txt, private val windowText: Txt) {
    SPRING(setOf(3, 4, 5), Txt("春季限定", "Spring only"), Txt("每年 3～5 月", "March to May every year")),
    SUMMER(setOf(6, 7, 8), Txt("夏季限定", "Summer only"), Txt("每年 6～8 月", "June to August every year")),
    AUTUMN(setOf(9, 10, 11), Txt("秋季限定", "Autumn only"), Txt("每年 9～11 月", "September to November every year")),
    WINTER(setOf(12, 1, 2), Txt("冬季限定", "Winter only"), Txt("每年 12～2 月", "December to February every year")),
    ;

    val label: Txt get() = labelText
    val window: String get() = windowText.toString()

    fun isOpen(day: java.time.LocalDate): Boolean = day.monthValue in months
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
 * Ten bundles on sale at a time whose prices climb step by step (each about 1.2–1.8× the one
 * before, NT$40 → 1,160), so there is no big jump anywhere along the list. 1.0.0: the NT$655 slot
 * is one of four seasonal bundles ([BundleSeason]). Prices still come from the contents
 * ([BundlePricing]); the contents were chosen to land on that ladder.
 */
object BundleShop {
    /** The one Play product for whichever seasonal bundle is on sale ([Bundle.productId]). */
    const val SEASONAL_PRODUCT = "bundle_season"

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
        // The four seasonal bundles all cost the same (NT$655) and only one is on sale at a time,
        // so the shelf always shows ten bundles climbing in price.
        Bundle(
            "bundle_spring", Txt("春耕禮包", "Spring Planting Pack"), Txt("春天播種、開墾新地，島一起長大", "Sow, clear new land and grow the island this spring"),
            coins = 4_300, diamonds = 90, flags = 4,
            items = listOf(
                ShopItem.FERTILIZER_MEDIUM to 2, ShopItem.LUCKY_CLOVER to 2, ShopItem.XP_BOOK to 2, ShopItem.BENTO to 3,
                ShopItem.VACATION_TICKET to 1,
            ),
            tag = BundleSeason.SPRING.label, season = BundleSeason.SPRING,
        ),
        Bundle(
            "bundle_summer", Txt("盛夏禮包", "Midsummer Pack"), Txt("暑假衝刺念書，也防著乾熱的野火", "Study through the summer break and keep wildfires away"),
            coins = 4_000, diamonds = 90,
            items = listOf(
                ShopItem.FIRE_CHARM to 2, ShopItem.FOCUS_TEA to 3, ShopItem.VITALITY_DEW to 1, ShopItem.POTION_MEDIUM to 2,
                ShopItem.VACATION_TICKET to 2,
            ),
            tag = BundleSeason.SUMMER.label, season = BundleSeason.SUMMER,
        ),
        Bundle(
            "bundle_autumn", Txt("秋收禮包", "Autumn Harvest Pack"), Txt("豐收的季節，金幣多收一點", "Harvest time: bring in extra coins"),
            coins = 4_500, diamonds = 90, restTickets = 1,
            items = listOf(
                ShopItem.COIN_MAGNET to 2, ShopItem.COIN_BOOST to 2, ShopItem.CAKE to 3, ShopItem.BENTO to 3,
                ShopItem.LUCKY_CLOVER to 1,
            ),
            tag = BundleSeason.AUTUMN.label, season = BundleSeason.AUTUMN,
        ),
        Bundle(
            "bundle_winter", Txt("暖冬禮包", "Warm Winter Pack"), Txt("冬天的暖心補給，吃飽睡好", "Cozy winter supplies: eat well, sleep well"),
            coins = 3_700, diamonds = 90, restTickets = 2,
            items = listOf(
                ShopItem.CAKE to 3, ShopItem.BENTO to 3, ShopItem.FULLNESS_PILL to 2, ShopItem.VITALITY_DEW to 2,
                ShopItem.VACATION_TICKET to 2,
            ),
            tag = BundleSeason.WINTER.label, season = BundleSeason.WINTER,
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

    /** What the shop shows on [day]: every all-year bundle plus this season's one. */
    fun onSale(day: java.time.LocalDate): List<Bundle> = BUNDLES.filter { it.onSale(day) }

    /** The seasonal bundle on sale on [day]: what [SEASONAL_PRODUCT] gives then. */
    fun seasonal(day: java.time.LocalDate): Bundle = BUNDLES.single { it.season?.isOpen(day) == true }

    fun canBuy(bundle: Bundle, bought: Int): Boolean = bundle.limit == null || bought < bundle.limit
}
