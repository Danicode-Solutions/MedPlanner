package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.dozare.OcurentaPlanificata
import com.medplanner.domain.dozare.ReguliRegenerare
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.doza
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

class ReguliRegenerareTest {

    private val acum: Instant = LocalDateTime.of(2026, 9, 10, 12, 0).atZone(ZONA_RO).toInstant()

    private fun moment(zi: Int, ora: Int): Instant =
        LocalDateTime.of(2026, 9, zi, ora, 0).atZone(ZONA_RO).toInstant()

    private fun planificata(zi: Int, ora: Int) = OcurentaPlanificata(
        local = LocalDateTime.of(2026, 9, zi, ora, 0),
        instant = moment(zi, ora),
    )

    @Test
    fun `o doza confirmata in trecut nu se sterge niciodata`() {
        val confirmata = doza("d1", moment(8, 8), StareDoza.LUATA, confirmatLa = moment(8, 8))

        val plan = ReguliRegenerare.calculeaza(listOf(confirmata), emptyList(), acum)

        assertThat(plan.deSters).isEmpty()
    }

    @Test
    fun `o restanta din trecut ramane in asteptare si nu se sterge`() {
        val restanta = doza("d1", moment(5, 8), StareDoza.IN_ASTEPTARE)

        val plan = ReguliRegenerare.calculeaza(listOf(restanta), emptyList(), acum)

        assertThat(plan.deSters).isEmpty()
    }

    @Test
    fun `o doza in asteptare din viitor se sterge`() {
        val viitoare = doza("d1", moment(12, 8), StareDoza.IN_ASTEPTARE)

        val plan = ReguliRegenerare.calculeaza(listOf(viitoare), emptyList(), acum)

        assertThat(plan.deSters.map { it.id }).containsExactly("d1")
    }

    @Test
    fun `o doza confirmata in avans nu se sterge si nu se dubleaza`() {
        val luataInAvans = doza("d1", moment(12, 8), StareDoza.LUATA, confirmatLa = moment(11, 20))

        val plan = ReguliRegenerare.calculeaza(
            existente = listOf(luataInAvans),
            planificate = listOf(planificata(12, 8), planificata(13, 8)),
            acum = acum,
        )

        assertThat(plan.deSters).isEmpty()
        assertThat(plan.deAdaugat.map { it.instant }).containsExactly(moment(13, 8))
    }

    @Test
    fun `nu se adauga ocurente in trecut`() {
        val plan = ReguliRegenerare.calculeaza(
            existente = emptyList(),
            planificate = listOf(planificata(5, 8), planificata(12, 8)),
            acum = acum,
        )

        assertThat(plan.deAdaugat.map { it.instant }).containsExactly(moment(12, 8))
    }

    @Test
    fun `o doza sarita in viitor nu se sterge`() {
        val sarita = doza("d1", moment(12, 8), StareDoza.SARITA)

        val plan = ReguliRegenerare.calculeaza(listOf(sarita), listOf(planificata(12, 8)), acum)

        assertThat(plan.deSters).isEmpty()
        assertThat(plan.deAdaugat).isEmpty()
    }

    @Test
    fun `o doza in asteptare care ramane in program nu se atinge`() {
        val neschimbata = doza("d1", moment(12, 8), StareDoza.IN_ASTEPTARE)

        val plan = ReguliRegenerare.calculeaza(
            existente = listOf(neschimbata),
            planificate = listOf(planificata(12, 8)),
            acum = acum,
        )

        assertThat(plan.deSters).isEmpty()
        assertThat(plan.deAdaugat).isEmpty()
    }

    @Test
    fun `a doua rulare nu mai produce nimic`() {
        val planificate = listOf(planificata(11, 8), planificata(12, 8))

        val primaRulare = ReguliRegenerare.calculeaza(emptyList(), planificate, acum)
        assertThat(primaRulare.deAdaugat).hasSize(2)

        // Simuleaza aplicarea planului: ocurentele devin doze in asteptare.
        val dupaAplicare = primaRulare.deAdaugat.mapIndexed { index, ocurenta ->
            doza("nou-$index", ocurenta.instant, StareDoza.IN_ASTEPTARE)
        }

        val aDouaRulare = ReguliRegenerare.calculeaza(dupaAplicare, planificate, acum)

        assertThat(aDouaRulare.deSters).isEmpty()
        assertThat(aDouaRulare.deAdaugat).isEmpty()
    }

    @Test
    fun `mutarea orei sterge doza veche si o adauga pe cea noua`() {
        val vecheaOra = doza("d1", moment(12, 8), StareDoza.IN_ASTEPTARE)

        val plan = ReguliRegenerare.calculeaza(
            existente = listOf(vecheaOra),
            planificate = listOf(planificata(12, 9)),
            acum = acum,
        )

        assertThat(plan.deSters.map { it.id }).containsExactly("d1")
        assertThat(plan.deAdaugat.map { it.instant }).containsExactly(moment(12, 9))
    }

    @Test
    fun `restantele supravietuiesc unei regenerari complete`() {
        val restanta = doza("veche", moment(1, 8), StareDoza.IN_ASTEPTARE)
        val viitoare = doza("noua", moment(12, 8), StareDoza.IN_ASTEPTARE)

        val plan = ReguliRegenerare.calculeaza(
            existente = listOf(restanta, viitoare),
            planificate = listOf(planificata(13, 8)),
            acum = acum,
        )

        assertThat(plan.deSters.map { it.id }).containsExactly("noua")
        assertThat(plan.deAdaugat.map { it.instant }).containsExactly(moment(13, 8))
    }
}
