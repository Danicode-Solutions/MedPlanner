package com.medplanner.ui

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.TiparZile
import com.medplanner.ui.tratament.AlegereProgram
import com.medplanner.ui.tratament.AlegereTerminare
import com.medplanner.ui.tratament.PasAsistent
import com.medplanner.ui.tratament.StareAsistent
import com.medplanner.ui.tratament.spreTratament
import com.medplanner.ui.tratament.valideaza
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ValidareTratamentTest {

    private val valid = StareAsistent(
        persoanaId = "pers-1",
        denumire = "Nolpaza",
        doza = "1 pastilă",
        ore = listOf(LocalTime.of(8, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    )

    private fun pasi(stare: StareAsistent) = valideaza(stare).map { it.pas }

    @Test
    fun `o stare completa nu are probleme`() {
        assertThat(valideaza(valid)).isEmpty()
    }

    @Test
    fun `fara persoana`() {
        assertThat(pasi(valid.copy(persoanaId = null))).containsExactly(PasAsistent.PERSOANA)
    }

    @Test
    fun `denumire goala sau doar spatii`() {
        assertThat(pasi(valid.copy(denumire = "   "))).containsExactly(PasAsistent.PERSOANA)
    }

    @Test
    fun `doza goala`() {
        assertThat(pasi(valid.copy(doza = ""))).containsExactly(PasAsistent.PERSOANA)
    }

    @Test
    fun `ore fixe fara nicio ora`() {
        assertThat(pasi(valid.copy(ore = emptyList()))).containsExactly(PasAsistent.PROGRAM)
    }

    @Test
    fun `zile de saptamana fara nicio zi bifata`() {
        val stare = valid.copy(tiparZile = TiparZile.ZILE_SAPTAMANA, zileSaptamana = emptySet())
        assertThat(pasi(stare)).containsExactly(PasAsistent.PROGRAM)
    }

    @Test
    fun `interval de zero ore`() {
        val stare = valid.copy(alegereProgram = AlegereProgram.INTERVAL, intervalOre = 0)
        assertThat(pasi(stare)).containsExactly(PasAsistent.PROGRAM)
    }

    @Test
    fun `interval peste douazeci si patru de ore trimite spre alt tip de program`() {
        val stare = valid.copy(alegereProgram = AlegereProgram.INTERVAL, intervalOre = 48)
        val problema = valideaza(stare).single()

        assertThat(problema.pas).isEqualTo(PasAsistent.PROGRAM)
        assertThat(problema.mesaj).contains("la fiecare N zile")
    }

    @Test
    fun `la nevoie nu cere nimic`() {
        val stare = valid.copy(alegereProgram = AlegereProgram.LA_NEVOIE)
        assertThat(valideaza(stare)).isEmpty()
    }

    @Test
    fun `data de sfarsit inaintea celei de start`() {
        val stare = valid.copy(
            alegereTerminare = AlegereTerminare.LA_DATA,
            dataStop = LocalDate.of(2026, 8, 20),
        )
        assertThat(pasi(stare)).containsExactly(PasAsistent.PERIOADA)
    }

    @Test
    fun `terminare la data fara data aleasa`() {
        val stare = valid.copy(alegereTerminare = AlegereTerminare.LA_DATA, dataStop = null)
        assertThat(pasi(stare)).containsExactly(PasAsistent.PERIOADA)
    }

    @Test
    fun `durata de zero zile`() {
        val stare = valid.copy(alegereTerminare = AlegereTerminare.DUPA_N_ZILE, numarZile = 0)
        assertThat(pasi(stare)).containsExactly(PasAsistent.PERIOADA)
    }

    @Test
    fun `consum pe doza zero, cu stoc completat`() {
        val stare = valid.copy(stocCurent = 30.0, unitatePeDoza = 0.0)
        assertThat(pasi(stare)).containsExactly(PasAsistent.STOC)
    }

    @Test
    fun `stocul necompletat nu declanseaza validare de stoc`() {
        val stare = valid.copy(stocCurent = null, unitatePeDoza = 0.0)
        assertThat(valideaza(stare)).isEmpty()
    }

    @Test
    fun `text gresit in campul de stoc nu trece drept necompletat`() {
        val stare = valid.copy(stocCurent = null, campuriInvalide = mapOf("stocCurent" to "12,,5"))
        assertThat(pasi(stare)).containsExactly(PasAsistent.STOC)
    }

    @Test
    fun `text gresit in pragul de zile blocheaza salvarea`() {
        val stare = valid.copy(campuriInvalide = mapOf("pragZile" to "99999999999"))
        assertThat(pasi(stare)).containsExactly(PasAsistent.STOC)
    }

    @Test
    fun `text gresit in limitele la nevoie trimite la pasul program`() {
        val stare = valid.copy(
            alegereProgram = AlegereProgram.LA_NEVOIE,
            campuriInvalide = mapOf("intervalMinimMinute" to "99999999999", "maximZilnic" to "99999999999"),
        )
        assertThat(pasi(stare)).containsExactly(PasAsistent.PROGRAM, PasAsistent.PROGRAM)
    }

    @Test
    fun `mai multe probleme se raporteaza deodata`() {
        val stare = valid.copy(persoanaId = null, denumire = "", ore = emptyList())

        // Pasul 5 le arata pe toate, nu una cate una.
        assertThat(valideaza(stare)).hasSize(3)
    }

    @Test
    fun `o stare invalida nu produce tratament`() {
        val rezultat = valid.copy(denumire = "")
            .spreTratament("gosp", "disp", 0L, "tr-nou")
        assertThat(rezultat).isNull()
    }

    @Test
    fun `o stare valida produce tratamentul asteptat`() {
        val tratament = valid.spreTratament("gosp", "disp", 123L, "tr-nou")!!

        assertThat(tratament.id).isEqualTo("tr-nou")
        assertThat(tratament.denumire).isEqualTo("Nolpaza")
        assertThat(tratament.creatLa).isEqualTo(123L)
    }

    @Test
    fun `la editare se pastreaza identificatorul existent`() {
        val tratament = valid.copy(idExistent = "tr-vechi")
            .spreTratament("gosp", "disp", 0L, "tr-nou")!!

        assertThat(tratament.id).isEqualTo("tr-vechi")
    }

    @Test
    fun `denumirea si doza se curata de spatii`() {
        val tratament = valid.copy(denumire = "  Nolpaza  ", doza = " 1 pastilă ")
            .spreTratament("gosp", "disp", 0L, "tr-nou")!!

        assertThat(tratament.denumire).isEqualTo("Nolpaza")
        assertThat(tratament.doza).isEqualTo("1 pastilă")
    }
}
