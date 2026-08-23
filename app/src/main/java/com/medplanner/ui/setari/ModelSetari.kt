package com.medplanner.ui.setari

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.alarm.AutoTestAlarme
import com.medplanner.alarm.SetariAlarme
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.domain.model.Persoana
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
) : ViewModel() {

    private val _durataSunare = MutableStateFlow(setari.durataSunareMinute)
    val durataSunare: StateFlow<Int> = _durataSunare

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
