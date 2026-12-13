package com.medplanner.donatii

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Singurul loc care atinge BillingClient. Restul aplicatiei vede doar [ClientPlay],
 * ca logica donatiilor sa poata fi testata fara biblioteca Google.
 *
 * Corespondentele sunt defensive: orice cod diferit de OK inseamna "nu stiu" (lista
 * goala / null / ESUAT / Eroare), nu o concluzie despre plata. Singura exceptie e
 * ITEM_NOT_OWNED la consumare, care inseamna ca plata era deja consumata.
 * Nimic nu arunca spre apelant (in afara de CancellationException).
 */
@Singleton
class ClientPlayGoogle @Inject constructor(
    @ApplicationContext private val context: Context,
) : ClientPlay {

    private val flux = MutableSharedFlow<EvenimentPlata>(extraBufferCapacity = 8)
    override val evenimente: Flow<EvenimentPlata> = flux.asSharedFlow()

    private val mutexConectare = Mutex()

    /** Detaliile produselor aduse, dupa ID, necesare la lansarea platii. */
    private val detalii = ConcurrentHashMap<String, ProductDetails>()

    private val client: BillingClient by lazy {
        BillingClient.newBuilder(context)
            .setListener(PurchasesUpdatedListener { rezultat, plati -> laActualizarePlati(rezultat, plati) })
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder().enableOneTimeProducts().build(),
            )
            .enableAutoServiceReconnection()
            .build()
    }

    private fun laActualizarePlati(rezultat: BillingResult, plati: List<Purchase>?) {
        val eveniment = try {
            when (rezultat.responseCode) {
                BillingResponseCode.OK ->
                    if (plati.isNullOrEmpty()) EvenimentPlata.Eroare
                    else EvenimentPlata.Plati(plati.map(::mapeaza))
                BillingResponseCode.USER_CANCELED -> EvenimentPlata.Anulata
                BillingResponseCode.ITEM_ALREADY_OWNED -> EvenimentPlata.PlataVecheNeconsumata
                else -> EvenimentPlata.Eroare
            }
        } catch (e: Exception) {
            EvenimentPlata.Eroare
        }
        flux.tryEmit(eveniment)
    }

    private fun mapeaza(plata: Purchase): PlataPlay = PlataPlay(
        token = plata.purchaseToken,
        produse = plata.products,
        stare = when (plata.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> StarePlata.PLATITA
            Purchase.PurchaseState.PENDING -> StarePlata.IN_ASTEPTARE
            else -> StarePlata.ALTA
        },
    )

    override suspend fun conecteaza(): Boolean {
        return try {
            mutexConectare.withLock {
                if (client.isReady) return@withLock true
                // Fara timp limita, un serviciu Play care nu raspunde ar bloca cardul la
                // "Se verifica" si mutexul pentru totdeauna. Un apel tarziu al ascultatorului
                // e inofensiv: isActive e fals dupa expirare.
                withTimeoutOrNull(TIMP_LIMITA_CONECTARE_MS) {
                    suspendCancellableCoroutine { continuare ->
                        client.startConnection(object : BillingClientStateListener {
                            override fun onBillingSetupFinished(rezultat: BillingResult) {
                                // isActive protejeaza de reluare dubla
                                if (continuare.isActive) {
                                    continuare.resume(rezultat.responseCode == BillingResponseCode.OK)
                                }
                            }

                            override fun onBillingServiceDisconnected() {
                                // poate veni dupa onBillingSetupFinished; reluam doar o data
                                if (continuare.isActive) continuare.resume(false)
                            }
                        })
                    }
                } ?: false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    private companion object {
        const val TIMP_LIMITA_CONECTARE_MS = 15_000L
    }

    override suspend fun produse(iduri: List<String>): List<ProdusDonatie> {
        return try {
            val produseCerute = iduri.map {
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(it)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            }
            val params = QueryProductDetailsParams.newBuilder().setProductList(produseCerute).build()
            val rezultat = client.queryProductDetails(params)
            if (rezultat.billingResult.responseCode != BillingResponseCode.OK) return emptyList()
            val lista = rezultat.productDetailsList.orEmpty()
            lista.mapNotNull { produs ->
                val pret = produs.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice
                    ?: produs.oneTimePurchaseOfferDetails?.formattedPrice
                    ?: return@mapNotNull null
                detalii[produs.productId] = produs
                ProdusDonatie(produs.productId, pret)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    override suspend fun platiExistente(): List<PlataPlay>? {
        return try {
            val params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
            val rezultat = client.queryPurchasesAsync(params)
            if (rezultat.billingResult.responseCode == BillingResponseCode.OK) {
                rezultat.purchasesList.map(::mapeaza)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun consuma(token: String): RezultatConsumare {
        return try {
            val params = ConsumeParams.newBuilder().setPurchaseToken(token).build()
            val rezultat = client.consumePurchase(params)
            when (rezultat.billingResult.responseCode) {
                BillingResponseCode.OK -> RezultatConsumare.REUSIT
                BillingResponseCode.ITEM_NOT_OWNED -> RezultatConsumare.DEJA_CONSUMAT
                else -> RezultatConsumare.ESUAT
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RezultatConsumare.ESUAT
        }
    }

    override fun lanseaza(activitate: Activity, idProdus: String): Boolean {
        return try {
            val produs = detalii[idProdus] ?: return false
            val parametriProdus = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(produs)
                .build()
            val params = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(parametriProdus))
                .build()
            client.launchBillingFlow(activitate, params).responseCode == BillingResponseCode.OK
        } catch (e: Exception) {
            false
        }
    }
}
