package com.medplanner.domain.model

import java.time.Instant
import java.time.LocalDateTime

data class Doza(
    val id: String,
    val gospodarieId: String,
    val tratamentId: String,
    val persoanaId: String,
    val programatLa: Instant,
    val programatLocal: LocalDateTime,
    val stare: StareDoza = StareDoza.IN_ASTEPTARE,
    val amanatPanaLa: Instant? = null,
    val numarAmanari: Int = 0,
    val declansatLa: Instant? = null,
    val confirmatLa: Instant? = null,
    val nota: String? = null,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean = false,
    val sincronizatLa: Long? = null,
) {
    /** Momentul la care doza trebuie sa sune acum, tinand cont de amanari. */
    val oraEfectiva: Instant get() = amanatPanaLa ?: programatLa
}
