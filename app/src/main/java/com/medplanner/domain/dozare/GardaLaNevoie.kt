package com.medplanner.domain.dozare

import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.Program
import java.time.Instant
import java.time.temporal.ChronoUnit

sealed interface RezultatGarda {
    data object Permis : RezultatGarda
    data class PreaDevreme(val minuteRamase: Long) : RezultatGarda
    data class MaximAtins(val maxim: Int) : RezultatGarda
}

/**
 * Verifica daca o doza la nevoie poate fi luata acum.
 *
 * Rezultatul este informativ. Interfata AVERTIZEAZA, nu blocheaza:
 * aplicatia nu stie mai bine decat omul care are durere.
 */
object GardaLaNevoie {

    fun verifica(
        program: Program.LaNevoie,
        dozeAzi: List<Doza>,
        acum: Instant,
    ): RezultatGarda {
        val confirmate = dozeAzi.mapNotNull { it.confirmatLa }

        program.maximZilnic?.let { maxim ->
            if (confirmate.size >= maxim) return RezultatGarda.MaximAtins(maxim)
        }

        program.intervalMinimMinute?.let { minim ->
            val ultima = confirmate.maxOrNull() ?: return RezultatGarda.Permis
            val trecute = ChronoUnit.MINUTES.between(ultima, acum)
            if (trecute < minim) return RezultatGarda.PreaDevreme(minim - trecute)
        }

        return RezultatGarda.Permis
    }
}
