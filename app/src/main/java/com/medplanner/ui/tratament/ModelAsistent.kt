package com.medplanner.ui.tratament

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.R
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.poze.StocarePoze
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.dozare.GeneratorOcurente
import com.medplanner.domain.dozare.OcurentaPlanificata
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.Tratament
import com.medplanner.ui.Rute
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** Cate doze se arata in previzualizarea de la pasul 5. */
private const val DOZE_IN_PREVIZUALIZARE = 5

@HiltViewModel
class ModelAsistent @Inject constructor(
    private val tratamente: TratamentRepository,
    persoaneRepo: PersoanaRepository,
    private val doze: DozaRepository,
    private val servicii: ServiciiDoze,
    private val ceas: Ceas,
    private val identitate: IdentitateDispozitiv,
    private val stocare: StocarePoze,
    @ApplicationContext private val context: Context,
    stareSalvata: SavedStateHandle,
) : ViewModel() {

    private val idDeEditat: String? = stareSalvata[Rute.ARG_ID]
    private val persoanaPrecompletata: String? =
        stareSalvata.get<String>(Rute.ARG_PERSOANA_ID)?.takeIf { it.isNotBlank() }

    val persoane: StateFlow<List<Persoana>> = persoaneRepo.active()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _stare = MutableStateFlow(
        StareAsistent(
            persoanaId = persoanaPrecompletata,
            dataStart = ceas.acum().atZone(ceas.zona()).toLocalDate(),
        )
    )
    val stare: StateFlow<StareAsistent> = _stare

    /** Starea cu care s-a deschis asistentul; la editare, tratamentul incarcat. */
    private val _stareInitiala = MutableStateFlow(_stare.value)

    /** Adevarat daca utilizatorul a completat sau schimbat ceva: iesirea trebuie confirmata. */
    private val _incarcat = MutableStateFlow(idDeEditat == null)

    /**
     * Fals cat tratamentul de editat se incarca: pana atunci starea si baza ei
     * difera doar fiindca una e implicita, iar utilizatorul n-a atins nimic.
     */
    val areModificari: StateFlow<Boolean> =
        combine(_stare, _stareInitiala, _incarcat) { stare, initiala, incarcat ->
            incarcat && areModificari(stare, initiala)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val probleme: StateFlow<List<ProblemaValidare>> = _stare
        .map { valideaza(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** La editare, avertizeaza ca istoricul confirmat ramane neatins. */
    private val _areIstoric = MutableStateFlow(false)
    val areIstoric: StateFlow<Boolean> = _areIstoric

    /** Mesajul aratat cand fisierul ales din galerie nu e o imagine valida. */
    private val _eroarePoza = MutableStateFlow<String?>(null)
    val eroarePoza: StateFlow<String?> = _eroarePoza

    init {
        idDeEditat?.let { incarca(it) }
    }

    private fun incarca(id: String) = viewModelScope.launch {
        val tratament = tratamente.dupaId(id)
        if (tratament == null) {
            // Nimic de incarcat (sters intre timp): ce completeaza omul de aici
            // incolo e o modificare reala, deci iesirea trebuie sa intrebe.
            _incarcat.value = true
            return@launch
        }
        val incarcata = dinTratament(tratament)
        _stareInitiala.value = incarcata
        _stare.value = incarcata
        // Ultimul: cat timp e fals, cele doua scrieri de mai sus nu se vad ca modificari.
        _incarcat.value = true
        _areIstoric.value = doze.aleTratamentului(id).any { it.stare != StareDoza.IN_ASTEPTARE }
    }

    fun actualizeaza(transformare: (StareAsistent) -> StareAsistent) {
        _stare.value = transformare(_stare.value)
    }

    /**
     * Salvarea se face imediat, nu la finalul asistentului.
     *
     * Daca utilizatorul abandoneaza, ramane un fisier nereferit — pe care
     * CuratatorPoze il sterge la urmatoarea pornire. Alternativa, tinerea
     * pozei in memorie pana la salvare, ar pierde-o la prima rotire a
     * ecranului sau la prima omorare a procesului.
     */
    fun puneImagine(uri: Uri) = viewModelScope.launch {
        val cale = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stocare.salveaza(it) }
        }.getOrNull()

        if (cale != null) {
            _stare.value = _stare.value.copy(pozaCale = cale)
            _eroarePoza.value = null
        } else {
            // Utilizatorul poate alege orice fisier din selectorul de sistem —
            // un fisier corupt sau nefotografic nu are voie sa darame asistentul.
            _eroarePoza.value = context.getString(R.string.poza_invalida)
        }
    }

    /**
     * Doar sterge calea din stare, nu si fisierul de pe disc.
     *
     * La editare, fisierul ramane referit de tratamentul nesalvat inca — daca
     * utilizatorul renunta la asistent fara sa salveze, poza originala trebuie
     * sa ramana intacta. CuratatorPoze se ocupa mai tarziu de orice fisier pe
     * care, dupa salvare, nu-l mai refera nimeni.
     */
    fun stergePoza() {
        _stare.value = _stare.value.copy(pozaCale = null)
    }

    fun eroarePozaVazuta() {
        _eroarePoza.value = null
    }

    fun mergiLa(pas: PasAsistent) {
        _stare.value = _stare.value.copy(pasCurent = pas)
    }

    fun inainte() = mergiLa(urmatorulPas(_stare.value.pasCurent))

    fun inapoi() = mergiLa(pasulAnterior(_stare.value.pasCurent))

    /**
     * Urmatoarele cinci doze, calculate fara sa se scrie nimic in baza.
     *
     * Pasul 5 exista tocmai pentru asta: „la fiecare 5 ore de la 08:00" inseamna
     * si 23:00, apoi 4 dimineata. Greselile de configurare sunt mai frecvente
     * decat greselile de cod in acest domeniu.
     */
    fun previzualizare(): List<OcurentaPlanificata> {
        val schita = _stare.value.spreTratament(
            gospodarieId = identitate.gospodarieId,
            dispozitivOrigine = identitate.dispozitivId,
            acum = ceas.acum().toEpochMilli(),
            id = "previzualizare",
        ) ?: return emptyList()

        val acum = ceas.acum()
        val azi = acum.atZone(ceas.zona()).toLocalDate()
        return GeneratorOcurente(ceas.zona())
            .genereaza(schita, azi, azi.plusDays(30))
            .filter { it.instant.isAfter(acum) }
            .take(DOZE_IN_PREVIZUALIZARE)
    }

    fun salveaza(laFinal: () -> Unit) = viewModelScope.launch {
        val tratament = _stare.value.spreTratament(
            gospodarieId = identitate.gospodarieId,
            dispozitivOrigine = identitate.dispozitivId,
            acum = ceas.acum().toEpochMilli(),
            id = UUID.randomUUID().toString(),
        ) ?: return@launch

        servicii.salveazaTratament(tratament)
        laFinal()
    }

    private fun dinTratament(tratament: Tratament): StareAsistent {
        val programat = tratament.program as? Program.Programat
        val interval = tratament.program as? Program.Interval
        val laNevoie = tratament.program as? Program.LaNevoie

        return StareAsistent(
            idExistent = tratament.id,
            persoanaId = tratament.persoanaId,
            denumire = tratament.denumire,
            doza = tratament.doza,
            forma = tratament.forma,
            pozaCale = tratament.pozaCale,
            alegereProgram = when (tratament.program) {
                is Program.Programat -> AlegereProgram.ORE_FIXE
                is Program.Interval -> AlegereProgram.INTERVAL
                is Program.LaNevoie -> AlegereProgram.LA_NEVOIE
            },
            ore = programat?.ore ?: listOf(java.time.LocalTime.of(8, 0)),
            tiparZile = programat?.tipar ?: com.medplanner.domain.model.TiparZile.ZILNIC,
            zileSaptamana = programat?.zileSaptamana.orEmpty(),
            intervalZile = programat?.intervalZile ?: 2,
            oraAncora = interval?.oraAncora ?: java.time.LocalTime.of(6, 0),
            intervalOre = interval?.intervalOre ?: 8,
            intervalMinimMinute = laNevoie?.intervalMinimMinute,
            maximZilnic = laNevoie?.maximZilnic,
            dataStart = tratament.dataStart,
            alegereTerminare = when (tratament.terminare) {
                is Terminare.FaraTermen -> AlegereTerminare.FARA_TERMEN
                is Terminare.LaData -> AlegereTerminare.LA_DATA
                is Terminare.DupaNZile -> AlegereTerminare.DUPA_N_ZILE
            },
            dataStop = (tratament.terminare as? Terminare.LaData)?.data,
            numarZile = (tratament.terminare as? Terminare.DupaNZile)?.zile,
            relatieMasa = tratament.relatieMasa,
            stocCurent = tratament.stocCurent,
            unitatePeDoza = tratament.unitatePeDoza,
            pragZile = tratament.pragZile,
        )
    }
}

private fun urmatorulPas(pas: PasAsistent): PasAsistent =
    PasAsistent.entries.getOrElse(pas.ordinal + 1) { PasAsistent.REZUMAT }

private fun pasulAnterior(pas: PasAsistent): PasAsistent =
    PasAsistent.entries.getOrElse(pas.ordinal - 1) { PasAsistent.PERSOANA }
