package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.fixturi.persoana
import com.medplanner.ui.azi.EcranAzi
import com.medplanner.ui.azi.StareAzi
import com.medplanner.ui.azi.arataPrimiiPasi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalTime

/** La o instalare noua, „Azi" spune ce urmeaza, nu doar „Nimic de luat". */
@RunWith(RobolectricTestRunner::class)
class PrimiiPasiTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun `fara persoane, dupa incarcare, cardul se arata`() {
        assertThat(StareAzi(incarcat = true).arataPrimiiPasi()).isTrue()
    }

    @Test
    fun `pana se incarca nu se arata, ca sa nu clipeasca la fiecare pornire`() {
        assertThat(StareAzi(incarcat = false).arataPrimiiPasi()).isFalse()
    }

    @Test
    fun `cu o persoana adaugata cardul dispare`() {
        val stare = StareAzi(incarcat = true, persoane = listOf(persoana(nume = "Maria")))
        assertThat(stare.arataPrimiiPasi()).isFalse()
    }

    private fun randeaza(
        stare: StareAzi,
        permisiuniIncomplete: Boolean = false,
        laConfigurare: () -> Unit = {},
        laPersoanaNoua: () -> Unit = {},
    ) {
        compose.setContent {
            TemaMedPlanner {
                EcranAzi(
                    stare = stare,
                    oraCurenta = LocalTime.of(12, 0),
                    laApasareDoza = {},
                    laFiltrare = {},
                    laMarcheazaToate = {},
                    dataCurenta = LocalDate.of(2026, 9, 1),
                    permisiuniIncomplete = permisiuniIncomplete,
                    laConfigurare = laConfigurare,
                    laPersoanaNoua = laPersoanaNoua,
                )
            }
        }
    }

    @Test
    fun `cardul explica aplicatia, iar butonul duce la persoana noua`() {
        var apasari = 0
        randeaza(StareAzi(incarcat = true), laPersoanaNoua = { apasari++ })

        compose.onNodeWithText("Primii pași").assertIsDisplayed()
        compose.onNodeWithText("Nimic de luat azi.").assertDoesNotExist()
        compose.onNodeWithText("Adaugă o persoană").performClick()

        assertThat(apasari).isEqualTo(1)
    }

    @Test
    fun `cu persoane, ecranul gol ramane cel vechi`() {
        randeaza(StareAzi(incarcat = true, persoane = listOf(persoana(nume = "Maria"))))

        compose.onNodeWithText("Primii pași").assertDoesNotExist()
        compose.onNodeWithText("Nimic de luat azi.").assertIsDisplayed()
    }

    @Test
    fun `permisiunile lipsa se vad pe Azi, cu drumul spre configurare`() {
        var configurari = 0
        randeaza(
            StareAzi(incarcat = true),
            permisiuniIncomplete = true,
            laConfigurare = { configurari++ },
        )

        compose.onNodeWithText("Ca alarmele să sune").performClick()

        assertThat(configurari).isEqualTo(1)
    }

    @Test
    fun `cu permisiunile in regula bannerul nu apare`() {
        randeaza(StareAzi(incarcat = true), permisiuniIncomplete = false)

        compose.onNodeWithText("Ca alarmele să sune").assertDoesNotExist()
    }
}
