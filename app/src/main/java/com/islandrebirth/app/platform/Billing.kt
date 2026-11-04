package com.islandrebirth.app.platform

import com.islandrebirth.app.domain.DiamondPack

sealed interface PurchaseOutcome {
    /** Paid; [token] is the store's purchase token, used to grant the diamonds exactly once. */
    data class Success(val token: String) : PurchaseOutcome
    data object Cancelled : PurchaseOutcome
    data class Unavailable(val reason: String) : PurchaseOutcome
}

/** Payment boundary. The test build has no store integration yet; Google Play Billing plugs in here. */
interface BillingGateway {
    suspend fun purchase(pack: DiamondPack): PurchaseOutcome
}

object NoBilling : BillingGateway {
    override suspend fun purchase(pack: DiamondPack): PurchaseOutcome =
        PurchaseOutcome.Unavailable("測試版尚未開放付款，不會扣款。正式上架後會改用 Google Play 付款。")
}
