package com.medplanner.ui.setari

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.alarm.AutoTestAlarme
import com.medplanner.alarm.MotorVeghe
import com.medplanner.alarm.SetariAlarme
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.domain.model.Persoana
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ModelSetari @Inject constructor(
    persoane: PersoanaRepository,
    private val servicii: ServiciiDoze,
    private val autoTest: AutoTestAlarme,
    private val setari: SetariAlarme,
    private val dispozitive: DispozitivRepository,
    private val motorVeghe: MotorVeghe,
) : ViewModel() {

    private val _durataSunare = MutableStateFlow(setari.durataSunareMinute)
    val durataSunare: StateFlow<Int> = _durataSunare

    private val identitateProprie = MutableStateFlow<String?>(null)

    val acestTelefon: StateFlow<StareAcestTelefon> = combine(
        dispozitive.toate(),
        identitateProprie,
    ) { toate, alMeuId ->
        val alMeu = toate.firstOrNull { it.id == alMeuId }
        StareAcestTelefon(
            nume = alMeu?.nume ?: "Acest telefon",
            esteIngrijitor = alMeu?.esteIngrijitor == true,
            alteDispozitive = toate.filterNot { it.id == alMeuId }.map { it.nume },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StareAcestTelefon())

    init {
        viewModelScope.launch {
            dispozitive.asiguraRandulMeu()
            identitateProprie.value = dispozitive.alMeu()?.id
        }
    }

    fun redenumesteTelefonul(nume: String) = viewModelScope.launch {
        dispozitive.redenumeste(nume)
    }

    /**
     * Re-armarea de dupa schimbarea rolului e obligatorie.
     *
     * Fara ea, cineva care bifeaza „sunt ingrijitor" nu primeste nicio veghe
     * pana la urmatoarea mutatie de doza — deci, daca nu se intampla nimic pana
     * seara, pana seara.
     */
    fun seteazaIngrijitor(este: Boolean) = viewModelScope.launch {
        dispozitive.seteazaIngrijitor(este)
        motorVeghe.rearmeaza("schimbare rol")
    }

    val arhivate: StateFlow<List<Persoana>> = persoane.toate()
        .map { lista -> lista.filterNot { it.activa } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun seteazaDurataSunare(minute: Int) {
        setari.durataSunareMinute = minute
        _durataSunare.value = minute
    }

    fun porneșteAutoTest() = autoTest.porneste()

    fun reactiveaza(persoanaId: String) = viewModelScope.launch {
        servicii.reactiveazaPersoana(persoanaId)
    }
}
