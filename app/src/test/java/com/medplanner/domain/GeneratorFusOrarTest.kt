package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.dozare.GeneratorOcurente
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.tratamentProgramat
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class GeneratorFusOrarTest {

    private val generator = GeneratorOcurente(ZONA_RO)

    @Test
    fun `o ora inexistenta la trecerea la ora de vara se deplaseaza inainte`() {
        val zi = LocalDate.of(2026, 3, 29)
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(3, 30)), dataStart = zi)

        val ocurente = generator.genereaza(tratament, zi, zi)

        assertThat(ocurente).hasSize(1)
        val realaLocal = ocurente.single().instant.atZone(ZONA_RO).toLocalTime()
        assertThat(realaLocal).isEqualTo(LocalTime.of(4, 30))
    }

    @Test
    fun `o ora dublata la trecerea la ora de iarna foloseste primul ofset`() {
        val zi = LocalDate.of(2026, 10, 25)
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(3, 30)), dataStart = zi)

        val ocurente = generator.genereaza(tratament, zi, zi)

        assertThat(ocurente).hasSize(1)
        val ofset = ocurente.single().instant.atZone(ZONA_RO).offset
        assertThat(ofset).isEqualTo(ZoneOffset.ofHours(3)) // EEST, ofsetul de vara
    }

    @Test
    fun `o doza de dimineata ramane la aceeasi ora locala peste trecerea sezoniera`() {
        val inainte = LocalDate.of(2026, 3, 28)
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = inainte)

        val ocurente = generator.genereaza(tratament, inainte, inainte.plusDays(1))

        assertThat(ocurente).hasSize(2)
        assertThat(ocurente.map { it.instant.atZone(ZONA_RO).toLocalTime() })
            .containsExactly(LocalTime.of(8, 0), LocalTime.of(8, 0))
    }

    @Test
    fun `momentele absolute difera cu douazeci si trei de ore peste trecerea la ora de vara`() {
        val inainte = LocalDate.of(2026, 3, 28)
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = inainte)

        val ocurente = generator.genereaza(tratament, inainte, inainte.plusDays(1))

        val diferentaOre = Duration.between(ocurente[0].instant, ocurente[1].instant).toHours()
        assertThat(diferentaOre).isEqualTo(23L)
    }

    @Test
    fun `acelasi tratament produce momente diferite in fusuri diferite`() {
        val zi = LocalDate.of(2026, 9, 1)
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = zi)

        val inRomania = GeneratorOcurente(ZONA_RO).genereaza(tratament, zi, zi).single()
        val inLondra = GeneratorOcurente(ZoneId.of("Europe/London")).genereaza(tratament, zi, zi).single()

        assertThat(inRomania.local).isEqualTo(inLondra.local)
        assertThat(inRomania.instant).isNotEqualTo(inLondra.instant)
        assertThat(Duration.between(inRomania.instant, inLondra.instant).toHours()).isEqualTo(2L)
    }
}
