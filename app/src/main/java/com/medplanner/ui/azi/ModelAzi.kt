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
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.Tratament
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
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
    val progres: ProgresZi = ProgresZi(),
    /**
     * Adevarat dupa prima citire din baza. Pana atunci lista de persoane e goala
     * doar fiindca nu s-a incarcat inca, nu fiindca nu exista nimeni.
     */
    val incarcat: Boolean = false,
)

/**
 * „Primii pași" se arata doar la o instalare noua: citirea s-a terminat si nu
 * exista nicio persoana. Fara `incarcat`, cardul ar clipi o fractiune de secunda
 * si la fiecare pornire a unei aplicatii deja folosite.
 */
fun StareAzi.arataPrimiiPasi(): Boolean = incarcat && persoane.isEmpty()

/**
 * Cate doze programate azi s-au luat, pentru bara din antet. Dozele „la
 * nevoie" nu intra: n-au un numar asteptat, deci n-au cum sa „lipseasca".
 */
data class ProgresZi(val luate: Int = 0, val sarite: Int = 0, val total: Int = 0) {
    val fractie: Float get() = if (total == 0) 0f else luate.toFloat() / total

    companion object {
        fun din(doze: List<DozaCuContext>) = ProgresZi(
            luate = doze.count { it.doza.stare == StareDoza.LUATA },
            sarite = doze.count { it.doza.stare == StareDoza.SARITA },
            total = doze.size,
        )
    }
}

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

    /**
     * Momentul fata de care se socotesc ziua si restantele.
     *
     * Nu se fixeaza o data pentru totdeauna: modelul ecranului de pornire
     * traieste cat activitatea, deci si peste noapte. Cu ziua fixata la
     * construire, a doua zi dimineata ecranul ar fi aratat dozele de IERI ca
     * fiind „urmeaza", cu „Am luat" pe ele. Ecranul cheama [reciteste] cand
     * revine in fata si cand trece miezul noptii.
     */
    private val momentul = MutableStateFlow(ceas.acum())

    private class DozeleZilei(val restante: List<DozaCuContext>, val aleZilei: List<DozaCuContext>)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dozeleZilei = momentul.flatMapLatest { acum ->
        val azi: LocalDate = acum.atZone(ceas.zona()).toLocalDate()
        val inceputulZilei = azi.atStartOfDay(ceas.zona()).toInstant()
        val sfarsitulZilei = azi.plusDays(1).atStartOfDay(ceas.zona()).toInstant().minusMillis(1)
        combine(
            doze.restanteCuContext(acum),
            doze.cuContextIntre(inceputulZilei, sfarsitulZilei),
        ) { restante, aleZilei -> DozeleZilei(restante, aleZilei) }
    }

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
        dozeleZilei,
        tratamenteLaNevoie,
        persoane.active(),
        filtru,
    ) { zi, laNevoie, toatePersoanele, persoanaFiltrata ->
        val restante = zi.restante
        val potrivite: (String) -> Boolean = { persoanaFiltrata == null || it == persoanaFiltrata }
        val aleZileiFiltrate = zi.aleZilei.filter { potrivite(it.doza.persoanaId) }
        // „Am luat acum" la un tratament la nevoie scrie o doza LUATA cu ora de
        // acum; in progres ar umfla totalul („1 din 4") cu ceva ce nu era programat.
        val idLaNevoie = laNevoie.mapTo(HashSet()) { it.tratament.id }

        StareAzi(
            restante = restante.filter { potrivite(it.doza.persoanaId) },
            aziDupaOra = aleZileiFiltrate
                .groupBy { it.doza.programatLocal.toLocalTime() }
                .toList()
                .sortedBy { it.first },
            laNevoie = laNevoie.filter { potrivite(it.tratament.persoanaId) },
            persoane = toatePersoanele,
            persoanaFiltrata = persoanaFiltrata,
            progres = ProgresZi.din(aleZileiFiltrate.filterNot { it.doza.tratamentId in idLaNevoie }),
            incarcat = true,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StareAzi())

    fun filtreazaPersoana(id: String?) {
        filtru.value = id
    }

    /** Reciteste ceasul: ziua afisata si pragul restantelor se muta la „acum". */
    fun reciteste() {
        momentul.value = ceas.acum()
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
     *
     * Ora aleasa cade pe ziua dozei, nu pe ziua de azi: pentru doza de ieri de
     * la 21:00, „am luat la 21:30" inseamna ieri la 21:30. Daca ora cade cu
     * peste 12 ore inaintea dozei, e de fapt dupa miezul noptii: doza de 21:00
     * luata la 00:30 s-a luat a doua zi.
     */
    fun confirmaLaOra(dozaId: String, programat: LocalDateTime, ora: LocalTime): RezultatConfirmare {
        val alesLocal = programat.toLocalDate().atTime(ora).let {
            if (it.isBefore(programat.minusHours(12))) it.plusDays(1) else it
        }
        val momentul = alesLocal.atZone(ceas.zona()).toInstant()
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

    /**
     * Paleativul pentru restantele care se aduna: dozele nu expira automat.
     *
     * Primeste id-urile aratate in dialogul de confirmare, nu restantele de
     * „acum": ecranul se reciteste la fiecare minut, iar o doza devenita restanta
     * dupa deschiderea dialogului nu a fost vazuta de utilizator.
     *
     * Din ele se sar doar cele care sunt inca restante: cat timp dialogul sta
     * deschis, o doza poate fi confirmata altfel („Am luat" de pe alarma, sau
     * de pe alt telefon), iar o doza luata nu are voie sa devina sarita.
     */
    fun marcheazaToateSarite(dozaIds: List<String>) = viewModelScope.launch {
        val incaRestante = stare.value.restante.mapTo(HashSet()) { it.doza.id }
        dozaIds.filter { it in incaRestante }.forEach { servicii.sari(it) }
    }

    fun amana(dozaId: String, minute: Long) = viewModelScope.launch {
        servicii.amana(dozaId, minute)
    }
}
