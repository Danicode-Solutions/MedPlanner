package com.medplanner.ui.sanatate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.alarm.AutoTestAlarme
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.RezultatProba
import com.medplanner.alarm.RezumatSanatate
import com.medplanner.data.db.entitate.EvenimentAlarmaEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import javax.inject.Inject

data class StareSanatate(
    val rezumat: RezumatSanatate? = null,
    val evenimente: List<EvenimentAlarmaEntity> = emptyList(),
    val probe: List<RezultatProba> = emptyList(),
)

@HiltViewModel
class ModelSanatate @Inject constructor(
    private val jurnal: JurnalAlarme,
    private val autoTest: AutoTestAlarme,
) : ViewModel() {

    private val _stare = MutableStateFlow(StareSanatate())
    val stare: StateFlow<StareSanatate> = _stare

    fun reincarca() = viewModelScope.launch {
        val fereastra = Duration.ofDays(7)
        _stare.value = StareSanatate(
            rezumat = jurnal.rezumat(fereastra),
            evenimente = jurnal.evenimente(fereastra),
            probe = autoTest.rezultate(),
        )
    }
}
