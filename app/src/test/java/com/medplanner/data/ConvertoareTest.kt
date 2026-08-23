package com.medplanner.data

import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.Convertoare
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ConvertoareTest {

    private val c = Convertoare()

    @Test
    fun `o data face dus-intors fara pierdere`() {
        val data = LocalDate.of(2026, 3, 29)
        assertThat(c.spreLocalDate(c.dinLocalDate(data))).isEqualTo(data)
    }

    @Test
    fun `o ora face dus-intors fara pierdere`() {
        val ora = LocalTime.of(22, 45)
        assertThat(c.spreLocalTime(c.dinLocalTime(ora))).isEqualTo(ora)
    }

    @Test
    fun `un moment local face dus-intors fara pierdere`() {
        val moment = LocalDateTime.of(2026, 10, 25, 3, 30)
        assertThat(c.spreLocalDateTime(c.dinLocalDateTime(moment))).isEqualTo(moment)
    }

    @Test
    fun `un instant face dus-intors la precizie de milisecunda`() {
        val instant = Instant.ofEpochMilli(1_790_000_000_123L)
        assertThat(c.spreInstant(c.dinInstant(instant))).isEqualTo(instant)
    }

    @Test
    fun `o lista de ore isi pastreaza ordinea`() {
        val ore = listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(22, 0))
        assertThat(c.spreListaOre(c.dinListaOre(ore))).containsExactlyElementsIn(ore).inOrder()
    }

    @Test
    fun `o lista goala de ore ramane goala, nu devine null`() {
        assertThat(c.spreListaOre(c.dinListaOre(emptyList()))).isEmpty()
    }

    @Test
    fun `zilele saptamanii fac dus-intors`() {
        val zile = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        assertThat(c.spreZileSaptamana(c.dinZileSaptamana(zile))).containsExactlyElementsIn(zile)
    }

    @Test
    fun `valorile nule raman nule in ambele sensuri`() {
        assertThat(c.dinLocalDate(null)).isNull()
        assertThat(c.spreLocalDate(null)).isNull()
        assertThat(c.dinListaOre(null)).isNull()
        assertThat(c.spreListaOre(null)).isNull()
        assertThat(c.dinZileSaptamana(null)).isNull()
        assertThat(c.spreZileSaptamana(null)).isNull()
    }
}
