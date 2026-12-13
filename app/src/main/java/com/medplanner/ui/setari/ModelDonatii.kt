package com.medplanner.ui.setari

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.donatii.Donatii
import com.medplanner.donatii.StareDonatii
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ModelDonatii @Inject constructor(
    private val donatii: Donatii,
) : ViewModel() {

    val stare: StateFlow<StareDonatii> = donatii.stare

    init {
        viewModelScope.launch { donatii.pregateste() }
    }

    /** Activitatea nu se pastreaza in model; vine doar la apel. */
    fun doneaza(activitate: Activity, idProdus: String) = donatii.doneaza(activitate, idProdus)

    fun inchideMesajul() = donatii.inchideMesajul()
}
