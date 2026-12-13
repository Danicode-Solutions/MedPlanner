package com.medplanner.donatii

import android.app.Activity
import kotlinx.coroutines.flow.Flow

data class ProdusDonatie(val id: String, val pret: String)

enum class StarePlata { PLATITA, IN_ASTEPTARE, ALTA }

data class PlataPlay(val token: String, val produse: List<String>, val stare: StarePlata)

enum class RezultatConsumare { REUSIT, DEJA_CONSUMAT, ESUAT }

sealed interface EvenimentPlata {
    data class Plati(val plati: List<PlataPlay>) : EvenimentPlata
    data object Anulata : EvenimentPlata
    data object Eroare : EvenimentPlata

    /** Play a refuzat plata fiindca exista una mai veche, neconsumata (ITEM_ALREADY_OWNED). */
    data object PlataVecheNeconsumata : EvenimentPlata
}

/**
 * Granita dintre logica donatiilor si Google Play. Logica nu depinde de biblioteca
 * de billing, ca sa poata fi testata fara ea.
 */
interface ClientPlay {
    val evenimente: Flow<EvenimentPlata>

    /** Sigur la apeluri simultane. false = Google Play nu e disponibil. */
    suspend fun conecteaza(): Boolean

    /** Goala la orice eroare. */
    suspend fun produse(iduri: List<String>): List<ProdusDonatie>

    /** null la orice eroare. */
    suspend fun platiExistente(): List<PlataPlay>?

    suspend fun consuma(token: String): RezultatConsumare

    /** false daca fluxul de plata nu s-a putut deschide. */
    fun lanseaza(activitate: Activity, idProdus: String): Boolean
}
