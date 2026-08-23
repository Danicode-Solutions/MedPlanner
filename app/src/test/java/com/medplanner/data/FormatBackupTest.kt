package com.medplanner.data

import com.google.common.truth.Truth.assertThat
import com.medplanner.data.backup.ContinutBackup
import com.medplanner.data.backup.FormatBackup
import com.medplanner.data.backup.RezultatCitire
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.domain.model.StareDoza
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Pur JVM. Formatul arhivei nu are nevoie de Android ca sa fie verificat. */
class FormatBackupTest {

    private val maria = PersoanaEntity(
        id = "p1",
        gospodarieId = "g",
        nume = "Maria",
        dataNasterii = LocalDate.of(1960, 1, 1),
        culoare = -16777216,
        initiala = "M",
        note = "",
        medicNume = null,
        medicTelefon = null,
        activa = true,
        dispozitivProprietarId = null,
        escaladareMinute = null,
        creatLa = 1L,
        modificatLa = 2L,
        dispozitivOrigine = "d",
        sters = false,
        sincronizatLa = null,
    )

    private val doza = DozaEntity(
        id = "d1",
        gospodarieId = "g",
        tratamentId = "t1",
        persoanaId = "p1",
        programatLa = 1000L,
        programatLocal = LocalDateTime.of(2026, 9, 1, 8, 0),
        stare = StareDoza.LUATA,
        amanatPanaLa = null,
        numarAmanari = 0,
        declansatLa = null,
        confirmatLa = 1500L,
        nota = null,
        creatLa = 1L,
        modificatLa = 2L,
        dispozitivOrigine = "d",
        sters = false,
        sincronizatLa = null,
    )

    private fun continut(versiune: Int = FormatBackup.VERSIUNE_CURENTA) = ContinutBackup(
        versiuneSchema = versiune,
        creatLa = 1_700_000_000_000L,
        persoane = listOf(maria),
        tratamente = emptyList(),
        doze = listOf(doza),
        miscariStoc = emptyList(),
    )

    @Test
    fun `arhiva se intoarce identica dupa dus-intors`() {
        val text = FormatBackup.codeaza(continut())

        val rezultat = FormatBackup.decodeaza(text)

        assertThat(rezultat).isInstanceOf(RezultatCitire.Bun::class.java)
        assertThat((rezultat as RezultatCitire.Bun).continut).isEqualTo(continut())
    }

    @Test
    fun `formatul unui rand e fixat prin test, nu prin obisnuinta`() {
        val text = FormatBackup.codeaza(continut().copy(doze = emptyList()))

        // Acest test NU verifica o preferinta estetica. El exista ca sa faca
        // vizibila orice schimbare de format: o redenumire de camp in entitate
        // schimba tacit arhiva, iar un backup vechi devine necitibil fara ca
        // nimeni sa observe. Cand pica, decizia e „schimbam versiunea de schema
        // si scriem migrarea", nu „actualizam sirul si mergem mai departe".
        assertThat(text).contains(
            """{"id":"p1","gospodarieId":"g","nume":"Maria","dataNasterii":-3653,""" +
                """"culoare":-16777216,"initiala":"M","note":"","medicNume":null,""" +
                """"medicTelefon":null,"activa":true,"dispozitivProprietarId":null,""" +
                """"escaladareMinute":null,"creatLa":1,"modificatLa":2,""" +
                """"dispozitivOrigine":"d","sters":false,"sincronizatLa":null}"""
        )
    }

    @Test
    fun `versiunea de schema se scrie in fisier`() {
        // Fara valoare fixa: versiunea se ridica la fiecare migrare de baza, iar
        // testul nu trebuie sa ceara o actualizare de fiecare data. Ce conteaza
        // e ca versiunea AJUNGE in fisier — fara ea, un backup vechi n-ar putea
        // fi recunoscut ca vechi.
        assertThat(FormatBackup.codeaza(continut()))
            .contains("\"versiuneSchema\":${FormatBackup.VERSIUNE_CURENTA}")
    }

    @Test
    fun `un fisier mai nou decat aplicatia se refuza, nu se citeste pe jumatate`() {
        val text = FormatBackup.codeaza(continut(versiune = 99))

        val rezultat = FormatBackup.decodeaza(text)

        assertThat(rezultat).isEqualTo(RezultatCitire.PreaNou(99))
    }

    @Test
    fun `un fisier care nu e JSON se raporteaza ca nevalid`() {
        assertThat(FormatBackup.decodeaza("nu sunt json")).isEqualTo(RezultatCitire.Nevalid)
    }

    @Test
    fun `un JSON fara versiune se raporteaza ca nevalid`() {
        assertThat(FormatBackup.decodeaza("""{"persoane":[]}""")).isEqualTo(RezultatCitire.Nevalid)
    }

    @Test
    fun `un camp necunoscut dintr-o versiune viitoare nu darama citirea`() {
        val text = FormatBackup.codeaza(continut()).replaceFirst("{", """{"cevaNou":true,""")

        // Cu aceeasi versiune de schema, un camp in plus e o adaugare compatibila.
        assertThat(FormatBackup.decodeaza(text)).isInstanceOf(RezultatCitire.Bun::class.java)
    }

    @Test
    fun `jurnalul de alarme nu apare in arhiva`() {
        // Diagnostic strict local, curatat oricum la 30 de zile. Restaurat pe alt
        // moment din timp, n-ar descrie nimic real.
        assertThat(FormatBackup.codeaza(continut())).doesNotContain("evenimente")
    }
}
