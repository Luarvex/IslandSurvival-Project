package com.islandsurvival.app.domain

/**
 * The Google Play product ids (docs/play/billing.md). Every product is a one-time,
 * consumable in-app product, including the 30-day 島主月卡, so it can be bought again.
 *
 * Play can't change a one-time product's price per player, so each discount has its own
 * product: `<base>` at full price, `<base>_off75` and `<base>_off80` at 75 / 80 percent.
 * Their prices in Play Console must match [catalog].
 */
object PlayProducts {
    const val MEMBERSHIP = "membership_monthly"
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
        }
    }

    /** Every product id to create in Play Console, with its price (full and discounted). */
    fun all(): List<Pair<String, Int>> = catalog.flatMap { (base, price) ->
        listOf(base to price) + DISCOUNTS.map { id(base, it) to Math.round(price * it / 100.0).toInt().coerceAtLeast(1) }
    }
}
