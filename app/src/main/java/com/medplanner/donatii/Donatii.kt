package com.medplanner.donatii

import android.app.Activity
import com.medplanner.data.di.ScopAplicatie
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Singleton

enum class Disponibilitate { SE_VERIFICA, DISPONIBIL, INDISPONIBIL }

enum class MesajDonatie { MULTUMIM, IN_ASTEPTARE, EROARE }

data class StareDonatii(
    val disponibilitate: Disponibilitate = Disponibilitate.SE_VERIFICA,
    val produse: List<ProdusDonatie> = emptyList(),
    val aSustinut: Boolean = false,
    val mesaj: MesajDonatie? = null,
)

/**
 * Logica donatiilor optionale prin Google Play.
 *
 * Donatia e un produs "consumabil": dupa ce plata e confirmata, o consumam o singura
 * data ca omul sa poata dona din nou. Un produs neconsumat in 3 zile e rambursat
 * automat de Google, deci o plata confirmata trebuie consumata cat mai repede si
 * reluata la urmatoarea deschidere daca a esuat. Platile in asteptare (ex. numerar
 * la chioscuri) nu se consuma pana nu sunt confirmate.
 *
 * Nu depinde de biblioteca de billing, doar de [ClientPlay].
 */
@Singleton
class Donatii @Inject constructor(
    private val client: ClientPlay,
    private val memorie: MemorieDonatii,
    @ScopAplicatie private val scop: CoroutineScope,
) {
    private val _stare = MutableStateFlow(StareDonatii(aSustinut = memorie.aSustinut))
    val stare: StateFlow<StareDonatii> = _stare.asStateFlow()

    private val mutex = Mutex()
    private val consumate = mutableSetOf<String>()

    /** true cat timp fluxul de plata Google e deschis; opreste dublul tap pe un buton. */
    private val plataInCurs = AtomicBoolean(false)

    init {
        scop.launch { client.evenimente.collect { laEveniment(it) } }
    }

    /** Verifica Google Play, incarca produsele si finalizeaza platile ramase neconsumate. */
    suspend fun pregateste() {
        try {
            if (!client.conecteaza()) {
                _stare.update { it.copy(disponibilitate = Disponibilitate.INDISPONIBIL) }
                return
            }
            val aduse = client.produse(ID_URI)
            val ordonate = ID_URI.mapNotNull { id -> aduse.firstOrNull { it.id == id } }
            _stare.update {
                it.copy(
                    produse = ordonate,
                    disponibilitate = if (ordonate.isEmpty()) Disponibilitate.INDISPONIBIL
                    else Disponibilitate.DISPONIBIL,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Cardul nu trebuie sa ramana la "Se verifica" pentru totdeauna.
            _stare.update { it.copy(disponibilitate = Disponibilitate.INDISPONIBIL) }
            return
        }
        finalizeazaPlatiExistente()
    }

    /** Consuma platile confirmate dar neconsumate si actualizeaza starea platilor in asteptare. */
    suspend fun finalizeazaPlatiExistente() {
        sigur {
            if (!client.conecteaza()) return@sigur
            val plati = client.platiExistente() ?: return@sigur
            proceseaza(plati, listaCompleta = true)
        }
    }

    /**
     * Pregateste donatiile intr-un scop care nu se anuleaza cand omul iese din Setari
     * sau se roteste ecranul.
     */
    fun pregatesteInFundal() {
        scop.launch { pregateste() }
    }

    /**
     * La fiecare revenire in aplicatie: deblocheaza butoanele si, doar pe telefoanele pe
     * care s-a inceput o donatie, finalizeaza platile ramase neconsumate. Ceilalti nu
     * contacteaza Google Play decat daca deschid Setarile.
     */
    fun laRevenire() {
        plataInCurs.set(false)
        if (memorie.aInceputDonatie || memorie.aSustinut) {
            scop.launch { finalizeazaPlatiExistente() }
        }
    }

    fun doneaza(activitate: Activity, idProdus: String) {
        if (plataInCurs.get()) return
        try {
            // Inainte de lansare: daca procesul e oprit in timpul platii, la revenire
            // stim ca trebuie sa cautam plati neconsumate.
            memorie.aInceputDonatie = true
            if (client.lanseaza(activitate, idProdus)) {
                plataInCurs.set(true)
            } else {
                _stare.update { it.copy(mesaj = MesajDonatie.EROARE) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _stare.update { it.copy(mesaj = MesajDonatie.EROARE) }
        }
    }

    fun inchideMesajul() {
        _stare.update { it.copy(mesaj = null) }
    }

    private suspend fun laEveniment(eveniment: EvenimentPlata) {
        plataInCurs.set(false)
        sigur {
            when (eveniment) {
                is EvenimentPlata.Plati -> proceseaza(eveniment.plati, listaCompleta = false)
                EvenimentPlata.Anulata -> Unit
                EvenimentPlata.Eroare -> _stare.update { it.copy(mesaj = MesajDonatie.EROARE) }
                EvenimentPlata.PlataVecheNeconsumata -> finalizeazaPlatiExistente()
            }
        }
    }

    /** Prinde orice exceptie, mai putin anularea coroutinei, ca sa nu ajunga la apelant. */
    private suspend fun sigur(actiune: suspend () -> Unit) {
        try {
            actiune()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Starea ramane neschimbata; urmatoarea deschidere reia verificarea.
        }
    }

    /**
     * @param listaCompleta true cand lista vine din platiExistente(): atunci lipsa
     * unei plati in asteptare inseamna ca nu mai e in asteptare.
     */
    private suspend fun proceseaza(plati: List<PlataPlay>, listaCompleta: Boolean) = mutex.withLock {
        val aleNoastre = plati.filter { plata -> plata.produse.any { it in ID_URI } }
        var multumim = false
        for (plata in aleNoastre) {
            if (plata.stare != StarePlata.PLATITA || plata.token in consumate) continue
            when (client.consuma(plata.token)) {
                RezultatConsumare.REUSIT, RezultatConsumare.DEJA_CONSUMAT -> {
                    consumate += plata.token
                    multumim = true
                }
                // Ramane neconsumata; o reia verificarea de la urmatoarea deschidere.
                RezultatConsumare.ESUAT -> Unit
            }
        }
        // O plata deja consumata nu mai e "in asteptare", chiar daca lista veche o arata asa.
        val inAsteptare = aleNoastre.any { it.stare == StarePlata.IN_ASTEPTARE && it.token !in consumate }
        if (multumim) memorie.aSustinut = true
        _stare.update { s ->
            val mesaj = when {
                multumim -> MesajDonatie.MULTUMIM
                inAsteptare -> MesajDonatie.IN_ASTEPTARE
                listaCompleta && s.mesaj == MesajDonatie.IN_ASTEPTARE -> null
                else -> s.mesaj
            }
            s.copy(aSustinut = s.aSustinut || multumim, mesaj = mesaj)
        }
    }

    companion object {
        val ID_URI = listOf("donatie_10", "donatie_25", "donatie_50")
    }
}
