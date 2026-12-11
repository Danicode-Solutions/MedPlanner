package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.prezentare.cuNumar
import com.medplanner.domain.prezentare.dozeLuate
import com.medplanner.domain.prezentare.dozeLuateDin
import com.medplanner.domain.prezentare.progresZilei
import org.junit.Test

class AcordDozeTest {

    @Test
    fun `una singura doza e la singular`() {
        assertThat(dozeLuateDin(1, 1)).isEqualTo("1 doză luată din 1")
    }

    @Test
    fun `de la 2 la 19 plural fara de`() {
        assertThat(dozeLuateDin(2, 3)).isEqualTo("2 doze luate din 3")
        assertThat(dozeLuate(19)).isEqualTo("19 doze luate")
    }

    @Test
    fun `de la 20 apare de`() {
        assertThat(dozeLuateDin(20, 21)).isEqualTo("20 de doze luate din 21")
        assertThat(dozeLuate(120)).isEqualTo("120 de doze luate")
    }

    @Test
    fun `ultimele doua cifre sub 20 nu cer de`() {
        assertThat(dozeLuate(101)).isEqualTo("101 doze luate")
        assertThat(dozeLuate(111)).isEqualTo("111 doze luate")
    }

    @Test
    fun `21 si 100 cer de, 119 nu`() {
        assertThat(dozeLuate(21)).isEqualTo("21 de doze luate")
        assertThat(dozeLuate(100)).isEqualTo("100 de doze luate")
        assertThat(dozeLuate(119)).isEqualTo("119 doze luate")
    }

    @Test
    fun `progresul zilei se acorda cu totalul`() {
        assertThat(progresZilei(1, 1)).isEqualTo("1 din 1 doză luată azi")
        assertThat(progresZilei(2, 4)).isEqualTo("2 din 4 doze luate azi")
        assertThat(progresZilei(5, 20)).isEqualTo("5 din 20 de doze luate azi")
    }

    @Test
    fun `cuNumar acorda singular, plural si de la 20 de`() {
        val asteptat = mapOf(
            1 to "1 zi", 2 to "2 zile", 19 to "19 zile", 20 to "20 de zile",
            21 to "21 de zile", 100 to "100 de zile", 101 to "101 zile", 119 to "119 zile",
        )
        asteptat.forEach { (numar, text) ->
            assertThat(cuNumar(numar, "zi", "zile")).isEqualTo(text)
        }
    }

    @Test
    fun `zero se scrie la plural`() {
        assertThat(cuNumar(0, "restanță", "restanțe")).isEqualTo("0 restanțe")
    }

    @Test
    fun `zero doze`() {
        assertThat(dozeLuate(0)).isEqualTo("0 doze luate")
    }
}
