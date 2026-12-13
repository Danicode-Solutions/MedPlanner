package com.medplanner.donatii

import android.app.Activity
import kotlinx.coroutines.flow.MutableSharedFlow

/** Client Play fals pentru teste: raspunsurile si inregistrarile sunt campuri publice. */
class ClientPlayFals : ClientPlay {
    private val flux = MutableSharedFlow<EvenimentPlata>()
    override val evenimente = flux

    var conectat = true
    var produseDisponibile: List<ProdusDonatie> = listOf(
        ProdusDonatie("donatie_10", "10,00 lei"),
        ProdusDonatie("donatie_25", "25,00 lei"),
        ProdusDonatie("donatie_50", "50,00 lei"),
    )
    var platiExistenteRaspuns: List<PlataPlay>? = emptyList()
    var exceptieLaPlatiExistente: Exception? = null
    var exceptieLaConectare: Exception? = null
    var exceptieLaProduse: Exception? = null
    var rezultatConsumare = RezultatConsumare.REUSIT
    var lansareReusita = true

    val consumari = mutableListOf<String>()
    val lansari = mutableListOf<String>()

    suspend fun emite(e: EvenimentPlata) = flux.emit(e)

    override suspend fun conecteaza(): Boolean {
        exceptieLaConectare?.let { throw it }
        return conectat
    }

    override suspend fun produse(iduri: List<String>): List<ProdusDonatie> {
        exceptieLaProduse?.let { throw it }
        return produseDisponibile
    }

    override suspend fun platiExistente(): List<PlataPlay>? {
        exceptieLaPlatiExistente?.let { throw it }
        return platiExistenteRaspuns
    }

    override suspend fun consuma(token: String): RezultatConsumare {
        consumari += token
        return rezultatConsumare
    }

    override fun lanseaza(activitate: Activity, idProdus: String): Boolean {
        lansari += idProdus
        return lansareReusita
    }
}
