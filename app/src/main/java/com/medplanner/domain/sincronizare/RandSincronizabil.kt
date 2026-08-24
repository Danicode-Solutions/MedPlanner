package com.medplanner.domain.sincronizare

import com.medplanner.domain.model.StareDoza

/**
 * Ce trebuie sa stie fuziunea despre un rand, indiferent ce fel de rand e.
 *
 * Entitatile Room o implementeaza. Fuziunea nu stie de Room si nu are nevoie:
 * asa se poate rula de o mie de ori intr-o secunda, in orice combinatie.
 */
interface RandSincronizabil {
    val id: String
    val modificatLa: Long
    val dispozitivOrigine: String
}

/**
 * O doza are o regula de fuziune proprie, pentru ca starea ei descrie un fapt
 * din lumea reala, nu doar continutul unui camp.
 */
interface DozaSincronizabila : RandSincronizabil {
    val stare: StareDoza
    val confirmatLa: Long?
}
