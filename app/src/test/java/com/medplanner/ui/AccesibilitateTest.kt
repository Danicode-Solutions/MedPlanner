package com.medplanner.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.medplanner.alarm.ContinutAlarma
import com.medplanner.alarm.RandAlarma
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.StareDoza
import com.medplanner.ui.alarma.EcranAlarma
import com.medplanner.ui.azi.EcranAzi
import com.medplanner.ui.azi.StareAzi
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.istoric.EcranIstoric
import com.medplanner.ui.istoric.RandIstoric
import com.medplanner.ui.istoric.StareIstoric
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Utilizatorul final poate avea 75 de ani si vedere slaba.
 *
 * Testele randeaza ecranele la scala de font dubla si verifica prezenta
 * elementelor esentiale: daca textul se rupe sau butoanele dispar sub marginea
 * ecranului, nodurile nu mai sunt gasite.
 */
@RunWith(RobolectricTestRunner::class)
class AccesibilitateTest {

    @get:Rule val compose = createComposeRule()

    private fun dozaContext(id: String, ora: Int) = DozaCuContext(
        doza = DozaEntity(
            id = id,
            gospodarieId = "g",
            tratamentId = "t",
            persoanaId = "p",
            programatLa = 0L,
            programatLocal = LocalDateTime.of(2026, 9, 1, ora, 0),
            stare = StareDoza.IN_ASTEPTARE,
            amanatPanaLa = null,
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
        relatieMasa = RelatieMasa.DUPA_MASA,
        numePersoana = "Maria",
        initiala = "M",
        culoare = 0xFF1B6CA8.toInt(),
    )

    private fun laScalaDubla(continut: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 2f)
            ) {
                TemaMedPlanner { continut() }
            }
        }
    }

    @Test
    fun `ecranul Azi ramane utilizabil la scala de font dubla`() {
        laScalaDubla {
            EcranAzi(
                stare = StareAzi(
                    aziDupaOra = listOf(LocalTime.of(14, 0) to listOf(dozaContext("d1", 14)))
                ),
                oraCurenta = LocalTime.of(12, 0),
                laApasareDoza = {},
                laFiltrare = {},
                laMarcheazaToate = {},
            )
        }

        compose.onNodeWithText("Nolpaza").assertIsDisplayed()
        compose.onNodeWithText("14:00").assertIsDisplayed()
    }

    @Test
    fun `restantele si actiunea in masa raman vizibile la scala dubla`() {
        laScalaDubla {
            EcranAzi(
                stare = StareAzi(restante = listOf(dozaContext("d1", 8))),
                oraCurenta = LocalTime.of(12, 0),
                laApasareDoza = {},
                laFiltrare = {},
                laMarcheazaToate = {},
            )
        }

        compose.onNodeWithText("1 restanță").assertIsDisplayed()
        compose.onNodeWithText("Marchează toate ca sărite").assertIsDisplayed()
    }

    @Test
    fun `ecranul de alarma pastreaza butoanele la scala dubla`() {
        laScalaDubla {
            EcranAlarma(
                continut = ContinutAlarma(
                    dozaIds = listOf("d1"),
                    titlu = "Este ora medicamentului",
                    randuri = listOf(RandAlarma("Maria — Nolpaza, 1 pastilă · După masă", pozaCale = null)),
                ),
                amanari = listOf(15, 30),
                laAmLuatTot = {},
                laAmanare = {},
                laSarPeste = {},
                laConfirmareIndividuala = {},
            )
        }

        // Ecranul de test are 470dp inaltime — sub pragul de la care actiunile
        // stau fixe jos —, deci totul deruleaza impreuna. Butoanele trebuie sa
        // poata fi aduse in ecran, nu taiate dintr-o zona fixa prea inalta.
        compose.onAllNodesWithText("Am luat").onFirst().performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Amână 15 min").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sar peste").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun `pe un ecran inalt butoanele alarmei stau fixe jos, fara derulare`() {
        laScalaDubla {
            EcranAlarma(
                continut = ContinutAlarma(
                    dozaIds = listOf("d1"),
                    titlu = "Este ora medicamentului",
                    randuri = listOf(RandAlarma("Maria — Nolpaza, 1 pastilă · După masă", pozaCale = null)),
                ),
                amanari = listOf(15, 30),
                laAmLuatTot = {},
                laAmanare = {},
                laSarPeste = {},
                laConfirmareIndividuala = {},
            )
        }

        // Fara performScrollTo: la 800dp, zona de jos e fixa si se vede direct.
        compose.onNodeWithText("Am luat").assertIsDisplayed()
        compose.onNodeWithText("Amână 15 min").assertIsDisplayed()
        compose.onNodeWithText("Sar peste").assertIsDisplayed()
    }

    @Test
    fun `starea unei doze e transmisa prin text, nu doar prin culoare`() {
        laScalaDubla {
            EcranAzi(
                stare = StareAzi(
                    aziDupaOra = listOf(LocalTime.of(14, 0) to listOf(dozaContext("d1", 14)))
                ),
                oraCurenta = LocalTime.of(12, 0),
                laApasareDoza = {},
                laFiltrare = {},
                laMarcheazaToate = {},
            )
        }

        // Regula din spec, sectiunea 8.7: nicio informatie doar prin culoare.
        compose.onNodeWithText("În așteptare").assertIsDisplayed()
    }

    @Test
    fun `bara de sus ofera un drum inapoi vizibil si descris`() {
        var inapoi = false
        laScalaDubla {
            com.medplanner.ui.comun.BaraCuInapoi(titlu = "Fișa persoanei") { inapoi = true }
        }

        compose.onNodeWithText("Fișa persoanei").assertIsDisplayed()
        // Sageata e text; cititorul de ecran are nevoie de descriere.
        compose.onNodeWithContentDescription("Înapoi").assertIsDisplayed()

        compose.onNodeWithContentDescription("Înapoi").performClick()
        org.junit.Assert.assertTrue(inapoi)
    }

    @Test
    fun `pastila persoanei are descriere pentru cititorul de ecran`() {
        laScalaDubla {
            PastilaPersoana(initiala = "M", culoare = 0xFF1B6CA8.toInt(), nume = "Maria")
        }

        compose.onNodeWithContentDescription("Maria").assertIsDisplayed()
    }

    @Test
    fun `eticheta de masa ramane vizibila, nu se pierde la spatiu putin`() {
        laScalaDubla {
            EcranAzi(
                stare = StareAzi(
                    aziDupaOra = listOf(LocalTime.of(14, 0) to listOf(dozaContext("d1", 14)))
                ),
                oraCurenta = LocalTime.of(12, 0),
                laApasareDoza = {},
                laFiltrare = {},
                laMarcheazaToate = {},
            )
        }

        compose.onNodeWithText("1 pastilă · După masă").assertIsDisplayed()
    }

    @Test
    fun `istoricul ramane lizibil la scala de font dubla`() {
        val azi = LocalDate.of(2026, 9, 10)
        laScalaDubla {
            EcranIstoric(
                stare = StareIstoric(
                    zile = listOf(
                        azi to listOf(
                            RandIstoric(
                                dozaId = "d1",
                                zi = azi,
                                ora = LocalTime.of(8, 0),
                                denumire = "Nolpaza",
                                dozaText = "1 pastilă",
                                numePersoana = "Maria",
                                initiala = "M",
                                culoare = 0xFF1B6CA8.toInt(),
                                stare = StareDoza.SARITA,
                                trecuta = true,
                                intarziereMinute = null,
                                confirmatLaOra = null,
                            )
                        )
                    )
                ),
                azi = azi,
                laPersoana = {},
                laInterval = {},
            )
        }

        // Antetul, filtrele si statisticile ocupa la scala dubla mai mult decat
        // fereastra de test: randul se aduce in vizor, ca un deget care
        // deruleaza. Ce se verifica ramane acelasi — ca nimic nu se rupe.
        compose.onNodeWithText("Nolpaza").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sărit").performScrollTo().assertIsDisplayed()
    }
}
