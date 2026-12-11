package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.prezentare.dozeLuate
import com.medplanner.domain.prezentare.dozeLuateDin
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
    fun `zero doze`() {
        assertThat(dozeLuate(0)).isEqualTo("0 doze luate")
    }
}
