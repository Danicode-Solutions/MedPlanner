package com.medplanner.domain

import java.time.Instant
import java.time.ZoneId

/**
 * Sursa de timp a aplicatiei. Injectata peste tot, niciodata apelata direct ca `Instant.now()`.
 * Motorul de alarme din faza 1B se testeaza inlocuind implementarea, nu asteptand ore reale.
 */
interface Ceas {
    fun acum(): Instant
    fun zona(): ZoneId
}
