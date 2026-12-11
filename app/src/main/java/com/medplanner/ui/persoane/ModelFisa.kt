package com.medplanner.ui.persoane

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.entitate.DispozitivEntity
import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.istoric.DozaInIstoric
import com.medplanner.domain.istoric.aderentaDin
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.Tratament
import com.medplanner.ui.Rute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/**
 * Un tratament stergibil e unul fara nicio doza confirmata sau sarita.
 *
 * Stergerea unui tratament ii ascunde si istoricul — interogarile de afisare
 * fac JOIN pe `tratamente` cu `sters = 0`. Pentru un tratament cu istoric,
 * asta ar insemna pierderea evidentei medicale, deci acolo se ofera doar
 * „opreste", nu „sterge".
 */
data class TratamentInFisa(
    val tratament: Tratament,
    val poateFiSters: Boolean,
)

data class StareFisa(
    val persoana: Persoana? = null,
    val active: List<TratamentInFisa> = emptyList(),
    val oprite: List<TratamentInFisa> = emptyList(),
    /** `null` cand nu exista nicio doza trecuta — zero la suta ar arata ca un esec. */
    val aderenta: Double? = null,
    /**
     * Telefoanele din gospodarie, pentru alegerea proprietarului.
     *
     * Cu cel mult unul, intrebarea n-are sens si ecranul n-o pune.
     */
    val dispozitive: List<DispozitivEntity> = emptyList(),
)

@HiltViewModel
class ModelFisa @Inject constructor(
    persoane: PersoanaRepository,
    tratamente: TratamentRepository,
    doze: DozaRepository,
    dispozitive: DispozitivRepository,
    private val servicii: ServiciiDoze,
    private val ceas: Ceas,
    stareSalvata: SavedStateHandle,
) : ViewModel() {

    private val persoanaId: String = checkNotNull(stareSalvata[Rute.ARG_ID])

    /**
     * Momentul fata de care se socotesc fereastra de 30 de zile si aderenta.
     *
     * Nu se fixeaza la crearea modelului: fisa sta in stiva de navigare ore in
     * sir, iar cu un „acum" inghetat o doza luata dupa deschidere (sau trecerea
     * miezului noptii) nu intra niciodata in fereastra. Ecranul cheama
     * [reciteste] la fiecare revenire si din minut in minut cat e in fata.
     */
    private val momentul = MutableStateFlow(ceas.acum())

    fun reciteste() {
        momentul.value = ceas.acum()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dozeRecenteFlux = momentul.flatMapLatest { acum ->
        doze.alePersoaneiIntre(persoanaId, acum.minus(Duration.ofDays(30)), acum)
    }

    val stare: StateFlow<StareFisa> = combine(
        persoane.dupaIdFlow(persoanaId),
        tratamente.alePersoanei(persoanaId),
        dozeRecenteFlux,
        dispozitive.toate(),
        momentul,
    ) { persoana, toateTratamentele, dozeRecente, toateDispozitivele, acum ->
        val cuIstoric = dozeRecente
            .filter { it.stare != StareDoza.IN_ASTEPTARE }
            .map { it.tratamentId }
            .toSet()

        val inFisa = toateTratamentele.map {
            TratamentInFisa(tratament = it, poateFiSters = it.id !in cuIstoric)
        }

        StareFisa(
            persoana = persoana,
            active = inFisa.filter { it.tratament.activ },
            oprite = inFisa.filterNot { it.tratament.activ },
            // Aceeasi regula ca ecranul de istoric, dintr-un singur loc: doua
            // definitii ale aderentei ar ajunge sa afiseze doua procente diferite
            // pentru aceleasi doze.
            aderenta = aderentaDin(
                dozeRecente.map { DozaInIstoric(it.programatLa, it.stare) },
                acum,
            ),
            dispozitive = toateDispozitivele,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StareFisa())

    fun salveaza(persoana: Persoana) = viewModelScope.launch {
        servicii.salveazaPersoana(persoana.copy(initiala = persoana.nume.take(1).uppercase()))
    }

    fun comutaActiv(tratament: Tratament) = viewModelScope.launch {
        servicii.salveazaTratament(tratament.copy(activ = !tratament.activ))
    }

    fun sterge(tratamentId: String) = viewModelScope.launch {
        servicii.stergeTratament(tratamentId)
    }
}
