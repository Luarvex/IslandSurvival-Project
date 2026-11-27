package com.islandsurvival.app.platform

import java.util.UUID

sealed interface PurchaseOutcome {
    /** Paid; [token] is the store's purchase token, used to grant the product exactly once. */
    data class Success(val token: String) : PurchaseOutcome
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
}

/**
 * Test build: the confirmation dialog stands in for the payment sheet, and confirming grants
 * the product directly. Nothing is charged.
 */
object MockBilling : BillingGateway {
    override suspend fun purchase(productId: String, priceTwd: Int): PurchaseOutcome =
        PurchaseOutcome.Success("mock-$productId-${UUID.randomUUID()}")
}
