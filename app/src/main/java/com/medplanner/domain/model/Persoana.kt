package com.medplanner.domain.model

import java.time.LocalDate

data class Persoana(
    val id: String,
    val gospodarieId: String,
    val nume: String,
    val dataNasterii: LocalDate? = null,
    val culoare: Int,
    val initiala: String,
    val note: String = "",
    val medicNume: String? = null,
    val medicTelefon: String? = null,
    val activa: Boolean = true,
    val dispozitivProprietarId: String? = null,
    val escaladareMinute: Int? = null,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean = false,
    val sincronizatLa: Long? = null,
)
