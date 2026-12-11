package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.setari.SectiuneBackup
import com.medplanner.ui.setari.StareBackup
import com.medplanner.ui.setari.numeArhiva
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class SectiuneBackupTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun `numele fisierului poarta data, in forma sortabila`() {
        // Aici ISO e forma corecta, spre deosebire de ecrane: fisierele se
        // aseaza in ordine cronologica in orice manager de fisiere.
        assertThat(numeArhiva(LocalDate.of(2026, 9, 1))).isEqualTo("medplanner-2026-09-01.zip")
    }

    private fun afiseaza(stare: StareBackup = StareBackup.Inactiv) {
        compose.setContent {
            TemaMedPlanner {
                SectiuneBackup(
                    stare = stare,
                    numeFisier = "medplanner-2026-09-01.zip",
                    laExport = {},
                    laRestaurare = {},
                    laInchidereMesaj = {},
                )
            }
        }
    }

    @Test
    fun `sectiunea ofera ambele actiuni`() {
        afiseaza()

        compose.onNodeWithText("Salvează datele într-un fișier").assertIsDisplayed()
        compose.onNodeWithText("Restaurează dintr-un fișier").assertIsDisplayed()
    }

    @Test
    fun `restaurarea cere confirmare inainte sa deschida selectorul`() {
        afiseaza()

        compose.onNodeWithText("Restaurează dintr-un fișier").performClick()

        // Fara avertisment, o apasare gresita inseamna pierdere de date medicale.
        compose.onNodeWithText("Restaurarea înlocuiește tot").assertIsDisplayed()
        compose.onNodeWithText(
            "Tot ce e acum în aplicație — persoane, tratamente, istoric — " +
                "se înlocuiește cu ce e în fișier. Acțiunea nu se poate anula."
        ).assertIsDisplayed()
    }

    @Test
    fun `avertismentul se poate refuza`() {
        afiseaza()
        compose.onNodeWithText("Restaurează dintr-un fișier").performClick()

        compose.onNodeWithText("Renunță").performClick()

        compose.onNodeWithText("Restaurarea înlocuiește tot").assertDoesNotExist()
    }

    @Test
    fun `rezultatul reusit se afiseaza`() {
        afiseaza(StareBackup.Gata("Datele au fost salvate în fișierul ales."))

        compose.onNodeWithText("Datele au fost salvate în fișierul ales.").assertIsDisplayed()
    }

    @Test
    fun `esecul se afiseaza cu semn text, nu doar cu culoare`() {
        afiseaza(StareBackup.Esuat("Fișierul nu e o arhivă MedPlanner validă."))

        // Bannerul de eroare poarta pictograma si textul mesajului.
        compose.onNodeWithText("Fișierul nu e o arhivă MedPlanner validă.").assertIsDisplayed()
    }
}
