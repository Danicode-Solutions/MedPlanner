package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.Program
import com.medplanner.fixturi.tratamentProgramat
import com.medplanner.ui.azi.EcranAzi
import com.medplanner.ui.azi.TratamentLaNevoie
import com.medplanner.ui.azi.GardaAtingeriDuble
import com.medplanner.ui.azi.ProgresZi
import com.medplanner.ui.azi.StareAzi
import com.medplanner.ui.azi.grupeFaraRestante
import com.medplanner.ui.azi.dozeCuConfirmareRapida
import com.medplanner.ui.azi.poateConfirmaRapid
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class EcranAziTest {

    @get:Rule val compose = createComposeRule()

    private val ziua = LocalDate.of(2026, 9, 1)

    private fun laOra(ora: Int, minut: Int = 0): LocalDateTime = ziua.atTime(ora, minut)

    private fun dozaContext(
        id: String,
        ora: Int,
        minut: Int = 0,
        stare: StareDoza = StareDoza.IN_ASTEPTARE,
        amanatPanaLa: Long? = null,
        data: LocalDate = ziua,
        tratament: String = "t",
    ): DozaCuContext = DozaCuContext(
        doza = DozaEntity(
            id = id,
            gospodarieId = "g",
            tratamentId = tratament,
            persoanaId = "p",
            programatLa = 0L,
            programatLocal = data.atTime(ora, minut),
            stare = stare,
            amanatPanaLa = amanatPanaLa,
            numarAmanari = 0,
            declansatLa = null,
            confirmatLa = null,
            nota = null,
            creatLa = 0L,
            modificatLa = 0L,
            dispozitivOrigine = "d",
            sters = false,
            sincronizatLa = null,
        ),
        denumire = "Nolpaza",
        dozaText = "1 pastilă",
        relatieMasa = RelatieMasa.INDIFERENT,
        numePersoana = "Maria",
        initiala = "M",
        culoare = 0xFF4CAF50.toInt(),
    )

    private fun randeaza(
        stare: StareAzi,
        laMarcheazaToate: (List<String>) -> Unit = {},
        laAmLuatRapid: (DozaCuContext) -> Unit = {},
    ) {
        compose.setContent {
            TemaMedPlanner {
                EcranAzi(
                    stare = stare,
                    oraCurenta = LocalTime.of(12, 0),
                    laApasareDoza = {},
                    laFiltrare = {},
                    laMarcheazaToate = laMarcheazaToate,
                    laAmLuatRapid = laAmLuatRapid,
                    dataCurenta = LocalDate.of(2026, 9, 1),
                )
            }
        }
    }

    @Test
    fun `doza din ora urmatoare primeste butonul Am luat pe card`() {
        var confirmata: String? = null
        randeaza(
            stare = StareAzi(aziDupaOra = listOf(LocalTime.of(12, 30) to listOf(dozaContext("d1", 12, 30)))),
            laAmLuatRapid = { confirmata = it.doza.id },
        )

        compose.onNodeWithText("Am luat").performClick()
        assertThat(confirmata).isEqualTo("d1")
    }

    @Test
    fun `o a doua apasare imediata pe Am luat nu mai bifeaza nimic`() {
        var bifari = 0
        randeaza(
            stare = StareAzi(aziDupaOra = listOf(LocalTime.of(12, 30) to listOf(dozaContext("d1", 12, 30)))),
            laAmLuatRapid = { bifari++ },
        )

        // Pe ecranul real, cardul bifat pleaca si cel de sub el urca sub deget;
        // a doua atingere ar bifa alta doza. Aici cardul ramane, ca sa se vada
        // ca apasarea dubla e ignorata.
        compose.onNodeWithText("Am luat").performClick()
        compose.onNodeWithText("Am luat").performClick()

        assertThat(bifari).isEqualTo(1)
    }

    @Test
    fun `Am luat acum la nevoie trece prin garda, deci a doua atingere din pauza e ignorata`() {
        var inregistrari = 0
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = ziua)
            .copy(program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 2))
        compose.setContent {
            TemaMedPlanner {
                EcranAzi(
                    stare = StareAzi(laNevoie = listOf(TratamentLaNevoie(tratament, null))),
                    oraCurenta = LocalTime.of(12, 0),
                    laApasareDoza = {},
                    laFiltrare = {},
                    laMarcheazaToate = {},
                    laAmLuatAcum = { inregistrari++ },
                    dataCurenta = ziua,
                )
            }
        }

        compose.onNodeWithText("Am luat acum").performClick()
        compose.onNodeWithText("Am luat acum").performClick()

        assertThat(inregistrari).isEqualTo(1)
    }

    @Test
    fun `garda lasa o actiune, opreste a doua din pauza, apoi lasa iar`() {
        var timp = 10_000L
        val garda = GardaAtingeriDuble(pauzaMs = 1_500L, ceas = { timp })

        assertThat(garda.permite()).isTrue()
        timp += 300
        assertThat(garda.permite()).isFalse()
        timp += 1_500
        assertThat(garda.permite()).isTrue()
    }

    @Test
    fun `dupa Am luat din panou, bifarea rapida imediata e oprita`() {
        var timp = 10_000L
        val garda = GardaAtingeriDuble(pauzaMs = 1_500L, ceas = { timp })

        // Panoul dispare pe loc; a doua atingere cade pe lista de sub el.
        garda.marcheaza()
        timp += 200
        assertThat(garda.permite()).isFalse()
    }

    @Test
    fun `butonul rapid isi spune medicamentul si persoana cititorului de ecran`() {
        randeaza(StareAzi(aziDupaOra = listOf(LocalTime.of(12, 30) to listOf(dozaContext("d1", 12, 30)))))

        compose.onNodeWithContentDescription("Am luat Nolpaza, Maria").assertIsDisplayed()
    }

    @Test
    fun `doza de diseara nu are buton rapid, se confirma doar din panou`() {
        randeaza(StareAzi(aziDupaOra = listOf(LocalTime.of(20, 0) to listOf(dozaContext("d1", 20)))))

        compose.onNodeWithText("Am luat").assertDoesNotExist()
        compose.onNodeWithText("În așteptare").assertIsDisplayed()
    }

    @Test
    fun `fereastra rapida tine o ora inainte si oricat dupa`() {
        val pranz = laOra(12)
        assertThat(poateConfirmaRapid(dozaContext("a", 8), pranz, esteRestanta = false)).isTrue()
        assertThat(poateConfirmaRapid(dozaContext("b", 13), pranz, esteRestanta = false)).isTrue()
        assertThat(poateConfirmaRapid(dozaContext("c", 13, 1), pranz, esteRestanta = false)).isFalse()
        assertThat(poateConfirmaRapid(dozaContext("d", 20), pranz, esteRestanta = false)).isFalse()
    }

    @Test
    fun `fereastra rapida nu trece peste miezul noptii`() {
        // La 23:30, doza de maine de la 00:15 e la 45 de minute — dar e a zilei de maine.
        val tarziu = laOra(23, 30)
        assertThat(
            poateConfirmaRapid(dozaContext("m", 0, 15, data = ziua.plusDays(1)), tarziu, esteRestanta = false)
        ).isFalse()
        assertThat(poateConfirmaRapid(dozaContext("s", 23, 45), tarziu, esteRestanta = false)).isTrue()
    }

    @Test
    fun `o doza de ieri ramasa pe ecran peste noapte nu primeste butonul rapid`() {
        // Ecranul deschis ieri si lasat asa: azi la 07:30, doza de IERI de la 08:00
        // ar parea, dupa ora singura, sa fie peste o jumatate de ora.
        val dimineata = laOra(7, 30)
        assertThat(
            poateConfirmaRapid(dozaContext("ieri", 8, data = ziua.minusDays(1)), dimineata, esteRestanta = false)
        ).isFalse()
    }

    @Test
    fun `restantele recente au butonul rapid, cele vechi si dozele bifate nu`() {
        val dimineata = laOra(8)
        // De aseara de la 21:00: 11 ore, inca rapida.
        assertThat(
            poateConfirmaRapid(dozaContext("r1", 21, data = ziua.minusDays(1)), dimineata, esteRestanta = true)
        ).isTrue()
        // De ieri dimineata: 24 de ore. „Am luat" acum ar scrie ora de acum pe o
        // doza de ieri; se rezolva din panou, unde se alege ora.
        assertThat(
            poateConfirmaRapid(dozaContext("r2", 8, data = ziua.minusDays(1)), dimineata, esteRestanta = true)
        ).isFalse()
        assertThat(
            poateConfirmaRapid(dozaContext("l", 7, stare = StareDoza.LUATA), dimineata, esteRestanta = false)
        ).isFalse()
        assertThat(
            poateConfirmaRapid(dozaContext("s", 7, stare = StareDoza.SARITA), dimineata, esteRestanta = true)
        ).isFalse()
    }

    @Test
    fun `doza amanata se socoteste de la ora amanarii, nu de la cea programata`() {
        val utc = ZoneId.of("UTC")
        val laTrei = laOra(15).atZone(utc).toInstant().toEpochMilli()
        // Programata la 08:00, amanata pana la 15:00: la pranz nu e inca de luat.
        val amanata = dozaContext("a", 8, amanatPanaLa = laTrei)

        assertThat(poateConfirmaRapid(amanata, laOra(12), esteRestanta = false, zona = utc)).isFalse()
        assertThat(poateConfirmaRapid(amanata, laOra(14), esteRestanta = false, zona = utc)).isTrue()
    }

    private fun cuButon(restante: List<DozaCuContext>, deAzi: List<DozaCuContext>, acum: LocalDateTime) =
        dozeCuConfirmareRapida(restante, deAzi, acum)

    @Test
    fun `restanta de la 08 si doza de la 20 la 19 30, doar cea de la 20 are buton`() {
        val restanta = dozaContext("r8", 8)
        val seara = dozaContext("s20", 20)
        assertThat(cuButon(listOf(restanta), listOf(seara), laOra(19, 30))).containsExactly("s20")
    }

    @Test
    fun `restanta de la 08 si doza de la 20 la 10, doar cea de la 08 are buton`() {
        val restanta = dozaContext("r8", 8)
        val seara = dozaContext("s20", 20)
        assertThat(cuButon(listOf(restanta), listOf(seara), laOra(10))).containsExactly("r8")
    }

    @Test
    fun `restanta de ieri la 20 si doza de azi la 08, la 07 30 doar cea de azi are buton`() {
        val ieri = dozaContext("i20", 20, data = ziua.minusDays(1))
        val azi = dozaContext("a8", 8)
        assertThat(cuButon(listOf(ieri), listOf(azi), laOra(7, 30))).containsExactly("a8")
    }

    @Test
    fun `tratament din ora in ora, la 10 01 butonul ramane pe restanta de la 10, nu pe doza de la 11`() {
        val restanta = dozaContext("r10", 10)
        val urmatoarea = dozaContext("u11", 11)
        assertThat(cuButon(listOf(restanta), listOf(urmatoarea), laOra(10, 1))).containsExactly("r10")
    }

    @Test
    fun `la egalitate de distanta castiga doza de mai tarziu`() {
        val restanta = dozaContext("r10", 10)
        val urmatoarea = dozaContext("u11", 11)
        assertThat(cuButon(listOf(restanta), listOf(urmatoarea), laOra(10, 30))).containsExactly("u11")
    }

    @Test
    fun `doua tratamente diferite pastreaza ambele butonul`() {
        val a = dozaContext("a", 8, tratament = "t1")
        val b = dozaContext("b", 11, tratament = "t2")
        assertThat(cuButon(listOf(a), listOf(b), laOra(11))).containsExactly("a", "b")
    }

    @Test
    fun `o restanta de azi nu apare a doua oara in lista zilei`() {
        val restanta = dozaContext("d1", 8)
        val grupe = grupeFaraRestante(
            StareAzi(
                restante = listOf(restanta),
                aziDupaOra = listOf(
                    LocalTime.of(8, 0) to listOf(restanta),
                    LocalTime.of(14, 0) to listOf(dozaContext("d2", 14)),
                ),
            )
        )

        // Ora 08:00 ramane fara doze, deci dispare; 14:00 ramane neatinsa.
        assertThat(grupe.map { it.first }).containsExactly(LocalTime.of(14, 0))
        assertThat(grupe.single().second.map { it.doza.id }).containsExactly("d2")
    }

    @Test
    fun `restantele se acorda cu de de la 20 in sus`() {
        randeaza(
            stare = StareAzi(
                restante = (1..21).map { dozaContext("r$it", 7, stare = StareDoza.IN_ASTEPTARE, data = ziua.minusDays(1)) },
            ),
        )
        compose.onNodeWithText("21 de restanțe").assertIsDisplayed()
    }

    @Test
    fun `progresul zilei numara luate si sarite din total`() {
        val progres = ProgresZi.din(
            listOf(
                dozaContext("a", 8, stare = StareDoza.LUATA),
                dozaContext("b", 12, stare = StareDoza.SARITA),
                dozaContext("c", 20),
            )
        )

        assertThat(progres).isEqualTo(ProgresZi(luate = 1, sarite = 1, total = 3))
        assertThat(progres.fractie).isWithin(0.001f).of(1f / 3)
    }

    @Test
    fun `antetul arata progresul zilei in cuvinte`() {
        randeaza(
            StareAzi(
                aziDupaOra = listOf(LocalTime.of(20, 0) to listOf(dozaContext("d1", 20))),
                progres = ProgresZi(luate = 2, sarite = 1, total = 4),
            )
        )

        compose.onNodeWithText("2 din 4 doze luate azi, 1 sărită").assertIsDisplayed()
    }

    @Test
    fun `restantele se afiseaza cu numarul lor`() {
        randeaza(StareAzi(restante = listOf(dozaContext("d1", 8), dozaContext("d2", 9))))

        compose.onNodeWithText("2 restanțe").assertIsDisplayed()
    }

    @Test
    fun `o singura restanta foloseste singularul`() {
        randeaza(StareAzi(restante = listOf(dozaContext("d1", 8))))

        compose.onNodeWithText("1 restanță").assertIsDisplayed()
    }

    @Test
    fun `actiunea in masa cere confirmare inainte sa marcheze`() {
        var apelat = false
        randeaza(
            stare = StareAzi(restante = listOf(dozaContext("d1", 8))),
            laMarcheazaToate = { apelat = true },
        )

        compose.onNodeWithText("Marchează toate ca sărite").performClick()
        // Inca nu — a aparut dialogul. O actiune care sterge 40 de doze dintr-o
        // apasare nu are voie sa se execute la prima atingere.
        assertThat(apelat).isFalse()

        compose.onNodeWithText("Confirmă").performClick()
        assertThat(apelat).isTrue()
    }

    @Test
    fun `dialogul marcheaza doar restantele vazute cand s-a deschis`() {
        val stare = androidx.compose.runtime.mutableStateOf(
            StareAzi(restante = listOf(dozaContext("d1", 8)))
        )
        var marcate: List<String>? = null
        compose.setContent {
            TemaMedPlanner {
                EcranAzi(
                    stare = stare.value,
                    oraCurenta = LocalTime.of(12, 0),
                    laApasareDoza = {},
                    laFiltrare = {},
                    laMarcheazaToate = { marcate = it },
                    dataCurenta = ziua,
                )
            }
        }

        compose.onNodeWithText("Marchează toate ca sărite").performClick()
        // Dialogul e deschis; ecranul se reciteste si apare o a doua restanta.
        stare.value = StareAzi(restante = listOf(dozaContext("d1", 8), dozaContext("d2", 12)))
        compose.waitForIdle()
        compose.onNodeWithText("Confirmă").performClick()

        assertThat(marcate).containsExactly("d1")
    }

    @Test
    fun `renuntarea la dialog nu marcheaza nimic`() {
        var apelat = false
        randeaza(
            stare = StareAzi(restante = listOf(dozaContext("d1", 8))),
            laMarcheazaToate = { apelat = true },
        )

        compose.onNodeWithText("Marchează toate ca sărite").performClick()
        compose.onNodeWithText("Renunță").performClick()

        assertThat(apelat).isFalse()
    }

    @Test
    fun `fara restante sectiunea nu apare deloc`() {
        randeaza(StareAzi(aziDupaOra = listOf(LocalTime.of(14, 0) to listOf(dozaContext("d1", 14)))))

        compose.onNodeWithText("Marchează toate ca sărite").assertDoesNotExist()
    }

    @Test
    fun `o zi goala spune asta explicit`() {
        randeaza(StareAzi())

        compose.onNodeWithText("Nimic de luat azi.").assertIsDisplayed()
    }
}
