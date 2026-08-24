package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.escaladare.CandidatVeghe
import com.medplanner.domain.escaladare.urmatoareaVeghe
import com.medplanner.domain.escaladare.vegheScadente
import org.junit.Test
import java.time.Duration
import java.time.Instant

class VegheTest {

    private val acum: Instant = Instant.parse("2026-09-01T08:00:00Z")

    private fun candidat(id: String, oraCuOre: Long, escaladare: Int) = CandidatVeghe(
        dozaId = id,
        oraEfectiva = acum.plus(Duration.ofHours(oraCuOre)),
        escaladareMinute = escaladare,
    )

    @Test
    fun `veghea sta la ora dozei plus minutele de escaladare`() {
        val c = candidat("d1", oraCuOre = 0, escaladare = 30)

        assertThat(c.vegheLa).isEqualTo(acum.plus(Duration.ofMinutes(30)))
    }

    @Test
    fun `urmatoarea veghe e cea mai apropiata din viitor`() {
        val candidati = listOf(
            candidat("tarziu", oraCuOre = 5, escaladare = 30),
            candidat("aproape", oraCuOre = 1, escaladare = 30),
        )

        assertThat(urmatoareaVeghe(candidati, acum)?.dozaId).isEqualTo("aproape")
    }

    @Test
    fun `o veghe deja trecuta nu se armeaza pentru viitor`() {
        val candidati = listOf(candidat("trecuta", oraCuOre = -5, escaladare = 30))

        // Ea apare in vegheScadente, ca sa se afiseze acum; dar nu se armeaza,
        // fiindca AlarmManager ar declansa-o imediat, la nesfarsit.
        assertThat(urmatoareaVeghe(candidati, acum)).isNull()
    }

    @Test
    fun `o doza cu escaladare mica poate ajunge inaintea unei doze mai devreme`() {
        val candidati = listOf(
            candidat("devreme-dar-tolerant", oraCuOre = 1, escaladare = 180),
            candidat("tarziu-dar-strict", oraCuOre = 2, escaladare = 5),
        )

        // Ora dozei singura nu decide; escaladarea face parte din calcul.
        assertThat(urmatoareaVeghe(candidati, acum)?.dozaId).isEqualTo("tarziu-dar-strict")
    }

    @Test
    fun `fara candidati nu e nimic de armat`() {
        assertThat(urmatoareaVeghe(emptyList(), acum)).isNull()
        assertThat(vegheScadente(emptyList(), acum)).isEmpty()
    }

    @Test
    fun `veghile scadente sunt cele cu momentul trecut`() {
        val candidati = listOf(
            candidat("scadenta", oraCuOre = -2, escaladare = 30),
            candidat("viitoare", oraCuOre = 2, escaladare = 30),
        )

        assertThat(vegheScadente(candidati, acum).map { it.dozaId }).containsExactly("scadenta")
    }

    @Test
    fun `momentul exact al vegherii conteaza ca scadent`() {
        val candidati = listOf(
            CandidatVeghe("exact", oraEfectiva = acum.minus(Duration.ofMinutes(30)), escaladareMinute = 30)
        )

        // Egalitatea trebuie sa declanseze, nu sa amane: o alarma programata
        // pentru fix acest moment tocmai a sunat.
        assertThat(vegheScadente(candidati, acum).map { it.dozaId }).containsExactly("exact")
        assertThat(urmatoareaVeghe(candidati, acum)).isNull()
    }
}
