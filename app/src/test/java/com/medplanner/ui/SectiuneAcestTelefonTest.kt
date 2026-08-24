package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.setari.SectiuneAcestTelefon
import com.medplanner.ui.setari.StareAcestTelefon
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SectiuneAcestTelefonTest {

    @get:Rule val compose = createComposeRule()

    private fun afiseaza(
        stare: StareAcestTelefon,
        laIngrijitor: (Boolean) -> Unit = {},
    ) {
        compose.setContent {
            TemaMedPlanner {
                SectiuneAcestTelefon(stare = stare, laNume = {}, laIngrijitor = laIngrijitor)
            }
        }
    }

    @Test
    fun `un telefon singur in gospodarie o spune`() {
        afiseaza(StareAcestTelefon(nume = "Acest telefon", esteIngrijitor = false))

        compose.onNodeWithText("Deocamdată e singurul telefon din gospodărie.").assertIsDisplayed()
    }

    @Test
    fun `celelalte telefoane se enumera`() {
        afiseaza(
            StareAcestTelefon(
                nume = "Telefonul fiului",
                esteIngrijitor = true,
                alteDispozitive = listOf("Telefonul mamei", "Tableta"),
            )
        )

        compose.onNodeWithText("Celelalte telefoane: Telefonul mamei, Tableta").assertIsDisplayed()
    }

    @Test
    fun `explicatia rolului spune ca alarmele proprii nu se schimba`() {
        afiseaza(StareAcestTelefon(nume = "x", esteIngrijitor = false))

        // Cineva care bifeaza „sunt ingrijitor" trebuie sa stie ca nu-si pierde
        // alarmele lui — altfel comutatorul e o loterie.
        compose.onNodeWithText(
            "Primești o alertă dacă cineva nu confirmă un medicament la timp. " +
                "Alarmele proprii nu se schimbă."
        ).assertIsDisplayed()
    }

    @Test
    fun `comutatorul de ingrijitor raporteaza schimbarea`() {
        var ales: Boolean? = null
        afiseaza(
            StareAcestTelefon(nume = "x", esteIngrijitor = false),
            laIngrijitor = { ales = it },
        )

        compose.onNodeWithText("Sunt îngrijitor").performClick()

        assertThat(ales).isTrue()
    }

    @Test
    fun `apasarea pe rand cand rolul e activ il dezactiveaza`() {
        var ales: Boolean? = null
        afiseaza(
            StareAcestTelefon(nume = "x", esteIngrijitor = true),
            laIngrijitor = { ales = it },
        )

        compose.onNodeWithText("Sunt îngrijitor").performClick()

        assertThat(ales).isFalse()
    }

    @Test
    fun `numele telefonului se afiseaza in camp`() {
        afiseaza(StareAcestTelefon(nume = "Telefonul lui tata"))

        compose.onNodeWithText("Telefonul lui tata").assertIsDisplayed()
    }
}
