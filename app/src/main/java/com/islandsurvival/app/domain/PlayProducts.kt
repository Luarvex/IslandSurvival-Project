package com.islandsurvival.app.domain

/**
 * The Google Play product ids (docs/play/billing.md). Every product is a one-time,
 * consumable in-app product, except the 島主月卡 ([MEMBERSHIP], 1.0.0): an auto-renewing
 * monthly subscription (base plan [BASE_PLAN], with the [WELCOME_OFFER] first month for new
 * subscribers). Gifting a membership to a friend stays a one-time product.
 *
 * Play can't change a one-time product's price per player, so each discount has its own
 * product: `<base>` at full price, `<base>_off75` and `<base>_off80` at 75 / 80 percent.
 * Their prices in Play Console must match [catalog].
 */
object PlayProducts {
    /** The 島主月卡 subscription (1.0.0: auto-renewing; before, a one-time 30-day product). */
    const val MEMBERSHIP = "island_membership"
    const val BASE_PLAN = "monthly"
    /**
     * 1.0.0 planned a first month at 75 percent ("welcome" offer); 1.0.1 has none: both
     * subscriptions are always full price. Kept so an old offer, if one was ever set up, is known.
     */
    const val WELCOME_OFFER = "welcome"
    const val WELCOME_PERCENT = 75
    const val GIFT_MEMBERSHIP = "gift_membership"
    const val GIFT_PASS = "gift_pass"

    /** Google Play's lowest price in Taiwan; every product, discounted ones too, must cost at least this. */
    const val MIN_PRICE_TWD = 30

    /** Every discount a product can be sold at besides full price. */
    val DISCOUNTS = listOf(75, 80)

    /** The product id for [base] at [percent] of the full price. */
    fun id(base: String, percent: Int): String = if (percent >= 100) base else "${base}_off$percent"

    /** The base id and percent of a product id ("diamonds_330_off75" → "diamonds_330", 75). */
    fun parse(productId: String): Pair<String, Int> {
        val m = Regex("^(.+)_off(\\d{2})$").find(productId) ?: return productId to 100
        return m.groupValues[1] to m.groupValues[2].toInt()
    }

    /** Every base product and its full price in NT$. */
    val catalog: Map<String, Int> by lazy {
        buildMap {
            DiamondShop.PACKS.forEach { put(it.id, it.priceTwd) }
            CoinShop.PACKS.forEach { put(it.id, it.priceTwd) }
            BundleShop.BUNDLES.forEach { put(it.productId, it.priceTwd) }
            put(MEMBERSHIP, Subscription.PRICE_TWD)
            put(MonthlyPass.PREMIUM_PRODUCT, MonthlyPass.PREMIUM_PRICE_TWD)
            put(PassSeasons.SPECIAL_PRODUCT, PassSeasons.SPECIAL_PRICE_TWD)
            put(GIFT_MEMBERSHIP, Subscription.PRICE_TWD)
            put(GIFT_PASS, MonthlyPass.PREMIUM_PRICE_TWD)
            put(Teams.TICKET_PRODUCT, Teams.TICKET_PRICE_TWD)
            put(Teams.CARD_PRODUCT, Teams.CARD_PRICE_TWD)
        }
    }

    /** Auto-renewing subscriptions (the rest are one-time products). */
    val SUBSCRIPTIONS = setOf(MEMBERSHIP, Teams.CARD_PRODUCT)

    fun isSubscription(productId: String): Boolean = productId in SUBSCRIPTIONS

    /** The subscription's first month with the [WELCOME_OFFER]. */
    fun welcomePrice(fullTwd: Int): Int = Math.round(fullTwd * WELCOME_PERCENT / 100.0).toInt()

    /** Google Play's page where the player manages (or cancels) [productId]. */
    fun manageUrl(productId: String, packageName: String): String =
        "https://play.google.com/store/account/subscriptions?sku=$productId&package=$packageName"

    /** Every product id to create in Play Console, with its price (full and discounted). A subscription has no discounted copies. */
    fun all(): List<Pair<String, Int>> = catalog.flatMap { (base, price) ->
        if (isSubscription(base)) listOf(base to price)
        else listOf(base to price) + DISCOUNTS.map { id(base, it) to Math.round(price * it / 100.0).toInt().coerceAtLeast(1) }
    }

    /** The one-time products only (what Play Console lists under 應用程式內產品). */
    fun oneTime(): List<Pair<String, Int>> = all().filter { !isSubscription(it.first) }
}
