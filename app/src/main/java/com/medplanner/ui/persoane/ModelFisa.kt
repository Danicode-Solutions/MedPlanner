package com.medplanner.ui.persoane

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.Tratament
import com.medplanner.ui.Rute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
)

@HiltViewModel
class ModelFisa @Inject constructor(
    persoane: PersoanaRepository,
    tratamente: TratamentRepository,
    doze: DozaRepository,
    private val servicii: ServiciiDoze,
    private val ceas: Ceas,
    stareSalvata: SavedStateHandle,
) : ViewModel() {

    private val persoanaId: String = checkNotNull(stareSalvata[Rute.ARG_ID])

    private val acum = ceas.acum()
    private val cuTreizecideZileInUrma = acum.minus(Duration.ofDays(30))

    val stare: StateFlow<StareFisa> = combine(
        persoane.dupaIdFlow(persoanaId),
        tratamente.alePersoanei(persoanaId),
        doze.alePersoaneiIntre(persoanaId, cuTreizecideZileInUrma, acum),
    ) { persoana, toateTratamentele, dozeRecente ->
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
            aderenta = aderenta(dozeRecente),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StareFisa())

    /**
     * Luate raportat la tot ce ar fi trebuit luat: confirmate, sarite si
     * restante trecute. Dozele viitoare nu intra — inca nu au fost ratate.
     */
    private fun aderenta(doze: List<Doza>): Double? {
        val trecute = doze.filter { !it.programatLa.isAfter(acum) }
        if (trecute.isEmpty()) return null
        return trecute.count { it.stare == StareDoza.LUATA }.toDouble() / trecute.size
    }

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
