package com.medplanner.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.Persoana
import com.medplanner.fixturi.dispozitiv
import com.medplanner.fixturi.persoana
import com.medplanner.ui.persoane.EcranFisaPersoana
import com.medplanner.ui.persoane.StareFisa
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FisaPersoanaRutareTest {

    @get:Rule val compose = createComposeRule()

    private fun afiseaza(
        dispozitive: List<String>,
        persoana: Persoana = persoana(nume = "Maria"),
        laSalvare: (Persoana) -> Unit = {},
    ) {
        compose.setContent {
            TemaMedPlanner {
                EcranFisaPersoana(
                    stare = StareFisa(
                        persoana = persoana,
                        dispozitive = dispozitive.map { dispozitiv(it, nume = it) },
                    ),
                    laSalvare = laSalvare,
                    laComutareActiv = {},
                    laStergere = {},
                    laTratamentNou = {},
                    laEditareTratament = {},
                    laIstoric = {},
                    laInapoi = {},
                )
            }
        }
    }

    @Test
    fun `cu un singur telefon nu se intreaba nici de proprietar, nici de escaladare`() {
        afiseaza(dispozitive = listOf("Acest telefon"))

        // Pe un telefon singur ambele intrebari n-au sens si ar fi doua randuri
        // de zgomot intr-un ecran folosit de cineva de 75 de ani.
        compose.onNodeWithText("Alarmele sună pe").assertDoesNotExist()
        compose.onNodeWithText("Alertează îngrijitorul dacă nu confirmă în").assertDoesNotExist()
    }

    @Test
    fun `cu doua telefoane apar amandoua intrebarile`() {
        afiseaza(dispozitive = listOf("Telefonul fiului", "Telefonul mamei"))

        // `assertExists`, nu `assertIsDisplayed`: ecranul e scrollabil si sub
        // Robolectric are inaltime fixa, deci randurile de jos sunt in arbore
        // fara sa fie pe ecran.
        compose.onNodeWithText("Alarmele sună pe").assertExists()
        compose.onNodeWithText("Alertează îngrijitorul dacă nu confirmă în").assertExists()
        compose.onNodeWithText("Toate telefoanele").assertExists()
        compose.onNodeWithText("Niciodată").assertExists()
    }

    @Test
    fun `alegerea proprietarului si a escaladarii ajunge in persoana salvata`() {
        var salvata: Persoana? = null
        afiseaza(
            dispozitive = listOf("Telefonul fiului", "Telefonul mamei"),
            laSalvare = { salvata = it },
        )

        compose.onNodeWithText("Telefonul mamei").performScrollTo().performClick()
        compose.onNodeWithText("30 min").performScrollTo().performClick()
        compose.onNodeWithText("Salvează fișa").performScrollTo().performClick()

        assertThat(salvata?.dispozitivProprietarId).isEqualTo("Telefonul mamei")
        assertThat(salvata?.escaladareMinute).isEqualTo(30)
    }

    @Test
    fun `escaladarea se poate opri inapoi la niciodata`() {
        var salvata: Persoana? = null
        afiseaza(
            dispozitive = listOf("Telefonul fiului", "Telefonul mamei"),
            persoana = persoana(nume = "Maria").copy(escaladareMinute = 30),
            laSalvare = { salvata = it },
        )

        compose.onNodeWithText("Niciodată").performScrollTo().performClick()
        compose.onNodeWithText("Salvează fișa").performScrollTo().performClick()

        // Fara drum inapoi, o escaladare pusa din curiozitate ar ramane pe veci.
        assertThat(salvata?.escaladareMinute).isNull()
    }
}
