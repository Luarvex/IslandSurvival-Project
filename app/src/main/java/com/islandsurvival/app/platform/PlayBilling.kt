package com.islandsurvival.app.platform

import android.app.Activity
import android.content.Context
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
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Google Play Billing for the store build (BuildConfig.PLAY_BILLING). Every product is a
 * consumable one-time product (domain/PlayProducts.kt).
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
    /** Checks a purchase with the server; true when it is real and recorded. */
    private val verify: suspend (productId: String, token: String) -> Boolean,
) : BillingGateway {

    private var waiting: CompletableDeferred<Pair<BillingResult, List<Purchase>?>>? = null
    private val flow = Mutex()

    private val listener = PurchasesUpdatedListener { result, purchases -> waiting?.complete(result to purchases) }

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(listener)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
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
        if (!connect()) return PurchaseOutcome.Unavailable("連不上 Google Play，稍後再試")
        val details = client.queryProductDetails(
            QueryProductDetailsParams.newBuilder().setProductList(
                listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(productId).setProductType(BillingClient.ProductType.INAPP).build()),
            ).build(),
        ).productDetailsList?.firstOrNull() ?: return PurchaseOutcome.Unavailable("這個商品還沒上架")
        val host = activity() ?: return PurchaseOutcome.Unavailable("請回到 App 再試一次")
        val wait = CompletableDeferred<Pair<BillingResult, List<Purchase>?>>()
        waiting = wait
        val launched = client.launchBillingFlow(
            host,
            BillingFlowParams.newBuilder().setProductDetailsParamsList(
                listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build()),
            ).apply { accountId()?.let { setObfuscatedAccountId(sha256Hex(it)) } }.build(),
        )
        if (launched.responseCode != BillingClient.BillingResponseCode.OK) {
            waiting = null
            return PurchaseOutcome.Unavailable("無法開啟付款畫面（${launched.responseCode}）")
        }
        val (result, purchases) = wait.await()
        waiting = null
        when (result.responseCode) {
            BillingClient.BillingResponseCode.USER_CANCELED -> return PurchaseOutcome.Cancelled
            BillingClient.BillingResponseCode.OK -> Unit
            else -> return PurchaseOutcome.Unavailable("付款沒有完成（${result.responseCode}）")
        }
        val bought = purchases?.firstOrNull { productId in it.products } ?: return PurchaseOutcome.Unavailable("付款沒有完成")
        if (bought.purchaseState == Purchase.PurchaseState.PENDING) {
            return PurchaseOutcome.Unavailable("付款處理中，完成後下次打開 App 會自動發放")
        }
        if (!verify(productId, bought.purchaseToken)) {
            return PurchaseOutcome.Unavailable("付款已收到，但還沒確認完成；下次打開 App 會自動發放")
        }
        PurchaseOutcome.Success(bought.purchaseToken)
    }

    private fun sha256Hex(text: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    /** After the product was granted: lets Play sell it again. */
    override suspend fun finish(token: String) {
        if (!connect()) return
        client.consumePurchase(ConsumeParams.newBuilder().setPurchaseToken(token).build())
    }

    override suspend fun prices(productIds: List<String>): Map<String, Int> {
        if (productIds.isEmpty() || !connect()) return emptyMap()
        return productIds.distinct().chunked(20).flatMap { ids ->
            client.queryProductDetails(
                QueryProductDetailsParams.newBuilder().setProductList(
                    ids.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.INAPP).build() },
                ).build(),
            ).productDetailsList.orEmpty().mapNotNull { d ->
                val offer = d.oneTimePurchaseOfferDetails ?: return@mapNotNull null
                if (offer.priceCurrencyCode != "TWD") return@mapNotNull null
                d.productId to Math.round(offer.priceAmountMicros / 1_000_000.0).toInt()
            }
        }.toMap()
    }

    /** Paid purchases not consumed yet (interrupted before they were granted); verified first. */
    override suspend fun unfinished(): List<Pair<String, String>> {
        if (!connect()) return emptyList()
        val owned = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
        ).purchasesList
        return owned.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            .flatMap { p -> p.products.map { it to p.purchaseToken } }
            .filter { (product, token) -> verify(product, token) }
    }
}
