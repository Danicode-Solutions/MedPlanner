package com.medplanner.domain.dozare

import com.medplanner.domain.model.Program
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.model.Tratament
import com.medplanner.domain.model.dataTerminare
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Transforma programul unui tratament in ocurente concrete, intr-o fereastra de date.
 *
 * Orele sunt tinute ca ora locala. Momentul absolut se calculeaza cu [zona],
 * deci la schimbarea fusului sau a orei sezoniere ocurentele viitoare trebuie regenerate.
 */
class GeneratorOcurente(private val zona: ZoneId) {

    fun genereaza(
        tratament: Tratament,
        de: LocalDate,
        panaLa: LocalDate,
    ): List<OcurentaPlanificata> = when (val program = tratament.program) {
        is Program.Programat -> programat(tratament, program, de, panaLa)
        is Program.Interval -> emptyList() // Task 5
        is Program.LaNevoie -> emptyList()
    }

    private fun programat(
        tratament: Tratament,
        program: Program.Programat,
        de: LocalDate,
        panaLa: LocalDate,
    ): List<OcurentaPlanificata> {
        val prima = maxOf(de, tratament.dataStart)
        val ultima = tratament.terminare.dataTerminare(tratament.dataStart)
            ?.let { minOf(panaLa, it) }
            ?: panaLa
        if (prima > ultima) return emptyList()

        val oreSortate = program.ore.sorted()
        val rezultat = mutableListOf<OcurentaPlanificata>()
        var zi = prima
        while (zi <= ultima) {
            if (ziSePotriveste(zi, program, tratament.dataStart)) {
                for (ora in oreSortate) {
                    rezultat += ocurenta(LocalDateTime.of(zi, ora))
                }
            }
            zi = zi.plusDays(1)
        }
        return rezultat.sortedBy { it.instant }
    }

    private fun ziSePotriveste(
        zi: LocalDate,
        program: Program.Programat,
        dataStart: LocalDate,
    ): Boolean = when (program.tipar) {
        TiparZile.ZILNIC -> true
        TiparZile.ZILE_SAPTAMANA -> zi.dayOfWeek in program.zileSaptamana
        TiparZile.LA_N_ZILE -> {
            val n = program.intervalZile ?: 1
            ChronoUnit.DAYS.between(dataStart, zi) % n == 0L
        }
    }

    private fun ocurenta(local: LocalDateTime) =
        OcurentaPlanificata(local = local, instant = local.atZone(zona).toInstant())
}
