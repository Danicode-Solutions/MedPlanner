package com.medplanner.ui.setari

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.data.backup.ArhivaBackup
import com.medplanner.data.backup.RezultatRestaurare
import com.medplanner.domain.prezentare.cuNumar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

sealed interface StareBackup {
    data object Inactiv : StareBackup
    data object InLucru : StareBackup
    data class Gata(val mesaj: String) : StareBackup
    data class Esuat(val mesaj: String) : StareBackup
}

/**
 * Primeste fluxuri deja deschise, nu `Uri`-uri.
 *
 * Deschiderea prin `ContentResolver` ramane in compozabil, unde exista deja un
 * `Context`. Asa modelul se testeaza cu un `ByteArrayOutputStream`, fara sa
 * falsificam jumatate din Android.
 */
@HiltViewModel
class ModelBackup @Inject constructor(
    private val arhiva: ArhivaBackup,
) : ViewModel() {

    private val _stare = MutableStateFlow<StareBackup>(StareBackup.Inactiv)
    val stare: StateFlow<StareBackup> = _stare

    fun exporta(iesire: OutputStream): Job = viewModelScope.launch {
        _stare.value = StareBackup.InLucru
        _stare.value = runCatching {
            iesire.use { arhiva.scrie(it) }
            StareBackup.Gata("Datele au fost salvate în fișierul ales.")
        }.getOrElse {
            StareBackup.Esuat("Nu am putut scrie fișierul ales.")
        }
    }

    fun restaureaza(intrare: InputStream): Job = viewModelScope.launch {
        _stare.value = StareBackup.InLucru
        _stare.value = runCatching {
            when (val rezultat = intrare.use { arhiva.restaureaza(it) }) {
                is RezultatRestaurare.Reusit -> StareBackup.Gata(
                    "Restaurat: ${numar(rezultat.persoane, "persoană", "persoane")}, " +
                        "${numar(rezultat.tratamente, "tratament", "tratamente")}, " +
                        "${numar(rezultat.doze, "doză", "doze")}."
                )
                // „Eroare" n-ar ajuta pe nimeni: fisierul e bun, aplicatia e veche.
                is RezultatRestaurare.PreaNou -> StareBackup.Esuat(
                    "Fișierul a fost făcut cu o versiune mai nouă a aplicației. " +
                        "Actualizează MedPlanner și încearcă din nou."
                )
                RezultatRestaurare.Nevalid -> StareBackup.Esuat(
                    "Fișierul nu e o arhivă MedPlanner validă."
                )
            }
        }.getOrElse {
            StareBackup.Esuat("Nu am putut citi fișierul ales.")
        }
    }

    fun inchideMesajul() {
        _stare.value = StareBackup.Inactiv
    }

    /** Romana are singular si plural; „1 persoane" arata a program prost scris. */
    private fun numar(cate: Int, singular: String, plural: String): String =
        cuNumar(cate, singular, plural)
}
