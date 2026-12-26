package com.example.billing

import android.app.Activity
import android.content.Context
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
import com.android.billingclient.api.acknowledgePurchase
import com.example.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BillingConnectionStatus {
    CONNECTING,
    READY,
    PRODUCT_NOT_FOUND,
    UNAVAILABLE
}

data class BillingUiState(
    val isProUnlocked: Boolean = false,
    val isPendingPurchase: Boolean = false,
    val isLoading: Boolean = false,
    val formattedPrice: String? = null,
    val productTitle: String? = null,
    val connectionStatus: BillingConnectionStatus = BillingConnectionStatus.CONNECTING,
    val statusDetail: String? = null
)

sealed interface BillingEvent {
    data class Message(val text: String) : BillingEvent
    data object PurchaseSucceeded : BillingEvent
}

/**
 * Manages the real Google Play Billing one-time non-consumable purchase for Smart Scan Pro.
 *
 * Product ID to configure in Google Play Console:
 *   - Type: One-time product (In-app product, non-consumable)
 *   - Product ID: [PRO_PRODUCT_ID]
 */
class BillingManager(
    context: Context,
    private val settingsRepository: SettingsRepository
) : PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(BillingUiState())
    val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<BillingEvent>()
    val events = _events.asSharedFlow()

    private var cachedProductDetails: ProductDetails? = null

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(isProUnlocked = settings.isProUnlocked) }
            }
        }
        startConnection()
    }

    fun startConnection() {
        if (billingClient.isReady) {
            queryProductDetails()
            queryExistingPurchases(userInitiatedRestore = false)
            return
        }
        _uiState.update {
            it.copy(
                connectionStatus = BillingConnectionStatus.CONNECTING,
                statusDetail = null
            )
        }
        try {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingResponseCode.OK) {
                        queryProductDetails()
                        queryExistingPurchases(userInitiatedRestore = false)
                    } else {
                        _uiState.update {
                            it.copy(
                                connectionStatus = BillingConnectionStatus.UNAVAILABLE,
                                statusDetail = billingResult.debugMessage.ifBlank {
                                    "Google Play Billing is unavailable on this device."
                                }
                            )
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _uiState.update {
                        it.copy(connectionStatus = BillingConnectionStatus.UNAVAILABLE)
                    }
                }
            })
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    connectionStatus = BillingConnectionStatus.UNAVAILABLE,
                    statusDetail = e.localizedMessage ?: "Could not connect to Google Play Billing."
                )
            }
        }
    }

    fun refreshOnResume() {
        if (billingClient.isReady) {
            queryExistingPurchases(userInitiatedRestore = false)
        }
    }

    private fun queryProductDetails() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRO_PRODUCT_ID)
                .setProductType(ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
            if (billingResult.responseCode == BillingResponseCode.OK) {
                val product = queryProductDetailsResult.productDetailsList
                    .firstOrNull { it.productId == PRO_PRODUCT_ID }
                if (product != null) {
                    cachedProductDetails = product
                    val offer = product.oneTimePurchaseOfferDetails
                    _uiState.update {
                        it.copy(
                            connectionStatus = BillingConnectionStatus.READY,
                            formattedPrice = offer?.formattedPrice,
                            productTitle = product.name,
                            statusDetail = null
                        )
                    }
                } else {
                    cachedProductDetails = null
                    _uiState.update {
                        it.copy(
                            connectionStatus = BillingConnectionStatus.PRODUCT_NOT_FOUND,
                            formattedPrice = null,
                            statusDetail = "Product '$PRO_PRODUCT_ID' is not yet configured in Google Play Console."
                        )
                    }
                }
            } else {
                _uiState.update {
                    it.copy(
                        connectionStatus = BillingConnectionStatus.UNAVAILABLE,
                        statusDetail = billingResult.debugMessage.ifBlank {
                            "Unable to load product pricing from Google Play."
                        }
                    )
                }
            }
        }
    }

    fun launchPurchaseFlow(activity: Activity) {
        val product = cachedProductDetails
        if (!billingClient.isReady) {
            startConnection()
            scope.launch {
                _events.emit(
                    BillingEvent.Message("Connecting to Google Play Store. Please try again.")
                )
            }
            return
        }
        if (product == null) {
            queryProductDetails()
            scope.launch {
                _events.emit(
                    BillingEvent.Message(
                        "One-time product '$PRO_PRODUCT_ID' is not available yet in Google Play Console."
                    )
                )
            }
            return
        }

        val detailsParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(product)
        product.oneTimePurchaseOfferDetails?.offerToken?.let { token ->
            if (token.isNotEmpty()) {
                detailsParamsBuilder.setOfferToken(token)
            }
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(detailsParamsBuilder.build()))
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingResponseCode.OK) {
            scope.launch {
                _events.emit(
                    BillingEvent.Message(
                        result.debugMessage.ifBlank { "Unable to open Google Play checkout." }
                    )
                )
            }
        }
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            startConnection()
            scope.launch {
                _events.emit(
                    BillingEvent.Message("Google Play Billing is unavailable on this device.")
                )
            }
            return
        }
        _uiState.update { it.copy(isLoading = true) }
        queryExistingPurchases(userInitiatedRestore = true)
    }

    private fun queryExistingPurchases(userInitiatedRestore: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(ProductType.INAPP)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            scope.launch {
                _uiState.update { it.copy(isLoading = false) }
                if (billingResult.responseCode != BillingResponseCode.OK) {
                    if (userInitiatedRestore) {
                        _events.emit(
                            BillingEvent.Message(
                                billingResult.debugMessage.ifBlank { "Could not check Play purchases." }
                            )
                        )
                    }
                    return@launch
                }

                val proPurchase = purchases.firstOrNull { it.products.contains(PRO_PRODUCT_ID) }
                when (proPurchase?.purchaseState) {
                    Purchase.PurchaseState.PURCHASED -> {
                        handlePurchased(proPurchase, announce = userInitiatedRestore)
                    }
                    Purchase.PurchaseState.PENDING -> {
                        _uiState.update { it.copy(isPendingPurchase = true) }
                        if (userInitiatedRestore) {
                            _events.emit(
                                BillingEvent.Message("Your payment is still pending in Google Play.")
                            )
                        }
                    }
                    else -> {
                        // Keep offline state synced with Play when online and query succeeds
                        settingsRepository.setProUnlockedCached(false)
                        _uiState.update {
                            it.copy(
                                isProUnlocked = false,
                                isPendingPurchase = false
                            )
                        }
                        if (userInitiatedRestore) {
                            _events.emit(
                                BillingEvent.Message("No previous Smart Scan Pro purchase found.")
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?
    ) {
        when (billingResult.responseCode) {
            BillingResponseCode.OK -> {
                val proPurchase = purchases?.firstOrNull { it.products.contains(PRO_PRODUCT_ID) }
                if (proPurchase != null) {
                    when (proPurchase.purchaseState) {
                        Purchase.PurchaseState.PURCHASED -> {
                            scope.launch { handlePurchased(proPurchase, announce = true) }
                        }
                        Purchase.PurchaseState.PENDING -> {
                            _uiState.update { it.copy(isPendingPurchase = true) }
                            scope.launch {
                                _events.emit(
                                    BillingEvent.Message(
                                        "Payment is pending. Pro will unlock automatically once Google Play confirms it."
                                    )
                                )
                            }
                        }
                        else -> Unit
                    }
                }
            }
            BillingResponseCode.USER_CANCELED -> {
                scope.launch {
                    _events.emit(BillingEvent.Message("Purchase canceled."))
                }
            }
            BillingResponseCode.ITEM_ALREADY_OWNED -> {
                restorePurchases()
            }
            else -> {
                scope.launch {
                    _events.emit(
                        BillingEvent.Message(
                            billingResult.debugMessage.ifBlank { "Purchase could not be completed." }
                        )
                    )
                }
            }
        }
    }

    private suspend fun handlePurchased(purchase: Purchase, announce: Boolean) {
        if (!purchase.isAcknowledged) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            val ackResult = billingClient.acknowledgePurchase(ackParams)
            if (ackResult.responseCode != BillingResponseCode.OK) {
                if (announce) {
                    _events.emit(
                        BillingEvent.Message(
                            "Purchase received, finalizing with Google Play. Try Restore if needed."
                        )
                    )
                }
            }
        }
        settingsRepository.setProUnlockedCached(true)
        _uiState.update {
            it.copy(
                isProUnlocked = true,
                isPendingPurchase = false
            )
        }
        if (announce) {
            _events.emit(BillingEvent.PurchaseSucceeded)
            _events.emit(BillingEvent.Message("Welcome to Smart Scan Pro!"))
        }
    }

    companion object {
        const val PRO_PRODUCT_ID = "smart_scan_pro_lifetime"
    }
}
