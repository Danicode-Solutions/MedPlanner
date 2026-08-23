package com.medplanner.domain.model

import java.time.LocalDate

sealed interface Terminare {
    data object FaraTermen : Terminare
    data class LaData(val data: LocalDate) : Terminare
    data class DupaNZile(val zile: Int) : Terminare
}

/**
 * Ultima zi in care tratamentul mai produce doze, inclusiv.
 * `null` inseamna tratament fara termen.
 */
fun Terminare.dataTerminare(dataStart: LocalDate): LocalDate? = when (this) {
    is Terminare.FaraTermen -> null
    is Terminare.LaData -> data
    is Terminare.DupaNZile -> dataStart.plusDays(zile.toLong() - 1)
}
