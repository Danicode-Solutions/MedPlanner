package com.medplanner.ui.alarma

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.alarm.ContinutAlarma
import com.medplanner.alarm.PregatireAlarma
import com.medplanner.alarm.SetariAlarme
import com.medplanner.aplicatie.ServiciiDoze
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ModelAlarma @Inject constructor(
    private val pregatire: PregatireAlarma,
    private val servicii: ServiciiDoze,
    val setari: SetariAlarme,
) : ViewModel() {

    private val _continut = MutableStateFlow<ContinutAlarma?>(null)
    val continut: StateFlow<ContinutAlarma?> = _continut

    fun incarca(dozaIds: List<String>) {
        val primul = dozaIds.firstOrNull() ?: return
        viewModelScope.launch { _continut.value = pregatire.continut(primul) }
    }

    fun amLuatTot(dozaIds: List<String>, laFinal: () -> Unit) = viewModelScope.launch {
        dozaIds.forEach { servicii.confirma(it) }
        laFinal()
    }

    fun amLuat(dozaId: String) = viewModelScope.launch { servicii.confirma(dozaId) }

    fun amana(dozaIds: List<String>, minute: Long, laFinal: () -> Unit) = viewModelScope.launch {
        dozaIds.forEach { servicii.amana(it, minute) }
        laFinal()
    }

    fun sar(dozaIds: List<String>, laFinal: () -> Unit) = viewModelScope.launch {
        dozaIds.forEach { servicii.sari(it) }
        laFinal()
    }
}
