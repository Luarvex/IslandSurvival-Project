package com.islandsurvival.app.platform

import java.util.UUID

sealed interface PurchaseOutcome {
    /**
     * Paid; [token] is the store's purchase token, used to grant the product exactly once. For a
     * subscription, [orderId] is its latest order (a renewal is a new order on the same token)
     * and [expiresAtMs] when the paid month ends.
     */
    data class Success(val token: String, val orderId: String? = null, val expiresAtMs: Long? = null) : PurchaseOutcome
    data object Cancelled : PurchaseOutcome
    data class Unavailable(val reason: String) : PurchaseOutcome
}

/** Payment boundary. Google Play Billing plugs in here when the game is published. */
interface BillingGateway {
    suspend fun purchase(productId: String, priceTwd: Int): PurchaseOutcome

    /** Called once the product of a [PurchaseOutcome.Success] has been granted. */
    suspend fun finish(token: String) {}

    /** Purchases paid but never granted (product id to token), to grant now. */
    suspend fun unfinished(): List<Pair<String, String>> = emptyList()

    /**
     * 1.0.0: what the store charges now for [productIds], in whole NT$ (only products it sells
     * in NT$). A price lowered in Play Console shows in the shop as a sale.
     */
    suspend fun prices(productIds: List<String>): Map<String, Int> = emptyMap()

    /**
     * 1.0.7: what each monthly subscription in [productIds] costs month by month for this player,
     * from the first month up to the regular price (the last one), e.g. [68, 72, 90] for an
     * introductory offer of 75% then 80%. Only monthly offers in NT$.
     */
    suspend fun subscriptionSteps(productIds: List<String>): Map<String, List<Int>> = emptyMap()

    /** 1.0.0: the store's active subscriptions (checked with the server), to grant each renewal once. */
    suspend fun subscriptions(): List<ActiveSubscription> = emptyList()
}

/** The server's answer about a store purchase. */
data class Verified(val ok: Boolean, val orderId: String? = null, val expiresAtMs: Long? = null) {
    companion object {
        val NO = Verified(false)
    }
}

/**
 * A subscription Google Play still has for this player: its latest paid order, when that month
 * ends, and whether it will renew (false once cancelled; it still lasts until [expiresAtMs]).
 */
data class ActiveSubscription(
    val productId: String,
    val token: String,
    val orderId: String,
    val expiresAtMs: Long,
    val autoRenewing: Boolean,
    /** Play was told it was delivered ([BillingGateway.finish]). */
    val acknowledged: Boolean = true,
)

/**
 * Test build: the confirmation dialog stands in for the payment sheet, and confirming grants
 * the product directly. Nothing is charged.
 */
object MockBilling : BillingGateway {
    override suspend fun purchase(productId: String, priceTwd: Int): PurchaseOutcome =
        PurchaseOutcome.Success("mock-$productId-${UUID.randomUUID()}")
}
