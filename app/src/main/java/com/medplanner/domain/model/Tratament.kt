package com.medplanner.domain.model

import java.time.LocalDate

data class Tratament(
    val id: String,
    val gospodarieId: String,
    val persoanaId: String,
    val denumire: String,
    val doza: String,
    val forma: FormaMedicament,
    val pozaCale: String? = null,
    val note: String? = null,
    val relatieMasa: RelatieMasa = RelatieMasa.INDIFERENT,
    val dataStart: LocalDate,
    val terminare: Terminare,
    val program: Program,
    val stocCurent: Double? = null,
    val unitatePeDoza: Double = 1.0,
    val pragZile: Int? = null,
    val activ: Boolean = true,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean = false,
    val sincronizatLa: Long? = null,
)
