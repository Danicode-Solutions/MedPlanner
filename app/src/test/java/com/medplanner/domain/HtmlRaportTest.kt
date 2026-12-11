package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.raport.AderentaMedicament
import com.medplanner.domain.raport.AntetRaport
import com.medplanner.domain.raport.IntrareRaport
import com.medplanner.domain.raport.RaportMedic
import com.medplanner.domain.raport.TratamentInRaport
import com.medplanner.domain.raport.htmlRaport
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class HtmlRaportTest {

    private val antetImplicit = AntetRaport(
        numePersoana = "Maria Popescu",
        dataNasterii = LocalDate.of(1950, 3, 12),
        medicNume = "Dr. Ionescu",
        de = LocalDate.of(2026, 9, 1),
        panaLa = LocalDate.of(2026, 9, 10),
        generatLa = LocalDate.of(2026, 9, 10),
    )

    /**
     * Un raport cu un singur tratament, refolosit sub acelasi nume in
     * tabelul de tratamente, in aderenta pe medicament si in jurnal — asa
     * incat un test asupra unui camp (denumire, doza, nume) sa aiba unde sa
     * apara in document, indiferent de sectiune.
     */
    private fun raport(
        numePersoana: String = antetImplicit.numePersoana,
        medicNume: String? = antetImplicit.medicNume,
        denumire: String = "Nolpaza",
        doza: String = "1 comprimat",
        descriere: String = "dimineața, pe stomacul gol",
        stare: StareDoza = StareDoza.LUATA,
    ): RaportMedic {
        val antet = antetImplicit.copy(numePersoana = numePersoana, medicNume = medicNume)
        val tratamente = listOf(TratamentInRaport(denumire, doza, descriere))
        val aderentaPeMedicament = listOf(
            AderentaMedicament(denumire, luate = 1, trecute = 1, procent = 1.0),
        )
        val jurnal = listOf(
            IntrareRaport(
                zi = LocalDate.of(2026, 9, 1),
                ora = LocalTime.of(8, 0),
                denumire = denumire,
                stare = stare,
                confirmatLaOra = if (stare == StareDoza.LUATA) LocalTime.of(8, 5) else null,
            ),
        )
        val statistici = StatisticiIstoric(
            trecute = 1,
            luate = if (stare == StareDoza.LUATA) 1 else 0,
            sarite = if (stare == StareDoza.SARITA) 1 else 0,
            restante = if (stare == StareDoza.IN_ASTEPTARE) 1 else 0,
            aderenta = if (stare == StareDoza.LUATA) 1.0 else 0.0,
            intarziereMedieMinute = null,
            celMaiRatat = null,
        )
        return RaportMedic(antet, tratamente, statistici, aderentaPeMedicament, jurnal)
    }

    private fun raportGol(): RaportMedic = RaportMedic(
        antet = antetImplicit,
        tratamente = emptyList(),
        statistici = StatisticiIstoric.GOALA,
        aderentaPeMedicament = emptyList(),
        jurnal = emptyList(),
    )

    @Test
    fun `cifrele de aderenta ajung pe hartie`() {
        val html = htmlRaport(
            raport().let {
                it.copy(
                    statistici = it.statistici.copy(trecute = 30, luate = 29, aderenta = 29.0 / 30),
                    aderentaPeMedicament = listOf(
                        AderentaMedicament("Nolpaza", luate = 29, trecute = 30, procent = 29.0 / 30),
                    ),
                )
            }
        )

        // Aderenta e motivul pentru care exista raportul. Fara aserzarea asta,
        // ambele sectiuni se pot sterge din document si toate testele raman
        // verzi — medicul ar primi o hartie fara nicio cifra.
        assertThat(html).contains("Aderență generală")
        assertThat(html).contains("Aderență pe medicament")
        assertThat(html).contains("29 de doze luate din 30")

        // 96,67% rotunjit, nu trunchiat la 96.
        assertThat(html).contains("97%")
    }

    @Test
    fun `un medicament fara doze trecute scrie necunoscut, nu zero la suta`() {
        val html = htmlRaport(
            raport().let {
                it.copy(
                    aderentaPeMedicament = listOf(
                        AderentaMedicament("Nolpaza", luate = 0, trecute = 0, procent = null),
                    ),
                )
            }
        )

        // Zero la suta ar arata a esec terapeutic; absenta datelor e altceva,
        // si medicul trebuie sa poata face diferenta.
        assertThat(html).contains("necunoscut")
    }

    @Test
    fun `ghilimelele din denumire se escapeaza`() {
        val html = htmlRaport(raport(denumire = "Aspirin \"forte\""))

        assertThat(html).contains("Aspirin &quot;forte&quot;")
    }

    @Test
    fun `numele si perioada apar in antet`() {
        val html = htmlRaport(raport(numePersoana = "Maria Popescu"))

        assertThat(html).contains("Maria Popescu")
        assertThat(html).contains("1 septembrie 2026")
    }

    @Test
    fun `un ampersand din denumire nu rupe documentul`() {
        val html = htmlRaport(raport(denumire = "Paracetamol & Codeină"))

        assertThat(html).contains("Paracetamol &amp; Codeină")
        assertThat(html).doesNotContain("Paracetamol & Codeină")
    }

    @Test
    fun `parantezele unghiulare se escapeaza`() {
        val html = htmlRaport(raport(denumire = "Aspirin <100mg>"))

        // Fara escapare, restul tabelului ar disparea intr-o eticheta inexistenta.
        assertThat(html).contains("Aspirin &lt;100mg&gt;")
    }

    @Test
    fun `ampersandul se escapeaza primul, nu de doua ori`() {
        val html = htmlRaport(raport(denumire = "a < b & c"))

        // Ordinea gresita ar produce „&amp;lt;" — vizibil ca atare pe hartie.
        assertThat(html).contains("a &lt; b &amp; c")
        assertThat(html).doesNotContain("&amp;lt;")
    }

    @Test
    fun `doza si descrierea unui tratament se escapeaza`() {
        val html = htmlRaport(raport(doza = "5 mg & 10 mg", descriere = "sub limbă <la nevoie>"))

        assertThat(html).contains("5 mg &amp; 10 mg")
        assertThat(html).contains("sub limbă &lt;la nevoie&gt;")
    }

    @Test
    fun `numele persoanei si al medicului se escapeaza`() {
        val html = htmlRaport(raport(numePersoana = "Popescu <Maria>", medicNume = "Dr. A & B"))

        assertThat(html).contains("Popescu &lt;Maria&gt;")
        assertThat(html).contains("Dr. A &amp; B")
    }

    @Test
    fun `documentul declara UTF-8`() {
        // Diacriticele sunt motivul pentru care spec alege ruta HTML in locul
        // desenarii pe Canvas. Fara declaratie, WebView poate ghici altceva.
        assertThat(htmlRaport(raport())).contains("charset=\"utf-8\"")
    }

    @Test
    fun `un raport gol produce un document valid, cu o explicatie`() {
        val html = htmlRaport(raportGol())

        assertThat(html).contains("<html")
        assertThat(html).contains("Nu există doze în perioada aleasă.")
    }

    @Test
    fun `avertismentul medical apare pe hartie`() {
        // Aceeasi propozitie ca in Setari. Hartia ajunge la un medic, care
        // trebuie sa stie ce citeste: o evidenta tinuta de pacient, nu un
        // document clinic.
        assertThat(htmlRaport(raport()))
            .contains("nu oferă consiliere medicală")
    }

    @Test
    fun `starile dozelor se scriu in cuvinte, nu ca enum`() {
        val html = htmlRaport(raport(stare = StareDoza.IN_ASTEPTARE))

        assertThat(html).doesNotContain("IN_ASTEPTARE")
        assertThat(html).contains("Neconfirmat")
    }
}
