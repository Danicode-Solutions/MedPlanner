package com.medplanner.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.poze.StocarePoze
import com.medplanner.ui.comun.AlegePoza
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * `AlegePoza` nu are singura un container derulabil: in ecranul real,
 * `EcranAsistent`, traieste intr-o `Column` cu `verticalScroll`. Testele o
 * reproduc aici, ca `performScrollTo()` sa aiba fata de ce sa deruleze — la
 * fel cum ar fi in asistent, nu izolat intr-un viewport artificial.
 */
@RunWith(RobolectricTestRunner::class)
class AlegePozaTest {

    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext<Context>()

    private fun afiseaza(continut: @Composable () -> Unit) {
        compose.setContent {
            TemaMedPlanner {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) { continut() }
            }
        }
    }

    /** JPEG real, generat in memorie, ca decodarea sa aiba ce decoda. */
    private fun jpeg(latime: Int, inaltime: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(latime, inaltime, Bitmap.Config.ARGB_8888)
        return ByteArrayOutputStream()
            .also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            .toByteArray()
    }

    /** Scrie direct in photos/, ca sa nu depinda de StocarePoze.salveaza (asincron pe Dispatchers.IO). */
    private fun salveazaDirect(nume: String): String {
        val folder = File(context.filesDir, StocarePoze.SUBFOLDER).apply { mkdirs() }
        File(folder, nume).writeBytes(jpeg(400, 300))
        return "${StocarePoze.SUBFOLDER}/$nume"
    }

    @Test
    fun `butoanele de camera si de galerie exista intotdeauna`() {
        afiseaza { AlegePoza(pozaCale = null, laPozaNoua = {}, laStergere = {}) }

        compose.onNodeWithText("Fă o poză").performScrollTo().assertExists()
        compose.onNodeWithText("Alege din galerie").performScrollTo().assertExists()
    }

    @Test
    fun `titlul si explicatia sunt vizibile`() {
        afiseaza { AlegePoza(pozaCale = null, laPozaNoua = {}, laStergere = {}) }

        compose.onNodeWithText("Poza cutiei").performScrollTo().assertExists()
    }

    @Test
    fun `fara nicio poza aleasa, butonul de stergere nu exista`() {
        afiseaza { AlegePoza(pozaCale = null, laPozaNoua = {}, laStergere = {}) }

        compose.onNodeWithText("Șterge poza").assertDoesNotExist()
    }

    @Test
    fun `cu o poza aleasa, butonul de stergere apare si cheama laStergere`() {
        val cale = salveazaDirect("aleasa.jpg")
        var sters = false

        afiseaza { AlegePoza(pozaCale = cale, laPozaNoua = {}, laStergere = { sters = true }) }

        compose.onNodeWithText("Șterge poza").performScrollTo().assertExists()
        compose.onNodeWithText("Șterge poza").performClick()
        assertThat(sters).isTrue()
    }

    @Test
    fun `o cale catre un fisier inexistent arata mesajul de lipsa, nu un chenar gol`() {
        // Cazul care va aparea la sincronizare, in 3C: calea se replica, fisierul nu.
        afiseaza { AlegePoza(pozaCale = "photos/nu-exista.jpg", laPozaNoua = {}, laStergere = {}) }

        compose.onNodeWithText("Poza nu e pe acest telefon.").performScrollTo().assertExists()
    }

    @Test
    fun `o poza existenta nu arata mesajul de lipsa`() {
        val cale = salveazaDirect("prezenta.jpg")

        afiseaza { AlegePoza(pozaCale = cale, laPozaNoua = {}, laStergere = {}) }

        compose.onNodeWithText("Poza nu e pe acest telefon.").assertDoesNotExist()
    }
}
