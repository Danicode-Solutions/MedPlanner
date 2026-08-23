package com.medplanner.domain.stoc

import com.medplanner.domain.model.Program
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.model.Tratament

/**
 * Estimeaza cat mai ajunge stocul unui tratament.
 *
 * Pentru tratamentele la nevoie nu se calculeaza nimic: consumul este imprevizibil
 * si o estimare inventata ar fi mai rea decat absenta ei.
 */
object CalculStoc {

    fun dozePeZi(program: Program): Double? = when (program) {
        is Program.Programat -> when (program.tipar) {
            TiparZile.ZILNIC -> program.ore.size.toDouble()
            TiparZile.ZILE_SAPTAMANA -> program.ore.size * program.zileSaptamana.size / 7.0
            TiparZile.LA_N_ZILE -> program.ore.size / (program.intervalZile ?: 1).toDouble()
        }
        is Program.Interval -> 24.0 / program.intervalOre
        is Program.LaNevoie -> null
    }

    fun consumMediuZilnic(tratament: Tratament): Double? =
        dozePeZi(tratament.program)?.times(tratament.unitatePeDoza)

    fun zileRamase(tratament: Tratament): Double? {
        val stoc = tratament.stocCurent ?: return null
        val consum = consumMediuZilnic(tratament) ?: return null
        if (consum <= 0.0) return null
        return stoc / consum
    }

    fun subPrag(tratament: Tratament): Boolean {
        val prag = tratament.pragZile ?: return false
        val zile = zileRamase(tratament) ?: return false
        return zile < prag
    }
}
