package com.medplanner.ui.setari

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.data.db.dao.StareSincronizareDao
import com.medplanner.data.sincronizare.Outbox
import com.medplanner.data.sincronizare.Sincronizator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ModelSincronizare @Inject constructor(
    private val sincronizator: Sincronizator,
    private val outbox: Outbox,
    private val stare: StareSincronizareDao,
) : ViewModel() {

    private val _stare = MutableStateFlow(StareEcranSincronizare())
    val stareEcran: StateFlow<StareEcranSincronizare> = _stare

    init {
        viewModelScope.launch { reciteste() }
    }

    fun sincronizeazaAcum() = viewModelScope.launch {
        _stare.value = _stare.value.copy(inLucru = true, esec = null)

        val raport = sincronizator.ruleaza("manual")

        reciteste()
        _stare.value = _stare.value.copy(inLucru = false, esec = raport.esec)
    }

    /**
     * Numarul de randuri care asteapta se citeste din outbox, nu se tine
     * separat: o a doua numaratoare ar putea sa nu fie de acord cu prima, iar
     * utilizatorul ar vedea „0 modificari asteapta" langa date netrimise.
     */
    private suspend fun reciteste() {
        _stare.value = _stare.value.copy(
            ultimaRunda = stare.citeste()?.ultimaRunda,
            deTrimis = outbox.aduna().numarRanduri,
        )
    }
}
