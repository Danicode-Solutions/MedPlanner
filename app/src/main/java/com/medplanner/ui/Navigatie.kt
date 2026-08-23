package com.medplanner.ui

import androidx.annotation.StringRes
import com.medplanner.R

/**
 * Bara de jos afiseaza SI text, nu doar simbol — cerinta de accesibilitate,
 * nu preferinta estetica.
 */
enum class Destinatie(val ruta: String, @StringRes val eticheta: Int, val simbol: String) {
    AZI("azi", R.string.nav_azi, "◉"),
    ISTORIC("istoric", R.string.nav_istoric, "▤"),
    PERSOANE("persoane", R.string.nav_persoane, "☰"),
    SETARI("setari", R.string.nav_setari, "⚙"),
}

/** Rute care nu apar in bara de jos. */
object Rute {
    const val FISA_PERSOANA = "persoana/{id}"
    // Segmente distincte, nu „tratament/nou" versus „tratament/{id}": al doilea
    // tipar ar prinde si primul drum, cu id-ul „nou".
    const val ASISTENT_NOU = "tratament/nou?persoanaId={persoanaId}"
    const val ASISTENT_EDITARE = "tratament/editare/{id}"

    /**
     * Acelasi ecran ca fila ISTORIC, dar cu persoana preselectata. Ruta e
     * separata pentru ca bara de jos naviga catre un tipar, nu catre o valoare.
     */
    const val ISTORIC_PERSOANA = "istoric/{persoanaId}"

    const val ARG_ID = "id"
    const val ARG_PERSOANA_ID = "persoanaId"

    fun fisaPersoana(id: String) = "persoana/$id"
    fun istoricPersoana(persoanaId: String) = "istoric/$persoanaId"
    fun tratamentNou(persoanaId: String?) = "tratament/nou?persoanaId=${persoanaId.orEmpty()}"
    fun tratamentEditare(id: String) = "tratament/editare/$id"
}
