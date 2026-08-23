package com.medplanner.ui

import androidx.annotation.StringRes
import com.medplanner.R

/**
 * Bara de jos afiseaza SI text, nu doar simbol — cerinta de accesibilitate,
 * nu preferinta estetica.
 */
enum class Destinatie(val ruta: String, @StringRes val eticheta: Int, val simbol: String) {
    AZI("azi", R.string.nav_azi, "◉"),
    PERSOANE("persoane", R.string.nav_persoane, "☰"),
    SETARI("setari", R.string.nav_setari, "⚙"),
}

/** Rute care nu apar in bara de jos. */
object Rute {
    const val FISA_PERSOANA = "persoana/{id}"
    const val ASISTENT_NOU = "tratament/nou?persoanaId={persoanaId}"
    const val ASISTENT_EDITARE = "tratament/{id}"

    const val ARG_ID = "id"
    const val ARG_PERSOANA_ID = "persoanaId"

    fun fisaPersoana(id: String) = "persoana/$id"
    fun tratamentNou(persoanaId: String?) = "tratament/nou?persoanaId=${persoanaId.orEmpty()}"
    fun tratamentEditare(id: String) = "tratament/$id"
}
