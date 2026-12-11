package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.prezentare.descrie
import com.medplanner.fixturi.tratamentProgramat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Cel mai valoros test al fazei 1C.
 *
 * Fraza generata aici e ce citeste utilizatorul la pasul 5 al asistentului ca
 * sa-si dea seama daca a configurat corect tratamentul. Daca fraza minte,
 * greseala ramane nedescoperita pana cand cineva rateaza o doza.
 */
class DescriereTratamentTest {

    private val baza = tratamentProgramat(
        ore = listOf(LocalTime.of(8, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    ).copy(doza = "1 pastilă")

    @Test
    fun `o ora pe zi`() {
        assertThat(descrie(baza)).isEqualTo("1 pastilă, zilnic la 08:00")
    }

    @Test
    fun `doua ore pe zi se leaga cu si`() {
        val t = baza.copy(
            program = Program.Programat(
                listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)), TiparZile.ZILNIC
            )
        )
        assertThat(descrie(t)).isEqualTo("1 pastilă, zilnic la 08:00 și 20:00")
    }

    @Test
    fun `trei ore folosesc virgula si apoi si`() {
        val t = baza.copy(
            program = Program.Programat(
                listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(22, 0)),
                TiparZile.ZILNIC,
            )
        )
        assertThat(descrie(t)).isEqualTo("1 pastilă, zilnic la 08:00, 14:00 și 22:00")
    }

    @Test
    fun `orele apar in ordine, indiferent cum au fost introduse`() {
        val t = baza.copy(
            program = Program.Programat(
                listOf(LocalTime.of(22, 0), LocalTime.of(8, 0)), TiparZile.ZILNIC
            )
        )
        assertThat(descrie(t)).isEqualTo("1 pastilă, zilnic la 08:00 și 22:00")
    }

    @Test
    fun `zilele saptamanii apar in forma de repetitie`() {
        val t = baza.copy(
            program = Program.Programat(
                listOf(LocalTime.of(9, 0)),
                TiparZile.ZILE_SAPTAMANA,
                setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            )
        )
        assertThat(descrie(t)).isEqualTo("1 pastilă, lunea, miercurea și vinerea la 09:00")
    }

    @Test
    fun `din doua in doua zile are formularea ei`() {
        val t = baza.copy(
            program = Program.Programat(
                listOf(LocalTime.of(9, 0)), TiparZile.LA_N_ZILE, intervalZile = 2
            )
        )
        assertThat(descrie(t)).isEqualTo("1 pastilă, din două în două zile la 09:00")
    }

    @Test
    fun `la fiecare trei zile se spune ca atare`() {
        val t = baza.copy(
            program = Program.Programat(
                listOf(LocalTime.of(9, 0)), TiparZile.LA_N_ZILE, intervalZile = 3
            )
        )
        assertThat(descrie(t)).isEqualTo("1 pastilă, la fiecare 3 zile la 09:00")
    }

    @Test
    fun `intervalul mentioneaza ancora`() {
        val t = baza.copy(program = Program.Interval(LocalTime.of(6, 0), 8))
        assertThat(descrie(t)).isEqualTo("1 pastilă, la fiecare 8 ore, începând de la 06:00")
    }

    @Test
    fun `la nevoie mentioneaza ambele limite`() {
        val t = baza.copy(program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 4))
        assertThat(descrie(t))
            .isEqualTo("1 pastilă, la nevoie, cel mult 4 pe zi, la minimum 4 ore distanță")
    }

    @Test
    fun `la nevoie fara limite ramane scurt`() {
        val t = baza.copy(program = Program.LaNevoie())
        assertThat(descrie(t)).isEqualTo("1 pastilă, la nevoie")
    }

    @Test
    fun `un interval minim sub o ora se exprima in minute`() {
        val t = baza.copy(program = Program.LaNevoie(intervalMinimMinute = 90))
        assertThat(descrie(t)).isEqualTo("1 pastilă, la nevoie, la minimum 90 de minute distanță")
    }

    @Test
    fun `numeralele de la 20 in sus cer de, cele sub 20 nu`() {
        assertThat(descrie(baza.copy(terminare = Terminare.DupaNZile(30))))
            .isEqualTo("1 pastilă, zilnic la 08:00, timp de 30 de zile")
        assertThat(descrie(baza.copy(terminare = Terminare.DupaNZile(14))))
            .isEqualTo("1 pastilă, zilnic la 08:00, timp de 14 zile")
        assertThat(descrie(baza.copy(program = Program.Interval(LocalTime.of(6, 0), 24))))
            .isEqualTo("1 pastilă, la fiecare 24 de ore, începând de la 06:00")
        assertThat(descrie(baza.copy(program = Program.LaNevoie(intervalMinimMinute = 15))))
            .isEqualTo("1 pastilă, la nevoie, la minimum 15 minute distanță")
        assertThat(descrie(baza.copy(program = Program.Interval(LocalTime.of(6, 0), 1))))
            .isEqualTo("1 pastilă, la fiecare oră, începând de la 06:00")
    }

    @Test
    fun `durata in zile se adauga la final`() {
        assertThat(descrie(baza.copy(terminare = Terminare.DupaNZile(7))))
            .isEqualTo("1 pastilă, zilnic la 08:00, timp de 7 zile")
    }

    @Test
    fun `o singura zi se spune la singular`() {
        assertThat(descrie(baza.copy(terminare = Terminare.DupaNZile(1))))
            .isEqualTo("1 pastilă, zilnic la 08:00, timp de o zi")
    }

    @Test
    fun `data de sfarsit se scrie in cuvinte`() {
        assertThat(descrie(baza.copy(terminare = Terminare.LaData(LocalDate.of(2026, 9, 20)))))
            .isEqualTo("1 pastilă, zilnic la 08:00, până la 20 septembrie")
    }

    @Test
    fun `relatia cu masa incheie fraza`() {
        assertThat(descrie(baza.copy(relatieMasa = RelatieMasa.DUPA_MASA)))
            .isEqualTo("1 pastilă, zilnic la 08:00, după masă")
    }

    @Test
    fun `relatia indiferenta nu adauga nimic`() {
        assertThat(descrie(baza.copy(relatieMasa = RelatieMasa.INDIFERENT)))
            .isEqualTo("1 pastilă, zilnic la 08:00")
    }

    @Test
    fun `fraza completa aduna toate partile in ordine`() {
        val t = baza.copy(
            program = Program.Interval(LocalTime.of(6, 0), 8),
            terminare = Terminare.DupaNZile(7),
            relatieMasa = RelatieMasa.DUPA_MASA,
        )
        assertThat(descrie(t)).isEqualTo(
            "1 pastilă, la fiecare 8 ore, începând de la 06:00, timp de 7 zile, după masă"
        )
    }

    @Test
    fun `doza se ia ca atare din text, nu se reformuleaza`() {
        val t = baza.copy(doza = "10 picături")
        assertThat(descrie(t)).startsWith("10 picături, ")
    }
}
