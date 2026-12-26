package com.tantalum.onefinance.data.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.tantalum.onefinance.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Free-tier limits, unchanged from 1.x. */
object ProLimits {
    const val BANK_ACCOUNTS = 1
    const val INVESTMENTS = 1
    const val QUICK_ITEMS = 3
}

sealed interface PurchaseState {
    data object Idle : PurchaseState
    data object Pending : PurchaseState
    data object Purchased : PurchaseState
    data class Error(val message: String) : PurchaseState
}

interface ProRepository {
    /** True when the user owns Pro (verified by Play, or remembered from a previous verification / 1.x). */
    val isPro: Flow<Boolean>
    val price: StateFlow<String?>
    val purchaseState: StateFlow<PurchaseState>
    fun connect()
    fun launchPurchase(activity: Activity)
    fun restore()
}

/** Google Play Billing v8 implementation of the one-time "Pro" unlock (product `one_finance_pro_v2`). */
class PlayProRepository(
    context: Context,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) : ProRepository, PurchasesUpdatedListener {

    private val verified = MutableStateFlow(false)
    private val _price = MutableStateFlow<String?>(null)
    private val _state = MutableStateFlow<PurchaseState>(PurchaseState.Idle)
    private var details: ProductDetails? = null

    override val isPro: Flow<Boolean> = combine(verified, settings.settings) { v, s -> v || s.proCached }
    override val price: StateFlow<String?> = _price.asStateFlow()
    override val purchaseState: StateFlow<PurchaseState> = _state.asStateFlow()

    private val client = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    override fun connect() {
        if (client.isReady) { scope.launch { refresh() }; return }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) scope.launch { refresh() }
            }
            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private suspend fun refresh() {
        val purchases = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        )
        handle(purchases.purchasesList)
        val result = client.queryProductDetails(
            QueryProductDetailsParams.newBuilder().setProductList(
                listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(PRODUCT_ID)
                    .setProductType(BillingClient.ProductType.INAPP).build())
            ).build()
        )
        details = result.productDetailsList?.firstOrNull()
        _price.value = details?.oneTimePurchaseOfferDetails?.formattedPrice
    }

    override fun launchPurchase(activity: Activity) {
        val d = details
        if (d == null) {
            _state.value = PurchaseState.Error("Google Play is not available right now")
            connect()
            return
        }
        val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(
            listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).build())
        ).build()
        client.launchBillingFlow(activity, params)
    }

    override fun restore() = connect()

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> scope.launch { handle(purchases.orEmpty()) }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> connect()
            BillingClient.BillingResponseCode.USER_CANCELED -> _state.value = PurchaseState.Idle
            else -> _state.value = PurchaseState.Error(result.debugMessage.ifBlank { "Purchase failed (${result.responseCode})" })
        }
    }

    private suspend fun handle(purchases: List<Purchase>) {
        val pro = purchases.firstOrNull { PRODUCT_ID in it.products } ?: return
        when (pro.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                if (!pro.isAcknowledged) {
                    client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(pro.purchaseToken).build())
                }
                verified.value = true
                settings.update { it.copy(proCached = true) }
                _state.value = PurchaseState.Purchased
            }
            Purchase.PurchaseState.PENDING -> _state.value = PurchaseState.Pending
            else -> Unit
        }
    }

    companion object {
        const val PRODUCT_ID = "one_finance_pro_v2"
    }
}
