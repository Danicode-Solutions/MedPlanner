package com.medplanner.ui.persoane

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.StareDoza
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class PersoanaCuRezumat(
    val persoana: Persoana,
    val dozeAzi: Int,
    val luateAzi: Int,
    val restante: Int,
)

@HiltViewModel
class ModelPersoane @Inject constructor(
    persoane: PersoanaRepository,
    doze: DozaRepository,
    private val servicii: ServiciiDoze,
    private val ceas: Ceas,
    private val identitate: IdentitateDispozitiv,
) : ViewModel() {

    /**
     * Ziua si pragul restantelor se socotesc din „acum", reinnoit de ecran la
     * fiecare revenire si din minut in minut: cu un moment fixat la crearea
     * modelului, a doua zi ar fi aratat dozele de ieri, iar restantele aparute
     * intre timp n-ar fi aparut deloc.
     */
    private val momentul = MutableStateFlow(ceas.acum())

    fun reciteste() {
        momentul.value = ceas.acum()
    }

    private class DateleZilei(val aleZilei: List<DozaCuContext>, val restante: List<DozaCuContext>)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dateleZilei = momentul.flatMapLatest { acum ->
        val azi = acum.atZone(ceas.zona()).toLocalDate()
        val inceputulZilei = azi.atStartOfDay(ceas.zona()).toInstant()
        val sfarsitulZilei = azi.plusDays(1).atStartOfDay(ceas.zona()).toInstant().minusMillis(1)
        combine(
            doze.cuContextIntre(inceputulZilei, sfarsitulZilei),
            doze.restanteCuContext(acum),
        ) { aleZilei, restante -> DateleZilei(aleZilei, restante) }
    }

    /**
     * Rezumatul se calculeaza in Kotlin peste fluxurile existente, nu printr-o
     * interogare cu GROUP BY. Pentru o familie, diferenta de cost e nula, iar
     * codul se citeste fara sa deschizi si SQL-ul.
     */
    val stare: StateFlow<List<PersoanaCuRezumat>> = combine(
        persoane.toate(),
        dateleZilei,
    ) { toate, zi ->
        val aleZilei = zi.aleZilei
        val restante = zi.restante
        toate.map { persoana ->
            val aleEi = aleZilei.filter { it.doza.persoanaId == persoana.id }
            PersoanaCuRezumat(
                persoana = persoana,
                dozeAzi = aleEi.size,
                luateAzi = aleEi.count { it.doza.stare == StareDoza.LUATA },
                restante = restante.count { it.doza.persoanaId == persoana.id },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun adauga(nume: String, culoare: Int) = viewModelScope.launch {
        val acum = ceas.acum().toEpochMilli()
        servicii.salveazaPersoana(
            Persoana(
                id = UUID.randomUUID().toString(),
                gospodarieId = identitate.gospodarieId,
                nume = nume.trim(),
                culoare = culoare,
                initiala = nume.trim().take(1).uppercase(),
                creatLa = acum,
                modificatLa = acum,
                dispozitivOrigine = identitate.dispozitivId,
            )
        )
    }

    fun arhiveaza(persoanaId: String) = viewModelScope.launch {
        servicii.arhiveazaPersoana(persoanaId)
    }

    fun reactiveaza(persoanaId: String) = viewModelScope.launch {
        servicii.reactiveazaPersoana(persoanaId)
    }
}
