package com.medplanner.domain.alarma

import java.time.Instant

/** O alarma armata: pentru ce doza si la ce moment absolut. */
data class AlarmaProgramata(
    val dozaId: String,
    val laMomentul: Instant,
)
