package com.medplanner.domain.dozare

import java.time.Instant
import java.time.LocalDateTime

/**
 * O doza planificata, inainte de a fi scrisa in baza.
 *
 * [local] este ora locala intentionata de utilizator, pastrata pentru afisare si diagnostic.
 * [instant] este momentul absolut calculat cu fusul curent al dispozitivului.
 */
data class OcurentaPlanificata(
    val local: LocalDateTime,
    val instant: Instant,
)
