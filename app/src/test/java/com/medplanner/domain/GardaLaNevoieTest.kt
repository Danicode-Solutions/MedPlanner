package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.dozare.GardaLaNevoie
import com.medplanner.domain.dozare.RezultatGarda
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.doza
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

class GardaLaNevoieTest {

    private val acum: Instant = LocalDateTime.of(2026, 9, 10, 12, 0).atZone(ZONA_RO).toInstant()

    private fun luataAcum(minuteInUrma: Long, id: String = "d1") = doza(
        id = id,
        programatLa = acum.minusSeconds(minuteInUrma * 60),
        stare = StareDoza.LUATA,
        confirmatLa = acum.minusSeconds(minuteInUrma * 60),
    )

    @Test
    fun `fara restrictii configurate se permite oricand`() {
        val rezultat = GardaLaNevoie.verifica(Program.LaNevoie(), emptyList(), acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.Permis)
    }

    @Test
    fun `fara nicio doza luata azi se permite`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 4)
        val rezultat = GardaLaNevoie.verifica(program, emptyList(), acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.Permis)
    }

    @Test
    fun `la o ora dupa ultima doza cu interval minim de patru ore mai sunt trei ore`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240)
        val rezultat = GardaLaNevoie.verifica(program, listOf(luataAcum(60)), acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.PreaDevreme(minuteRamase = 180))
    }

    @Test
    fun `dupa trecerea intervalului minim se permite`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240)
        val rezultat = GardaLaNevoie.verifica(program, listOf(luataAcum(300)), acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.Permis)
    }

    @Test
    fun `se ia in calcul cea mai recenta doza, nu prima`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240)
        val doze = listOf(luataAcum(600, "vechi"), luataAcum(30, "recent"))
        val rezultat = GardaLaNevoie.verifica(program, doze, acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.PreaDevreme(minuteRamase = 210))
    }

    @Test
    fun `maximul zilnic atins are prioritate fata de intervalul minim`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 2)
        val doze = listOf(luataAcum(600, "a"), luataAcum(30, "b"))
        val rezultat = GardaLaNevoie.verifica(program, doze, acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.MaximAtins(maxim = 2))
    }

    @Test
    fun `sub maximul zilnic si peste intervalul minim se permite`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 4)
        val doze = listOf(luataAcum(600, "a"), luataAcum(300, "b"))
        val rezultat = GardaLaNevoie.verifica(program, doze, acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.Permis)
    }

    @Test
    fun `dozele sarite nu conteaza la intervalul minim`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240)
        val sarita = doza("s1", acum.minusSeconds(1800), StareDoza.SARITA)
        val rezultat = GardaLaNevoie.verifica(program, listOf(sarita), acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.Permis)
    }
}
