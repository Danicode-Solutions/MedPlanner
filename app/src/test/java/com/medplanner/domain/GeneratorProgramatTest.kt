package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.dozare.GeneratorOcurente
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.TiparZile
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.tratamentProgramat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class GeneratorProgramatTest {

    private val generator = GeneratorOcurente(ZONA_RO)
    private val start = LocalDate.of(2026, 9, 1) // marti

    @Test
    fun `trei ore pe zi timp de trei zile produc noua ocurente in ordine`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(22, 0), LocalTime.of(8, 0), LocalTime.of(14, 0)),
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(2))

        assertThat(ocurente).hasSize(9)
        assertThat(ocurente.map { it.local }).isInOrder()
        assertThat(ocurente.first().local).isEqualTo(start.atTime(8, 0))
        assertThat(ocurente.last().local).isEqualTo(start.plusDays(2).atTime(22, 0))
    }

    @Test
    fun `tiparul pe zile de saptamana produce doze numai in zilele alese`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            tipar = TiparZile.ZILE_SAPTAMANA,
            zileSaptamana = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(6))

        assertThat(ocurente).hasSize(3)
        assertThat(ocurente.map { it.local.dayOfWeek })
            .containsExactly(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY, DayOfWeek.MONDAY)
            .inOrder()
    }

    @Test
    fun `la fiecare doua zile se numara de la data de start`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            tipar = TiparZile.LA_N_ZILE,
            intervalZile = 2,
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(4))

        assertThat(ocurente.map { it.local.toLocalDate() })
            .containsExactly(start, start.plusDays(2), start.plusDays(4))
            .inOrder()
    }

    @Test
    fun `nu se genereaza nimic inainte de data de start`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            dataStart = start.plusDays(3),
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(5))

        assertThat(ocurente.map { it.local.toLocalDate() })
            .containsExactly(start.plusDays(3), start.plusDays(4), start.plusDays(5))
            .inOrder()
    }

    @Test
    fun `un tratament de sapte zile se opreste in a saptea zi`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            dataStart = start,
            terminare = Terminare.DupaNZile(7),
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(30))

        assertThat(ocurente).hasSize(7)
        assertThat(ocurente.last().local.toLocalDate()).isEqualTo(start.plusDays(6))
    }

    @Test
    fun `fereastra de generare taie rezultatul la ambele capete`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start.plusDays(2), start.plusDays(4))

        assertThat(ocurente.map { it.local.toLocalDate() })
            .containsExactly(start.plusDays(2), start.plusDays(3), start.plusDays(4))
            .inOrder()
    }

    @Test
    fun `un tratament la nevoie nu genereaza nicio ocurenta`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            dataStart = start,
        ).copy(program = Program.LaNevoie(intervalMinimMinute = 240))

        val ocurente = generator.genereaza(tratament, start, start.plusDays(10))

        assertThat(ocurente).isEmpty()
    }
}
