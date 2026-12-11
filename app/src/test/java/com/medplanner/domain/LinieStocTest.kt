package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.FormaMedicament
import com.medplanner.domain.model.Program
import com.medplanner.domain.prezentare.liniaDeStoc
import com.medplanner.fixturi.tratamentProgramat
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class LinieStocTest {

    private val start = LocalDate.of(2026, 9, 1)
    private val doua = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0))
    private val una = listOf(LocalTime.of(8, 0))

    private fun cu(stoc: Double?, ore: List<LocalTime> = doua, unitate: Double = 1.0) =
        tratamentProgramat(ore = ore, dataStart = start, stocCurent = stoc, unitatePeDoza = unitate)

    @Test
    fun `19 comprimate la 2 pe zi ajung 9 zile`() {
        assertThat(liniaDeStoc(cu(19.0))).isEqualTo("Stoc: 19 comprimate · ajunge 9 zile")
    }

    @Test
    fun `stoc neurmarit nu are linie`() {
        assertThat(liniaDeStoc(cu(null))).isNull()
    }

    @Test
    fun `o singura zi si un singur comprimat se scriu la singular`() {
        assertThat(liniaDeStoc(cu(2.0))).isEqualTo("Stoc: 2 comprimate · ajunge 1 zi")
        assertThat(liniaDeStoc(cu(1.0, ore = una))).isEqualTo("Stoc: 1 comprimat · ajunge 1 zi")
    }

    @Test
    fun `sub o zi se spune pe fata`() {
        assertThat(liniaDeStoc(cu(1.0))).isEqualTo("Stoc: 1 comprimat · ajunge mai puțin de o zi")
    }

    @Test
    fun `de la 20 apare de la unitati si la zile`() {
        assertThat(liniaDeStoc(cu(40.0))).isEqualTo("Stoc: 40 de comprimate · ajunge 20 de zile")
    }

    @Test
    fun `jumatati de pastila folosesc virgula`() {
        assertThat(liniaDeStoc(cu(12.5, ore = una, unitate = 0.5)))
            .isEqualTo("Stoc: 12,5 comprimate · ajunge 25 de zile")
    }

    @Test
    fun `la nevoie arata doar stocul, fara estimare`() {
        val laNevoie = cu(10.0).copy(program = Program.LaNevoie(null, null))
        assertThat(liniaDeStoc(laNevoie)).isEqualTo("Stoc: 10 comprimate")
    }

    @Test
    fun `unitatea urmeaza forma medicamentului`() {
        val capsule = cu(10.0, ore = una).copy(forma = FormaMedicament.CAPSULA)
        assertThat(liniaDeStoc(capsule)).isEqualTo("Stoc: 10 capsule · ajunge 10 zile")
    }

    @Test
    fun `zecimalele binare nu fac pierde o zi`() {
        // 0,3 / (1 x 0,1) = 2,9999999999999996 in virgula mobila.
        assertThat(liniaDeStoc(cu(0.3, ore = una, unitate = 0.1)))
            .isEqualTo("Stoc: 0,3 comprimate · ajunge 3 zile")
    }

    @Test
    fun `resturile binare ale scaderilor nu se vad`() {
        assertThat(liniaDeStoc(cu(19.799999999999997, ore = una, unitate = 0.2)))
            .isEqualTo("Stoc: 19,8 comprimate · ajunge 99 de zile")
    }

    @Test
    fun `tratamentul oprit arata doar stocul`() {
        assertThat(liniaDeStoc(cu(19.0).copy(activ = false))).isEqualTo("Stoc: 19 comprimate")
    }

    @Test
    fun `stoc infinit nu darama nimic`() {
        assertThat(liniaDeStoc(cu(Double.POSITIVE_INFINITY))).isNull()
    }

    @Test
    fun `stoc zero sau negativ spune ca s-a terminat`() {
        assertThat(liniaDeStoc(cu(0.0))).isEqualTo("Stoc epuizat")
        assertThat(liniaDeStoc(cu(-1.0))).isEqualTo("Stoc epuizat")
    }
}
