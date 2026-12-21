package com.espinosag.dualcamera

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
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/**
 * Compra única "Quitar anuncios" con Google Play Billing.
 *
 * En Play Console hay que crear un producto integrado (de pago único) con este ID:
 * [PRODUCT_ID], precio 2,00 € y estado "Activo".
 */
class BillingManager(context: Context, private val listener: Listener) {

    interface Listener {
        /** Se llama (en el hilo principal) cuando se sabe si el usuario tiene la compra. */
        fun onAdsRemovedChanged(removed: Boolean)

        /** Precio ya formateado para el usuario, por ejemplo "2,00 €". */
        fun onPriceLoaded(price: String)

        fun onPurchaseFinished(success: Boolean, cancelled: Boolean)
    }

    companion object {
        const val PRODUCT_ID = "remove_ads"
    }

    private var productDetails: ProductDetails? = null

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener { result, purchases -> onPurchasesUpdated(result, purchases) }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    /** Conecta con Google Play (si hace falta) y comprueba la compra y el precio. */
    fun connect() {
        if (client.isReady) {
            refresh()
            return
        }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
            }

            override fun onBillingServiceDisconnected() {
                // La biblioteca reconecta sola
            }
        })
    }

    fun end() {
        client.endConnection()
    }

    private fun refresh() {
        queryOwned()
        queryProduct()
    }

    private fun queryOwned() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                var owned = false
                for (p in purchases) {
                    if (p.products.contains(PRODUCT_ID) && p.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        owned = true
                        acknowledge(p)
                    }
                }
                listener.onAdsRemovedChanged(owned)
            }
        }
    }

    private fun queryProduct() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            )
            .build()
        client.queryProductDetailsAsync(params) { result, queryResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val pd = queryResult.productDetailsList.firstOrNull()
                productDetails = pd
                val price = pd?.oneTimePurchaseOfferDetails?.formattedPrice
                if (price != null) listener.onPriceLoaded(price)
            }
        }
    }

    /** Abre la hoja de compra de Google Play. Devuelve false si no se puede ahora. */
    fun purchase(activity: Activity): Boolean {
        val pd = productDetails ?: return false
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(pd)
                        .build()
                )
            )
            .build()
        val result = client.launchBillingFlow(activity, flow)
        return result.responseCode == BillingClient.BillingResponseCode.OK
    }

    private fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                var owned = false
                purchases?.forEach { p ->
                    if (p.products.contains(PRODUCT_ID) && p.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        owned = true
                        acknowledge(p)
                    }
                }
                if (owned) {
                    listener.onAdsRemovedChanged(true)
                    listener.onPurchaseFinished(true, false)
                }
                // Si queda pendiente de pago, se activará solo al completarse (se comprueba al abrir la app)
            }
            BillingClient.BillingResponseCode.USER_CANCELED ->
                listener.onPurchaseFinished(false, true)
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED ->
                queryOwned() // ya la tenía: se restaura
            else ->
                listener.onPurchaseFinished(false, false)
        }
    }

    /** Google devuelve el dinero si la compra no se confirma en 3 días. */
    private fun acknowledge(p: Purchase) {
        if (p.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(p.purchaseToken)
            .build()
        client.acknowledgePurchase(params) { _ -> }
    }
}
