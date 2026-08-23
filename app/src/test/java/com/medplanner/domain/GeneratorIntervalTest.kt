package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.dozare.GeneratorOcurente
import com.medplanner.domain.model.Terminare
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.tratamentInterval
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class GeneratorIntervalTest {

    private val generator = GeneratorOcurente(ZONA_RO)
    private val start = LocalDate.of(2026, 9, 1)

    @Test
    fun `la fiecare opt ore de la sase produce trei doze pe zi`() {
        val tratament = tratamentInterval(
            oraAncora = LocalTime.of(6, 0),
            intervalOre = 8,
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start)

        assertThat(ocurente.map { it.local.toLocalTime() })
            .containsExactly(LocalTime.of(6, 0), LocalTime.of(14, 0), LocalTime.of(22, 0))
            .inOrder()
    }

    @Test
    fun `orele raman ancorate si a doua zi`() {
        val tratament = tratamentInterval(
            oraAncora = LocalTime.of(6, 0),
            intervalOre = 8,
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(1))

        assertThat(ocurente).hasSize(6)
        assertThat(ocurente.last().local).isEqualTo(start.plusDays(1).atTime(22, 0))
    }

    @Test
    fun `un interval care nu imparte exact douazeci si patru aluneca peste zile`() {
        val tratament = tratamentInterval(
            oraAncora = LocalTime.of(8, 0),
            intervalOre = 5,
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(1))

        assertThat(ocurente.map { it.local })
            .containsExactly(
                start.atTime(8, 0),
                start.atTime(13, 0),
                start.atTime(18, 0),
                start.atTime(23, 0),
                start.plusDays(1).atTime(4, 0),
                start.plusDays(1).atTime(9, 0),
                start.plusDays(1).atTime(14, 0),
                start.plusDays(1).atTime(19, 0),
            )
            .inOrder()
    }

    @Test
    fun `fereastra taie inceputul fara sa deplaseze ancora`() {
        val tratament = tratamentInterval(
            oraAncora = LocalTime.of(6, 0),
            intervalOre = 8,
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start.plusDays(2), start.plusDays(2))

        assertThat(ocurente.map { it.local.toLocalTime() })
            .containsExactly(LocalTime.of(6, 0), LocalTime.of(14, 0), LocalTime.of(22, 0))
            .inOrder()
    }

    @Test
    fun `terminarea dupa doua zile opreste generarea la sfarsitul zilei a doua`() {
        val tratament = tratamentInterval(
            oraAncora = LocalTime.of(6, 0),
            intervalOre = 8,
            dataStart = start,
            terminare = Terminare.DupaNZile(2),
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(30))

        assertThat(ocurente).hasSize(6)
        assertThat(ocurente.last().local).isEqualTo(start.plusDays(1).atTime(22, 0))
    }
}
