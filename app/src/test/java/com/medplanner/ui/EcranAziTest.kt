package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.StareDoza
import com.medplanner.ui.azi.EcranAzi
import com.medplanner.ui.azi.StareAzi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class EcranAziTest {

    @get:Rule val compose = createComposeRule()

    private fun dozaContext(id: String, ora: Int): DozaCuContext = DozaCuContext(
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
        relatieMasa = RelatieMasa.INDIFERENT,
        numePersoana = "Maria",
        initiala = "M",
        culoare = 0xFF4CAF50.toInt(),
    )

    private fun randeaza(
        stare: StareAzi,
        laMarcheazaToate: () -> Unit = {},
    ) {
        compose.setContent {
            TemaMedPlanner {
                EcranAzi(
                    stare = stare,
                    oraCurenta = LocalTime.of(12, 0),
                    laApasareDoza = {},
                    laFiltrare = {},
                    laMarcheazaToate = laMarcheazaToate,
                )
            }
        }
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
