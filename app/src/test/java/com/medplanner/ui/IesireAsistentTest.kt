package com.medplanner.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.ui.tratament.EcranAsistent
import com.medplanner.ui.tratament.PasAsistent
import com.medplanner.ui.tratament.StareAsistent
import com.medplanner.ui.tratament.areModificari
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Iesirea din asistent nu mai arunca in tacere ce a completat utilizatorul. */
@RunWith(RobolectricTestRunner::class)
class IesireAsistentTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val initiala = StareAsistent(persoanaId = "p1")

    @Test
    fun `starea neatinsa nu are modificari`() {
        assertThat(areModificari(initiala, initiala)).isFalse()
    }

    @Test
    fun `schimbarea relatiei cu masa e o modificare`() {
        val schimbata = initiala.copy(relatieMasa = RelatieMasa.DUPA_MASA)
        assertThat(areModificari(schimbata, initiala)).isTrue()
    }

    @Test
    fun `umblatul intre pasi nu e o modificare`() {
        val pePas = initiala.copy(pasCurent = PasAsistent.STOC)
        assertThat(areModificari(pePas, initiala)).isFalse()
    }

    @Test
    fun `denumirea scrisa si apoi stearsa nu mai e o modificare`() {
        val scrisa = initiala.copy(denumire = "Nolpaza")
        assertThat(areModificari(scrisa, initiala)).isTrue()
        assertThat(areModificari(scrisa.copy(denumire = ""), initiala)).isFalse()
    }

    @Test
    fun `text invalid tastat intr-un camp optional e o modificare`() {
        val stare = initiala.copy(campuriInvalide = mapOf("stocCurent" to "12,,5"))
        assertThat(areModificari(stare, initiala)).isTrue()
    }

    private fun randeaza(areModificari: Boolean, laInchidere: () -> Unit) {
        compose.setContent {
            TemaMedPlanner {
                EcranAsistent(
                    stare = initiala,
                    persoane = emptyList(),
                    probleme = emptyList(),
                    areIstoric = false,
                    previzualizare = { emptyList() },
                    laActualizare = {},
                    laPas = {},
                    laInainte = {},
                    laInapoi = {},
                    laSalvare = {},
                    laInchidere = laInchidere,
                    areModificari = areModificari,
                )
            }
        }
    }

    @Test
    fun `sageata de sus iese direct cand nu s-a schimbat nimic`() {
        var inchis = 0
        randeaza(areModificari = false) { inchis++ }

        compose.onNodeWithContentDescription("Înapoi").performClick()

        assertThat(inchis).isEqualTo(1)
        compose.onNodeWithText("Renunți la modificări?").assertDoesNotExist()
    }

    @Test
    fun `sageata de sus intreaba cand s-a schimbat ceva`() {
        var inchis = 0
        randeaza(areModificari = true) { inchis++ }

        compose.onNodeWithContentDescription("Înapoi").performClick()

        compose.onNodeWithText("Renunți la modificări?").assertExists()
        assertThat(inchis).isEqualTo(0)
    }

    @Test
    fun `Continua completarea inchide dialogul fara sa iasa`() {
        var inchis = 0
        randeaza(areModificari = true) { inchis++ }

        compose.onNodeWithContentDescription("Înapoi").performClick()
        compose.onNodeWithText("Continuă completarea").performClick()

        compose.onNodeWithText("Renunți la modificări?").assertDoesNotExist()
        assertThat(inchis).isEqualTo(0)
    }

    @Test
    fun `butonul Inapoi al sistemului intreaba cand s-a schimbat ceva`() {
        var inchis = 0
        randeaza(areModificari = true) { inchis++ }

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        compose.onNodeWithText("Renunți la modificări?").assertExists()
        assertThat(inchis).isEqualTo(0)
    }

    @Test
    fun `Renunta la modificari iese`() {
        var inchis = 0
        randeaza(areModificari = true) { inchis++ }

        compose.onNodeWithContentDescription("Înapoi").performClick()
        compose.onNodeWithText("Renunță la modificări").performClick()

        assertThat(inchis).isEqualTo(1)
    }
}
