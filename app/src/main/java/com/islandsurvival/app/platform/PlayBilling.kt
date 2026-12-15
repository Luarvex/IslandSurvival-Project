package com.islandsurvival.app.platform

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.islandsurvival.app.domain.PlayProducts
import com.islandsurvival.app.domain.tr
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Google Play Billing for the store build (BuildConfig.PLAY_BILLING). Every product is a
 * consumable one-time product (domain/PlayProducts.kt), except the 島主月卡 subscription, which
 * is acknowledged instead of consumed and renews by itself; each renewal is picked up by
 * [subscriptions] (the server tells its latest order and when it ends).
 *
 * A purchase is granted only after the server has checked it with Google ([verify]: the
 * verify-purchase Edge Function, which also records it in `purchases`), and consumed only
 * after that, so a purchase interrupted half way (app closed, offline) is still there the next
 * time and comes back through [unfinished].
 */
class PlayBilling(
    context: Context,
    private val activity: () -> Activity?,
    /** The signed-in account; purchases are tied to sha256 of it (the server checks). */
    private val accountId: () -> String?,
    /** Checks a purchase with the server; ok when it is real and recorded. */
    private val verify: suspend (productId: String, token: String) -> Verified,
) : BillingGateway {

    private var waiting: CompletableDeferred<Pair<BillingResult, List<Purchase>?>>? = null
    private val flow = Mutex()

    /** Purchase tokens of subscriptions seen this run: [finish] acknowledges them instead of consuming. */
    private val subscriptionTokens = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private fun typeOf(productId: String) =
        if (PlayProducts.isSubscription(productId)) BillingClient.ProductType.SUBS else BillingClient.ProductType.INAPP

    /** What the first payment of a subscription offer costs (the welcome month, or the full price). */
    private fun firstPrice(offer: ProductDetails.SubscriptionOfferDetails): Long =
        offer.pricingPhases.pricingPhaseList.firstOrNull()?.priceAmountMicros ?: Long.MAX_VALUE

    private val listener = PurchasesUpdatedListener { result, purchases -> waiting?.complete(result to purchases) }

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(listener)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    private suspend fun connect(): Boolean {
        if (client.isReady) return true
        return suspendCoroutine { cont ->
            var done = false
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (!done) { done = true; cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK) }
                }
                override fun onBillingServiceDisconnected() {
                    if (!done) { done = true; cont.resume(false) }
                }
            })
        }
    }

    override suspend fun purchase(productId: String, priceTwd: Int): PurchaseOutcome = flow.withLock {
        if (!connect()) return PurchaseOutcome.Unavailable(tr("連不上 Google Play，稍後再試", "Can't reach Google Play; try again later"))
        val details = client.queryProductDetails(
            QueryProductDetailsParams.newBuilder().setProductList(
                listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(productId).setProductType(typeOf(productId)).build()),
            ).build(),
        ).productDetailsList?.firstOrNull() ?: return PurchaseOutcome.Unavailable(tr("這個商品還沒上架", "This item isn't available yet"))
        // A subscription: Play lists only the offers this player may have; the cheapest first month wins.
        val offerToken = if (PlayProducts.isSubscription(productId)) {
            details.subscriptionOfferDetails?.minByOrNull(::firstPrice)?.offerToken
                ?: return PurchaseOutcome.Unavailable(tr("這個商品還沒上架", "This item isn't available yet"))
        } else null
        val host = activity() ?: return PurchaseOutcome.Unavailable(tr("請回到 App 再試一次", "Go back to the app and try again"))
        val wait = CompletableDeferred<Pair<BillingResult, List<Purchase>?>>()
        waiting = wait
        val launched = client.launchBillingFlow(
            host,
            BillingFlowParams.newBuilder().setProductDetailsParamsList(
                listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).apply { offerToken?.let(::setOfferToken) }.build()),
            ).apply { accountId()?.let { setObfuscatedAccountId(sha256Hex(it)) } }.build(),
        )
        if (launched.responseCode != BillingClient.BillingResponseCode.OK) {
            waiting = null
            return PurchaseOutcome.Unavailable(tr("無法開啟付款畫面（${launched.responseCode}）", "Couldn't open the payment screen (${launched.responseCode})"))
        }
        val (result, purchases) = wait.await()
        waiting = null
        when (result.responseCode) {
            BillingClient.BillingResponseCode.USER_CANCELED -> return PurchaseOutcome.Cancelled
            BillingClient.BillingResponseCode.OK -> Unit
            else -> return PurchaseOutcome.Unavailable(tr("付款沒有完成（${result.responseCode}）", "The payment didn't go through (${result.responseCode})"))
        }
        val bought = purchases?.firstOrNull { productId in it.products } ?: return PurchaseOutcome.Unavailable(tr("付款沒有完成", "The payment didn't go through"))
        if (bought.purchaseState == Purchase.PurchaseState.PENDING) {
            return PurchaseOutcome.Unavailable(tr("付款處理中，完成後下次打開 App 會自動發放", "Payment pending; it will be delivered the next time you open the app once it completes"))
        }
        if (offerToken != null) subscriptionTokens += bought.purchaseToken
        val checked = verify(productId, bought.purchaseToken)
        if (!checked.ok) {
            return PurchaseOutcome.Unavailable(tr("付款已收到，但還沒確認完成；下次打開 App 會自動發放", "Payment received but not confirmed yet; it will be delivered the next time you open the app"))
        }
        PurchaseOutcome.Success(bought.purchaseToken, checked.orderId, checked.expiresAtMs)
    }

    private fun sha256Hex(text: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    /**
     * After the product was granted: lets Play sell it again, or, for a subscription, tells Play
     * it was delivered (unacknowledged subscriptions are refunded after 3 days).
     */
    override suspend fun finish(token: String) {
        if (!connect()) return
        if (token in subscriptionTokens) {
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build())
        } else {
            client.consumePurchase(ConsumeParams.newBuilder().setPurchaseToken(token).build())
        }
    }

    override suspend fun subscriptionSteps(productIds: List<String>): Map<String, List<Int>> {
        val subs = productIds.distinct().filter(PlayProducts::isSubscription)
        if (subs.isEmpty() || !connect()) return emptyMap()
        return client.queryProductDetails(
            QueryProductDetailsParams.newBuilder().setProductList(
                subs.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.SUBS).build() },
            ).build(),
        ).productDetailsList.orEmpty().mapNotNull { d ->
            // The offer a purchase would use (the cheapest first payment: Play lists only the ones this player can have).
            val phases = d.subscriptionOfferDetails?.minByOrNull(::firstPrice)?.pricingPhases?.pricingPhaseList ?: return@mapNotNull null
            if (phases.any { it.priceCurrencyCode != "TWD" || it.billingPeriod != "P1M" }) return@mapNotNull null
            val steps = com.islandsurvival.app.domain.SubscriptionSteps.months(phases.map {
                com.islandsurvival.app.domain.SubscriptionSteps.Phase(
                    Math.round(it.priceAmountMicros / 1_000_000.0).toInt(),
                    it.billingCycleCount,
                    endless = it.recurrenceMode == ProductDetails.RecurrenceMode.INFINITE_RECURRING,
                )
            })
            if (steps.isEmpty()) null else d.productId to steps
        }.toMap()
    }

    override suspend fun prices(productIds: List<String>): Map<String, Int> {
        if (productIds.isEmpty() || !connect()) return emptyMap()
        val (subs, oneTime) = productIds.distinct().partition(PlayProducts::isSubscription)
        val inApp = oneTime.chunked(20).flatMap { ids ->
            client.queryProductDetails(
                QueryProductDetailsParams.newBuilder().setProductList(
                    ids.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.INAPP).build() },
                ).build(),
            ).productDetailsList.orEmpty().mapNotNull { d ->
                val offer = d.oneTimePurchaseOfferDetails ?: return@mapNotNull null
                if (offer.priceCurrencyCode != "TWD") return@mapNotNull null
                d.productId to Math.round(offer.priceAmountMicros / 1_000_000.0).toInt()
            }
        }
        // A subscription: what this player's first payment would be (the welcome month when Play offers it).
        val monthly = if (subs.isEmpty()) emptyList() else client.queryProductDetails(
            QueryProductDetailsParams.newBuilder().setProductList(
                subs.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.SUBS).build() },
            ).build(),
        ).productDetailsList.orEmpty().mapNotNull { d ->
            val phase = d.subscriptionOfferDetails?.minByOrNull(::firstPrice)?.pricingPhases?.pricingPhaseList?.firstOrNull() ?: return@mapNotNull null
            if (phase.priceCurrencyCode != "TWD") return@mapNotNull null
            d.productId to Math.round(phase.priceAmountMicros / 1_000_000.0).toInt()
        }
        return (inApp + monthly).toMap()
    }

    /** Paid purchases not consumed yet (interrupted before they were granted); verified first. */
    override suspend fun unfinished(): List<Pair<String, String>> {
        if (!connect()) return emptyList()
        val owned = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
        ).purchasesList
        return owned.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            .flatMap { p -> p.products.map { it to p.purchaseToken } }
            .filter { (product, token) -> !PlayProducts.isSubscription(product) && verify(product, token).ok }
    }

    /** Subscriptions Play still has (paid up, or cancelled but not over yet), each checked with the server. */
    override suspend fun subscriptions(): List<ActiveSubscription> {
        if (!connect()) return emptyList()
        val owned = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
        ).purchasesList
        return owned.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }.flatMap { p ->
            subscriptionTokens += p.purchaseToken
            p.products.mapNotNull { product ->
                val v = verify(product, p.purchaseToken)
                if (!v.ok || v.orderId == null || v.expiresAtMs == null) null
                else ActiveSubscription(product, p.purchaseToken, v.orderId, v.expiresAtMs, p.isAutoRenewing, p.isAcknowledged)
            }
        }
    }
}
