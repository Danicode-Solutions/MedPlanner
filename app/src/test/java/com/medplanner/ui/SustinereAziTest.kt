package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.fixturi.persoana
import com.medplanner.ui.azi.EcranAzi
import com.medplanner.ui.azi.StareAzi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalTime

/** Linkul mic „Susține MedPlanner cu o donație" de la capatul listei Azi. */
@RunWith(RobolectricTestRunner::class)
class SustinereAziTest {

    @get:Rule val compose = createComposeRule()

    private val text = "Susține MedPlanner cu o donație"

    private val cuPersoane = StareAzi(incarcat = true, persoane = listOf(persoana(nume = "Maria")))

    private fun randeaza(
        stare: StareAzi,
        aratSustinere: Boolean,
        laSustinere: () -> Unit = {},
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
                    aratSustinere = aratSustinere,
                    laSustinere = laSustinere,
                )
            }
        }
    }

    @Test
    fun `linkul apare pentru cine nu a donat`() {
        randeaza(cuPersoane, aratSustinere = true)

        compose.onNodeWithText(text).assertIsDisplayed()
    }

    @Test
    fun `linkul nu apare cand nu e cerut`() {
        randeaza(cuPersoane, aratSustinere = false)

        compose.onNodeWithText(text).assertDoesNotExist()
    }

    @Test
    fun `linkul nu apare cat timp se vad Primii pasi`() {
        randeaza(StareAzi(incarcat = true), aratSustinere = true)

        compose.onNodeWithText("Primii pași").assertIsDisplayed()
        compose.onNodeWithText(text).assertDoesNotExist()
    }

    @Test
    fun `linkul nu apare cat timp ziua se incarca`() {
        randeaza(StareAzi(incarcat = false), aratSustinere = true)

        compose.onNodeWithText(text).assertDoesNotExist()
    }

    @Test
    fun `atingerea linkului cere sustinerea`() {
        var cereri = 0
        randeaza(cuPersoane, aratSustinere = true, laSustinere = { cereri++ })

        compose.onNodeWithText(text).performClick()

        assertThat(cereri).isEqualTo(1)
    }
}
