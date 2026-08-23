package com.medplanner.domain.model

import java.time.DayOfWeek
import java.time.LocalTime

sealed interface Program {

    /** Ore fixe, filtrate dupa un tipar de zile. */
    data class Programat(
        val ore: List<LocalTime>,
        val tipar: TiparZile,
        val zileSaptamana: Set<DayOfWeek> = emptySet(),
        val intervalZile: Int? = null,
    ) : Program {
        init {
            require(ore.isNotEmpty()) { "Un program cu ore fixe are nevoie de cel putin o ora." }
            if (tipar == TiparZile.ZILE_SAPTAMANA) {
                require(zileSaptamana.isNotEmpty()) { "Tiparul pe zile de saptamana are nevoie de cel putin o zi." }
            }
            if (tipar == TiparZile.LA_N_ZILE) {
                require((intervalZile ?: 0) >= 1) { "Intervalul in zile trebuie sa fie cel putin 1." }
            }
        }
    }

    /** La fiecare N ore, ancorat la data de start si ora de ancora. */
    data class Interval(
        val oraAncora: LocalTime,
        val intervalOre: Int,
    ) : Program {
        init {
            require(intervalOre >= 1) { "Intervalul in ore trebuie sa fie cel putin 1." }
        }
    }

    /** Fara alarme. Dozele se inregistreaza manual. */
    data class LaNevoie(
        val intervalMinimMinute: Int? = null,
        val maximZilnic: Int? = null,
    ) : Program
}
