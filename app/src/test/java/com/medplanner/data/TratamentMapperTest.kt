package com.medplanner.data

import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.entitate.TipProgram
import com.medplanner.data.mapper.spreDomeniu
import com.medplanner.data.mapper.spreEntitate
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.TiparZile
import com.medplanner.fixturi.tratamentInterval
import com.medplanner.fixturi.tratamentProgramat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class TratamentMapperTest {

    private val start = LocalDate.of(2026, 9, 1)

    @Test
    fun `un program cu ore fixe face dus-intors fara pierdere`() {
        val original = tratamentProgramat(
            ore = listOf(LocalTime.of(8, 0), LocalTime.of(22, 0)),
            dataStart = start,
        )
        assertThat(original.spreEntitate().spreDomeniu()).isEqualTo(original)
    }

    @Test
    fun `un program pe zile de saptamana isi pastreaza zilele`() {
        val original = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            tipar = TiparZile.ZILE_SAPTAMANA,
            zileSaptamana = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
            dataStart = start,
        )
        val reconstruit = original.spreEntitate().spreDomeniu()
        val program = reconstruit.program as Program.Programat
        assertThat(program.zileSaptamana).containsExactly(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)
    }

    @Test
    fun `un program la interval face dus-intors fara pierdere`() {
        val original = tratamentInterval(oraAncora = LocalTime.of(6, 0), intervalOre = 8, dataStart = start)
        assertThat(original.spreEntitate().spreDomeniu()).isEqualTo(original)
    }

    @Test
    fun `un program la nevoie face dus-intors fara pierdere`() {
        val original = tratamentProgramat(ore = listOf(LocalTime.of(9, 0)), dataStart = start)
            .copy(program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 4))
        assertThat(original.spreEntitate().spreDomeniu()).isEqualTo(original)
    }

    @Test
    fun `cele trei feluri de terminare fac dus-intors`() {
        val fara = tratamentProgramat(ore = listOf(LocalTime.of(9, 0)), dataStart = start)
        val laData = fara.copy(terminare = Terminare.LaData(LocalDate.of(2026, 9, 20)))
        val dupaZile = fara.copy(terminare = Terminare.DupaNZile(7))

        assertThat(fara.spreEntitate().spreDomeniu().terminare).isEqualTo(Terminare.FaraTermen)
        assertThat(laData.spreEntitate().spreDomeniu().terminare)
            .isEqualTo(Terminare.LaData(LocalDate.of(2026, 9, 20)))
        assertThat(dupaZile.spreEntitate().spreDomeniu().terminare).isEqualTo(Terminare.DupaNZile(7))
    }

    @Test
    fun `un program la interval nu scrie coloanele programului cu ore fixe`() {
        val entitate = tratamentInterval(oraAncora = LocalTime.of(6, 0), intervalOre = 8, dataStart = start)
            .spreEntitate()

        assertThat(entitate.tipProgram).isEqualTo(TipProgram.INTERVAL)
        assertThat(entitate.ore).isNull()
        assertThat(entitate.tiparZile).isNull()
        assertThat(entitate.zileSaptamana).isNull()
    }

    @Test
    fun `o inregistrare corupta esueaza cu un mesaj clar, nu cu NullPointerException`() {
        val corupta = tratamentProgramat(ore = listOf(LocalTime.of(9, 0)), dataStart = start)
            .spreEntitate()
            .copy(ore = null)

        val eroare = assertThrows(IllegalArgumentException::class.java) { corupta.spreDomeniu() }
        assertThat(eroare).hasMessageThat().contains("ore")
    }
}
