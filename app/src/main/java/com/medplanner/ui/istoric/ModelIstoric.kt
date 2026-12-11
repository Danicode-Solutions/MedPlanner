package com.medplanner.ui.istoric

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.istoric.IntrareIstoric
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.istoric.statisticiDin
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.prezentare.descrie
import com.medplanner.domain.raport.AntetRaport
import com.medplanner.domain.raport.RaportMedic
import com.medplanner.domain.raport.TratamentInRaport
import com.medplanner.domain.raport.construiesteRaport as construiesteRaportDinDomeniu
import com.medplanner.ui.Rute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** Intervalele oferite pe ecran. Trei alegeri, nu un selector de date. */
val INTERVALE: List<Int> = listOf(7, 30, 90)

data class RandIstoric(
    val dozaId: String,
    val zi: LocalDate,
    val ora: LocalTime,
    val denumire: String,
    val dozaText: String,
    val numePersoana: String,
    val initiala: String,
    val culoare: Int,
    val stare: StareDoza,
    /** O doza in asteptare a carei ora a trecut e o restanta; una viitoare nu e. */
    val trecuta: Boolean,
    val intarziereMinute: Long?,
    val confirmatLaOra: LocalTime?,
)

data class StareIstoric(
    val zile: List<Pair<LocalDate, List<RandIstoric>>> = emptyList(),
    val statistici: StatisticiIstoric = StatisticiIstoric.GOALA,
    val persoane: List<Persoana> = emptyList(),
    val persoanaFiltrata: String? = null,
    val zileInapoi: Int = 30,
) {
    /**
     * Persoana despre care ar fi raportul.
     *
     * Cand exista o singura persoana, ea e subinteleasa: filtrul nici nu se
     * afiseaza in acel caz — n-are rost o alegere intre una singura — deci
     * `persoanaFiltrata` ramane goala si nimic n-ar mai putea-o umple. Fara
     * regula asta, raportul e imposibil de generat exact in gospodaria cea mai
     * obisnuita, cu un singur pacient.
     */
    val persoanaPentruRaport: String?
        get() = persoanaFiltrata ?: persoane.singleOrNull()?.id
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ModelIstoric @Inject constructor(
    doze: DozaRepository,
    persoane: PersoanaRepository,
    private val tratamente: TratamentRepository,
    private val ceas: Ceas,
    stareSalvata: SavedStateHandle,
) : ViewModel() {

    // Ruta cu persoana preselectata are argumentul; fila din bara de jos nu.
    private val filtru = MutableStateFlow(
        stareSalvata.get<String>(Rute.ARG_PERSOANA_ID)?.takeIf { it.isNotBlank() }
    )
    private val zileInapoi = MutableStateFlow(30)

    /**
     * Fereastra interogarii porneste de la „acum", reinnoit de ecran la fiecare
     * revenire si din minut in minut: cu o fereastra fixata la prima deschidere,
     * dozele din ziua urmatoare n-ar mai intra in lista.
     */
    private val momentul = MutableStateFlow(ceas.acum())

    fun reciteste() {
        momentul.value = ceas.acum()
    }

    /**
     * Filtrele schimba interogarea, nu doar ce se afiseaza. Un `filter` peste un
     * flux fix ar aduce mereu 90 de zile de randuri si ar arunca ce nu foloseste.
     *
     * StateFlow, nu Flow simplu: `construiesteRaport` are nevoie de intrarile deja
     * incarcate, citite sincron, nu de o noua interogare a bazei.
     */
    private val randuri: StateFlow<List<DozaCuContext>> =
        combine(filtru, zileInapoi, momentul) { persoanaId, zile, acum -> Triple(persoanaId, zile, acum) }
            .flatMapLatest { (persoanaId, zile, acum) ->
                doze.istoric(
                    persoanaId = persoanaId,
                    de = acum.minus(Duration.ofDays(zile.toLong())),
                    panaLa = sfarsitulZilei(acum),
                )
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val stare: StateFlow<StareIstoric> = combine(
        randuri,
        persoane.active(),
        filtru,
        zileInapoi,
    ) { lista, toatePersoanele, persoanaFiltrata, zile ->
        val acum = ceas.acum()

        StareIstoric(
            zile = lista
                .map { it.spreRand(acum) }
                .groupBy { it.zi }
                .toList()
                .sortedByDescending { it.first },
            statistici = statisticiDin(lista.map { it.spreIntrare() }, acum),
            persoane = toatePersoanele,
            persoanaFiltrata = persoanaFiltrata,
            zileInapoi = zile,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StareIstoric())

    /**
     * Limita de sus e miezul nopții de azi, nu „acum plus 24 de ore".
     *
     * A doua variantă lăsa dozele de mâine dimineață să intre în listă și punea
     * o grupă „Mâine" într-un ecran numit Istoric. Ziua curentă intră întreagă,
     * ca dozele de azi care încă n-au venit să apară drept „în așteptare".
     */
    private fun sfarsitulZilei(acum: Instant): Instant =
        acum.atZone(ceas.zona())
            .toLocalDate()
            .plusDays(1)
            .atStartOfDay(ceas.zona())
            .toInstant()
            .minusMillis(1)

    fun filtreazaPersoana(id: String?) {
        filtru.value = id
    }

    fun seteazaInterval(zile: Int) {
        zileInapoi.value = zile
    }

    /**
     * Raportul dus la medic: aceeasi persoana, acelasi interval, aceleasi intrari
     * deja incarcate ca ecranul de fata — nicio noua interogare, niciun al doilea
     * calcul al aderentei.
     *
     * `null` cand nu e aleasa nicio persoana: un raport „pentru toata lumea"
     * n-are sens la medic, fiecare pacient are propria hartie.
     */
    suspend fun construiesteRaport(): RaportMedic? {
        val persoanaId = stare.value.persoanaPentruRaport ?: return null
        val persoana = stare.value.persoane.firstOrNull { it.id == persoanaId } ?: return null
        val acum = ceas.acum()
        val zona = ceas.zona()

        val antet = AntetRaport(
            numePersoana = persoana.nume,
            dataNasterii = persoana.dataNasterii,
            medicNume = persoana.medicNume,
            de = acum.minus(Duration.ofDays(zileInapoi.value.toLong())).atZone(zona).toLocalDate(),
            panaLa = acum.atZone(zona).toLocalDate(),
            generatLa = acum.atZone(zona).toLocalDate(),
        )

        val tratamenteRaport = tratamente.alePersoaneiAcum(persoanaId).map {
            TratamentInRaport(denumire = it.denumire, doza = it.doza, descriere = descrie(it))
        }

        return construiesteRaportDinDomeniu(
            antet = antet,
            tratamente = tratamenteRaport,
            intrari = randuri.value.map { it.spreIntrare() },
            acum = acum,
            zona = zona,
        )
    }

    private fun DozaCuContext.spreIntrare() = IntrareIstoric(
        tratamentId = doza.tratamentId,
        denumire = denumire,
        programatLa = Instant.ofEpochMilli(doza.programatLa),
        confirmatLa = doza.confirmatLa?.let(Instant::ofEpochMilli),
        stare = doza.stare,
    )

    private fun DozaCuContext.spreRand(acum: Instant): RandIstoric {
        val programat = Instant.ofEpochMilli(doza.programatLa)
        val confirmat = doza.confirmatLa?.let(Instant::ofEpochMilli)

        return RandIstoric(
            dozaId = doza.id,
            zi = doza.programatLocal.toLocalDate(),
            ora = doza.programatLocal.toLocalTime(),
            denumire = denumire,
            dozaText = dozaText,
            numePersoana = numePersoana,
            initiala = initiala,
            culoare = culoare,
            stare = doza.stare,
            trecuta = !programat.isAfter(acum),
            intarziereMinute = confirmat
                ?.let { Duration.between(programat, it).toMinutes().coerceAtLeast(0L) },
            confirmatLaOra = confirmat?.atZone(ceas.zona())?.toLocalTime(),
        )
    }
}
