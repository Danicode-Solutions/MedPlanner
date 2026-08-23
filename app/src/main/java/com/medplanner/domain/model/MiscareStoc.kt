package com.medplanner.domain.model

import java.time.Instant

data class MiscareStoc(
    val id: String,
    val gospodarieId: String,
    val tratamentId: String,
    val delta: Double,
    val motiv: MotivStoc,
    val dozaId: String? = null,
    val laData: Instant,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean = false,
    val sincronizatLa: Long? = null,
)
