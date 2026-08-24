package com.medplanner.domain.prezentare

import kotlin.math.roundToInt

/**
 * Fractia de aderenta, ca procent intreg.
 *
 * Rotunjire, nu trunchiere. Doua motive, si al doilea e mai urat decat primul:
 *
 * 29 luate din 30 inseamna 96,7% — trunchiat, „96%", cu un punct pierdut fara
 * motiv. Iar in virgula mobila `0.57 * 100` da 56.999999999999993, deci 57 de
 * doze din 100 s-ar fi afisat „56%" pe hartia dusa la medic.
 *
 * Sta in domeniu, intr-un singur loc, fiindca acelasi numar apare pe ecranul de
 * Istoric, in fisa persoanei si in raport. Trei formatari separate ar diverge la
 * prima atingere a uneia dintre ele.
 */
fun caProcent(fractie: Double): Int = (fractie * 100).roundToInt()
