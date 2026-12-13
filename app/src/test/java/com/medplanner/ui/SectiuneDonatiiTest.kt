package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.donatii.Disponibilitate
import com.medplanner.donatii.MesajDonatie
import com.medplanner.donatii.ProdusDonatie
import com.medplanner.donatii.StareDonatii
import com.medplanner.ui.setari.SectiuneDonatii
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SectiuneDonatiiTest {

    @get:Rule val compose = createComposeRule()

    private val produse = listOf(
        ProdusDonatie("donatie_10", "10,00 lei"),
        ProdusDonatie("donatie_25", "25,00 lei"),
        ProdusDonatie("donatie_50", "50,00 lei"),
    )

    private val textFix =
        "MedPlanner e gratuit și fără reclame. Dacă îți e de folos, poți susține dezvoltarea " +
            "cu o donație prin Google Play. Donația nu deblochează nimic."

    private fun afiseaza(
        stare: StareDonatii = StareDonatii(),
        laDonatie: (String) -> Unit = {},
        laInchidereMesaj: () -> Unit = {},
    ) {
        compose.setContent {
            TemaMedPlanner {
                SectiuneDonatii(
                    stare = stare,
                    laDonatie = laDonatie,
                    laInchidereMesaj = laInchidereMesaj,
                )
            }
        }
    }

    @Test
    fun `se verifica Google Play`() {
        afiseaza()

        compose.onNodeWithText("Susține MedPlanner").assertIsDisplayed()
        compose.onNodeWithText("Se verifică Google Play…").assertIsDisplayed()
        compose.onNodeWithText("Donează 10,00 lei").assertDoesNotExist()
    }

    @Test
    fun `disponibil apar cele trei preturi in ordine`() {
        var ales: String? = null
        afiseaza(
            StareDonatii(disponibilitate = Disponibilitate.DISPONIBIL, produse = produse),
            laDonatie = { ales = it },
        )

        compose.onNodeWithText("Donează 10,00 lei").assertIsDisplayed()
        compose.onNodeWithText("Donează 25,00 lei").assertIsDisplayed()
        compose.onNodeWithText("Donează 50,00 lei").assertIsDisplayed()
        compose.onNodeWithText("Donează 25,00 lei").performClick()
        assertThat(ales).isEqualTo("donatie_25")
    }

    @Test
    fun `indisponibil explica de ce si nu are butoane`() {
        afiseaza(StareDonatii(disponibilitate = Disponibilitate.INDISPONIBIL, produse = produse))

        compose.onNodeWithText(
            "Donațiile merg doar prin Google Play, care nu e disponibil acum pe acest telefon."
        ).assertIsDisplayed()
        compose.onNodeWithText("Donează 10,00 lei").assertDoesNotExist()
    }

    @Test
    fun `plata in asteptare arata mesajul`() {
        afiseaza(
            StareDonatii(
                disponibilitate = Disponibilitate.DISPONIBIL,
                produse = produse,
                mesaj = MesajDonatie.IN_ASTEPTARE,
            )
        )

        compose.onNodeWithText("Plata e în așteptare. Când se confirmă, îți mulțumim aici.")
            .assertIsDisplayed()
        compose.onNodeWithText("Închide").assertDoesNotExist()
    }

    @Test
    fun `multumirea se poate inchide`() {
        var inchis = false
        afiseaza(
            StareDonatii(
                disponibilitate = Disponibilitate.DISPONIBIL,
                produse = produse,
                mesaj = MesajDonatie.MULTUMIM,
            ),
            laInchidereMesaj = { inchis = true },
        )

        compose.onNodeWithText("Mulțumim pentru susținere!").assertIsDisplayed()
        compose.onNodeWithText("Închide").performClick()
        assertThat(inchis).isTrue()
    }

    @Test
    fun `eroarea se poate inchide`() {
        var inchis = false
        afiseaza(
            StareDonatii(
                disponibilitate = Disponibilitate.DISPONIBIL,
                produse = produse,
                mesaj = MesajDonatie.EROARE,
            ),
            laInchidereMesaj = { inchis = true },
        )

        compose.onNodeWithText("Plata nu s-a făcut. Poți încerca din nou.").assertIsDisplayed()
        compose.onNodeWithText("Închide").performClick()
        assertThat(inchis).isTrue()
    }

    @Test
    fun `randul permanent apare dupa sustinere`() {
        afiseaza(StareDonatii(aSustinut = true))

        compose.onNodeWithText("Ai susținut MedPlanner. Mulțumim!").assertIsDisplayed()
    }

    @Test
    fun `textul fix apare in orice stare`() {
        afiseaza(StareDonatii(disponibilitate = Disponibilitate.INDISPONIBIL))

        compose.onNodeWithText(textFix).assertIsDisplayed()
    }
}
