package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.stoc.CalculStoc
import com.medplanner.fixturi.tratamentInterval
import com.medplanner.fixturi.tratamentProgramat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class CalculStocTest {

    private val start = LocalDate.of(2026, 9, 1)
    private val trei = listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(22, 0))
    private val toleranta = 0.0001

    @Test
    fun `trei ore pe zi inseamna trei doze pe zi`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start)
        assertThat(CalculStoc.dozePeZi(tratament.program)).isWithin(toleranta).of(3.0)
    }

    @Test
    fun `trei zile pe saptamana se mediaza la aproape jumatate de doza pe zi`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            tipar = TiparZile.ZILE_SAPTAMANA,
            zileSaptamana = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            dataStart = start,
        )
        assertThat(CalculStoc.dozePeZi(tratament.program)).isWithin(toleranta).of(3.0 / 7.0)
    }

    @Test
    fun `la fiecare doua zile inseamna jumatate de doza pe zi`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            tipar = TiparZile.LA_N_ZILE,
            intervalZile = 2,
            dataStart = start,
        )
        assertThat(CalculStoc.dozePeZi(tratament.program)).isWithin(toleranta).of(0.5)
    }

    @Test
    fun `intervalul de opt ore inseamna trei doze pe zi`() {
        val tratament = tratamentInterval(oraAncora = LocalTime.of(6, 0), intervalOre = 8, dataStart = start)
        assertThat(CalculStoc.dozePeZi(tratament.program)).isWithin(toleranta).of(3.0)
    }

    @Test
    fun `la nevoie nu are consum previzibil`() {
        assertThat(CalculStoc.dozePeZi(Program.LaNevoie(intervalMinimMinute = 240))).isNull()
    }

    @Test
    fun `jumatatea de pastila injumatateste consumul`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, unitatePeDoza = 0.5)
        assertThat(CalculStoc.consumMediuZilnic(tratament)).isWithin(toleranta).of(1.5)
    }

    @Test
    fun `treizeci de pastile la trei pe zi ajung zece zile`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = 30.0)
        assertThat(CalculStoc.zileRamase(tratament)).isWithin(toleranta).of(10.0)
    }

    @Test
    fun `fara stoc introdus nu se poate calcula nimic`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = null)
        assertThat(CalculStoc.zileRamase(tratament)).isNull()
        assertThat(CalculStoc.subPrag(tratament)).isFalse()
    }

    @Test
    fun `stocul pentru doua zile trece sub pragul de trei zile`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = 6.0, pragZile = 3)
        assertThat(CalculStoc.subPrag(tratament)).isTrue()
    }

    @Test
    fun `stocul pentru cinci zile nu trece sub pragul de trei zile`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = 15.0, pragZile = 3)
        assertThat(CalculStoc.subPrag(tratament)).isFalse()
    }

    @Test
    fun `fara prag configurat nu se avertizeaza niciodata`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = 1.0, pragZile = null)
        assertThat(CalculStoc.subPrag(tratament)).isFalse()
    }

    @Test
    fun `un tratament la nevoie nu declanseaza avertizare de stoc`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = 1.0, pragZile = 3)
            .copy(program = Program.LaNevoie(intervalMinimMinute = 240))
        assertThat(CalculStoc.subPrag(tratament)).isFalse()
    }
}
