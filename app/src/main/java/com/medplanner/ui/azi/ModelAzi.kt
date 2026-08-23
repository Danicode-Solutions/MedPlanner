package com.medplanner.ui.azi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.alarm.SetariAlarme
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.dozare.RezultatGarda
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.Tratament
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

sealed interface RezultatConfirmare {
    data object Reusit : RezultatConfirmare
    data object OraInViitor : RezultatConfirmare
}

data class TratamentLaNevoie(
    val tratament: Tratament,
    val ultimaLuare: Instant?,
)

data class StareAzi(
    val restante: List<DozaCuContext> = emptyList(),
    val aziDupaOra: List<Pair<LocalTime, List<DozaCuContext>>> = emptyList(),
    val laNevoie: List<TratamentLaNevoie> = emptyList(),
    val persoane: List<Persoana> = emptyList(),
    val persoanaFiltrata: String? = null,
)

/**
 * Toate scrierile deleaga lui [ServiciiDoze]. Un apel direct la repository
 * pentru scriere ar sari peste regenerare si peste re-armarea alarmei.
 */
@HiltViewModel
class ModelAzi @Inject constructor(
    doze: DozaRepository,
    tratamente: TratamentRepository,
    persoane: PersoanaRepository,
    private val servicii: ServiciiDoze,
    private val ceas: Ceas,
    val setari: SetariAlarme,
) : ViewModel() {

    private val filtru = MutableStateFlow<String?>(null)

    private val azi: LocalDate = ceas.acum().atZone(ceas.zona()).toLocalDate()
    private val inceputulZilei = azi.atStartOfDay(ceas.zona()).toInstant()
    private val sfarsitulZilei = azi.plusDays(1).atStartOfDay(ceas.zona()).toInstant().minusMillis(1)

    /**
     * Pre-combinat, ca interogarea principala sa ramana la cinci fluxuri —
     * `combine` tipizat nu accepta mai multe.
     */
    private val tratamenteLaNevoie = combine(
        tratamente.activeFlow(),
        doze.ultimeleLuari(),
    ) { toate, ultime ->
        toate.filter { it.program is Program.LaNevoie }
            .map { TratamentLaNevoie(it, ultime[it.id]) }
    }

    val stare: StateFlow<StareAzi> = combine(
        doze.restanteCuContext(ceas.acum()),
        doze.cuContextIntre(inceputulZilei, sfarsitulZilei),
        tratamenteLaNevoie,
        persoane.active(),
        filtru,
    ) { restante, aleZilei, laNevoie, toatePersoanele, persoanaFiltrata ->
        val potrivite: (String) -> Boolean = { persoanaFiltrata == null || it == persoanaFiltrata }

        StareAzi(
            restante = restante.filter { potrivite(it.doza.persoanaId) },
            aziDupaOra = aleZilei
                .filter { potrivite(it.doza.persoanaId) }
                .groupBy { it.doza.programatLocal.toLocalTime() }
                .toList()
                .sortedBy { it.first },
            laNevoie = laNevoie.filter { potrivite(it.tratament.persoanaId) },
            persoane = toatePersoanele,
            persoanaFiltrata = persoanaFiltrata,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StareAzi())

    fun filtreazaPersoana(id: String?) {
        filtru.value = id
    }

    fun confirma(dozaId: String) = viewModelScope.launch {
        servicii.confirma(dozaId)
    }

    /**
     * Bifare retroactiva. Validarea e sincrona ca ecranul sa poata afisa imediat
     * refuzul; scrierea pleaca asincron.
     *
     * Se accepta doar ore din trecut: „am luat la 23:00" apasat la ora 12:00 e o
     * greseala de degete, nu o intentie.
     */
    fun confirmaLaOra(dozaId: String, ora: LocalTime): RezultatConfirmare {
        val momentul = ceas.acum().atZone(ceas.zona()).with(ora).toInstant()
        if (momentul.isAfter(ceas.acum())) return RezultatConfirmare.OraInViitor

        viewModelScope.launch { servicii.confirma(dozaId, momentul) }
        return RezultatConfirmare.Reusit
    }

    fun sari(dozaId: String) = viewModelScope.launch {
        servicii.sari(dozaId)
    }

    /**
     * Rezultatul gardii se publica pentru afisare. Doza s-a scris oricum —
     * garda avertizeaza, nu blocheaza.
     */
    private val _avertismentLaNevoie = MutableStateFlow<RezultatGarda?>(null)
    val avertismentLaNevoie: StateFlow<RezultatGarda?> = _avertismentLaNevoie

    fun amLuatAcum(tratamentId: String) = viewModelScope.launch {
        val rezultat = servicii.inregistreazaLaNevoie(tratamentId)
        _avertismentLaNevoie.value = rezultat.takeIf { it != RezultatGarda.Permis }
    }

    fun inchideAvertismentul() {
        _avertismentLaNevoie.value = null
    }

    /** Paleativul pentru restantele care se aduna: dozele nu expira automat. */
    fun marcheazaToateSarite() = viewModelScope.launch {
        stare.value.restante.forEach { servicii.sari(it.doza.id) }
    }

    fun amana(dozaId: String, minute: Long) = viewModelScope.launch {
        servicii.amana(dozaId, minute)
    }
}
