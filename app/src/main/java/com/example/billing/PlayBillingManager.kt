package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PlayBillingConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    UNAVAILABLE,
    DISCONNECTED
}

data class PlayBillingUiState(
    val connectionState: PlayBillingConnectionState = PlayBillingConnectionState.IDLE,
    val productId: String = PlayBillingManager.PRODUCT_ID_PREMIUM,
    val productTitle: String = "Offgrid Premium Pass",
    val formattedPrice: String? = null,
    val isProductLoaded: Boolean = false,
    val isPurchasing: Boolean = false,
    val hasPendingPurchase: Boolean = false,
    val isOwnedViaPlay: Boolean = false,
    val statusMessage: String? = null
)

internal data class EvaluatedPurchaseRecord(
    val products: List<String>,
    val purchaseState: Int,
    val isAcknowledged: Boolean,
    val purchaseToken: String
)

internal data class PurchaseEvaluationResult(
    val isPremiumOwned: Boolean,
    val hasPendingPremium: Boolean,
    val tokensToAcknowledge: List<String>
)

/**
 * Pure Google Play Billing evaluation logic used for both runtime Purchase records and unit tests.
 * Ensures entitlement is granted ONLY when purchaseState == Purchase.PurchaseState.PURCHASED
 * for PRODUCT_ID_PREMIUM, never while PENDING, and flags unacknowledged purchases for acknowledgment.
 */
internal fun evaluatePurchaseSnapshot(
    purchases: List<EvaluatedPurchaseRecord>,
    targetProductId: String = PlayBillingManager.PRODUCT_ID_PREMIUM
): PurchaseEvaluationResult {
    var owned = false
    var pending = false
    val ackTokens = mutableListOf<String>()

    for (record in purchases) {
        if (!record.products.contains(targetProductId)) continue
        when (record.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                owned = true
                if (!record.isAcknowledged && record.purchaseToken.isNotBlank()) {
                    ackTokens.add(record.purchaseToken)
                }
            }
            Purchase.PurchaseState.PENDING -> {
                pending = true
            }
        }
    }

    return PurchaseEvaluationResult(
        isPremiumOwned = owned,
        hasPendingPremium = pending && !owned,
        tokensToAcknowledge = ackTokens
    )
}

/**
 * Manages real Google Play Billing Library (v9.1.0) integration for Offgrid Premium Pass.
 * Product ID in Google Play Console (One-Time Product / In-App Product): "offgrid_premium_lifetime".
 */
class PlayBillingManager(
    context: Context,
    private val onEntitlementSynced: (owned: Boolean, authoritativeFromPlay: Boolean) -> Unit
) : PurchasesUpdatedListener {

    companion object {
        private const val TAG = "OffgridPlayBilling"
        const val PRODUCT_ID_PREMIUM = "offgrid_premium_lifetime"
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(PlayBillingUiState())
    val uiState: StateFlow<PlayBillingUiState> = _uiState.asStateFlow()

    @Volatile
    private var cachedProductDetails: ProductDetails? = null

    private var billingClient: BillingClient? = null

    @Synchronized
    private fun ensureClient(): BillingClient? {
        billingClient?.let { return it }
        return try {
            val client = BillingClient.newBuilder(appContext)
                .setListener(this)
                .enablePendingPurchases(
                    PendingPurchasesParams.newBuilder()
                        .enableOneTimeProducts()
                        .build()
                )
                .enableAutoServiceReconnection()
                .build()
            billingClient = client
            client
        } catch (t: Throwable) {
            Log.w(TAG, "Play Billing unavailable on this environment: ${t.message}")
            _uiState.update {
                it.copy(
                    connectionState = PlayBillingConnectionState.UNAVAILABLE,
                    isPurchasing = false
                )
            }
            null
        }
    }

    fun startConnection() {
        val client = ensureClient() ?: return
        if (client.isReady) {
            _uiState.update { it.copy(connectionState = PlayBillingConnectionState.CONNECTED) }
            queryProductDetails()
            queryActivePurchases(userTriggeredRestore = false)
            return
        }
        if (_uiState.value.connectionState == PlayBillingConnectionState.CONNECTING) return

        _uiState.update { it.copy(connectionState = PlayBillingConnectionState.CONNECTING) }
        try {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    scope.launch {
                        when (billingResult.responseCode) {
                            BillingResponseCode.OK -> {
                                _uiState.update {
                                    it.copy(
                                        connectionState = PlayBillingConnectionState.CONNECTED,
                                        statusMessage = null
                                    )
                                }
                                queryProductDetails()
                                queryActivePurchases(userTriggeredRestore = false)
                            }
                            BillingResponseCode.BILLING_UNAVAILABLE -> {
                                _uiState.update {
                                    it.copy(
                                        connectionState = PlayBillingConnectionState.UNAVAILABLE,
                                        isPurchasing = false
                                    )
                                }
                            }
                            else -> {
                                _uiState.update {
                                    it.copy(
                                        connectionState = PlayBillingConnectionState.DISCONNECTED,
                                        isPurchasing = false
                                    )
                                }
                            }
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    scope.launch {
                        _uiState.update {
                            it.copy(
                                connectionState = PlayBillingConnectionState.DISCONNECTED,
                                isPurchasing = false
                            )
                        }
                    }
                }
            })
        } catch (t: Throwable) {
            Log.w(TAG, "startConnection failed: ${t.message}")
            _uiState.update {
                it.copy(
                    connectionState = PlayBillingConnectionState.UNAVAILABLE,
                    isPurchasing = false
                )
            }
        }
    }

    fun refreshOnResume() {
        val client = ensureClient() ?: return
        if (!client.isReady) {
            startConnection()
        } else {
            if (cachedProductDetails == null) {
                queryProductDetails()
            }
            queryActivePurchases(userTriggeredRestore = false)
        }
    }

    fun restorePurchases() {
        val client = ensureClient()
        if (client == null) {
            _uiState.update {
                it.copy(statusMessage = "Google Play Billing is unavailable on this device.")
            }
            return
        }
        if (!client.isReady) {
            _uiState.update {
                it.copy(statusMessage = "Connecting to Google Play to check purchases...")
            }
            startConnection()
            return
        }
        queryActivePurchases(userTriggeredRestore = true)
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun queryProductDetails() {
        val client = billingClient ?: return
        if (!client.isReady) return

        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID_PREMIUM)
                .setProductType(ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        client.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
            scope.launch {
                if (billingResult.responseCode == BillingResponseCode.OK) {
                    val details = queryProductDetailsResult.productDetailsList
                        .firstOrNull { it.productId == PRODUCT_ID_PREMIUM }
                    cachedProductDetails = details
                    if (details != null) {
                        val offer = details.oneTimePurchaseOfferDetailsList?.firstOrNull()
                            ?: details.oneTimePurchaseOfferDetails
                        _uiState.update {
                            it.copy(
                                productTitle = details.name.ifBlank { it.productTitle },
                                formattedPrice = offer?.formattedPrice,
                                isProductLoaded = true
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(isProductLoaded = false)
                        }
                    }
                }
            }
        }
    }

    fun queryActivePurchases(userTriggeredRestore: Boolean = false) {
        val client = billingClient ?: return
        if (!client.isReady) return

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(ProductType.INAPP)
            .build()

        client.queryPurchasesAsync(params) { billingResult, purchases ->
            scope.launch {
                if (billingResult.responseCode == BillingResponseCode.OK) {
                    processPurchases(
                        purchases = purchases,
                        authoritativeFromPlay = true,
                        showEmptyRestoreFeedback = userTriggeredRestore
                    )
                } else if (userTriggeredRestore) {
                    _uiState.update {
                        it.copy(
                            statusMessage = "Unable to reach Google Play right now (${billingResult.responseCode})."
                        )
                    }
                }
            }
        }
    }

    fun launchPurchaseFlow(activity: Activity): Boolean {
        val client = ensureClient()
        if (client == null) {
            _uiState.update {
                it.copy(statusMessage = "Google Play Store is unavailable on this device.")
            }
            return false
        }

        if (!client.isReady) {
            _uiState.update {
                it.copy(statusMessage = "Connecting to Google Play Store. Please try again in a moment.")
            }
            startConnection()
            return false
        }

        val details = cachedProductDetails
        if (details == null) {
            queryProductDetails()
            _uiState.update {
                it.copy(
                    statusMessage = "Play product '$PRODUCT_ID_PREMIUM' isn't published for this account yet. Install via Google Play testing track to purchase."
                )
            }
            return false
        }

        val offerToken = details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
            ?: details.oneTimePurchaseOfferDetails?.offerToken

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        if (!offerToken.isNullOrBlank()) {
            productParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        _uiState.update { it.copy(isPurchasing = true, statusMessage = null) }
        val launchResult = client.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingResponseCode.OK) {
            _uiState.update {
                it.copy(
                    isPurchasing = false,
                    statusMessage = mapBillingErrorMessage(launchResult)
                )
            }
            if (launchResult.responseCode == BillingResponseCode.ITEM_ALREADY_OWNED) {
                queryActivePurchases(userTriggeredRestore = false)
            }
            return false
        }
        return true
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        scope.launch {
            _uiState.update { it.copy(isPurchasing = false) }
            when (billingResult.responseCode) {
                BillingResponseCode.OK -> {
                    if (!purchases.isNullOrEmpty()) {
                        processPurchases(
                            purchases = purchases,
                            authoritativeFromPlay = true,
                            showEmptyRestoreFeedback = false
                        )
                    } else {
                        queryActivePurchases(userTriggeredRestore = false)
                    }
                }
                BillingResponseCode.USER_CANCELED -> {
                    _uiState.update {
                        it.copy(statusMessage = "Purchase canceled.")
                    }
                }
                BillingResponseCode.ITEM_ALREADY_OWNED -> {
                    _uiState.update {
                        it.copy(statusMessage = "Offgrid Premium is already owned on this Google Play account. Restoring...")
                    }
                    queryActivePurchases(userTriggeredRestore = false)
                }
                else -> {
                    _uiState.update {
                        it.copy(statusMessage = mapBillingErrorMessage(billingResult))
                    }
                }
            }
        }
    }

    private fun processPurchases(
        purchases: List<Purchase>,
        authoritativeFromPlay: Boolean,
        showEmptyRestoreFeedback: Boolean
    ) {
        val records = purchases.map { p ->
            EvaluatedPurchaseRecord(
                products = p.products,
                purchaseState = p.purchaseState,
                isAcknowledged = p.isAcknowledged,
                purchaseToken = p.purchaseToken
            )
        }
        val eval = evaluatePurchaseSnapshot(records, PRODUCT_ID_PREMIUM)

        for (token in eval.tokensToAcknowledge) {
            acknowledgeToken(token)
        }

        val status = when {
            eval.isPremiumOwned && showEmptyRestoreFeedback ->
                "Google Play purchase restored! All Premium themes unlocked."
            eval.isPremiumOwned -> null
            eval.hasPendingPremium ->
                "Payment is pending in Google Play. Premium will unlock automatically once payment clears."
            showEmptyRestoreFeedback ->
                "No prior Google Play purchase found for this Google account."
            else -> null
        }

        _uiState.update {
            it.copy(
                isOwnedViaPlay = eval.isPremiumOwned,
                hasPendingPurchase = eval.hasPendingPremium,
                isPurchasing = false,
                statusMessage = status
            )
        }

        onEntitlementSynced(eval.isPremiumOwned, authoritativeFromPlay)
    }

    private fun acknowledgeToken(purchaseToken: String) {
        val client = billingClient ?: return
        if (!client.isReady) return

        val ackParams = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchaseToken)
            .build()

        client.acknowledgePurchase(ackParams) { ackResult ->
            if (ackResult.responseCode != BillingResponseCode.OK) {
                Log.w(TAG, "acknowledgePurchase failed (${ackResult.responseCode}): ${ackResult.debugMessage}")
            }
        }
    }

    private fun mapBillingErrorMessage(result: BillingResult): String {
        return when (result.responseCode) {
            BillingResponseCode.BILLING_UNAVAILABLE ->
                "Google Play Billing is unavailable. Make sure Google Play Store is active on this device."
            BillingResponseCode.ITEM_UNAVAILABLE ->
                "Offgrid Premium is unavailable for purchase in your region or test track right now."
            BillingResponseCode.SERVICE_DISCONNECTED,
            BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingResponseCode.NETWORK_ERROR ->
                "Network or Google Play connection interrupted. Please try again."
            BillingResponseCode.DEVELOPER_ERROR ->
                "Play Console product configuration pending for '$PRODUCT_ID_PREMIUM'."
            else ->
                "Google Play purchase could not be completed (${result.responseCode})."
        }
    }

    fun destroy() {
        try {
            billingClient?.endConnection()
        } catch (_: Throwable) {
        }
        billingClient = null
        scope.cancel()
    }
}
