package com.medplanner.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import com.medplanner.data.poze.StocarePoze
import com.medplanner.ui.comun.MiniaturaPoza
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
class MiniaturaPozaTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun `fara cale nu se deseneaza nimic`() {
        compose.setContent { TemaMedPlanner { MiniaturaPoza(cale = null, descriere = "Nolpaza") } }

        compose.onNodeWithContentDescription("Nolpaza").assertDoesNotExist()
    }

    @Test
    fun `o cale catre un fisier inexistent nu lasa un chenar gol`() {
        compose.setContent {
            TemaMedPlanner { MiniaturaPoza(cale = "photos/nu-exista.jpg", descriere = "Nolpaza") }
        }

        // Calea poate veni prin sincronizare de pe alt telefon, fara fisier.
        // Un chenar gol ar arata a defect; absenta arata a lipsa, ceea ce e.
        compose.onNodeWithContentDescription("Nolpaza").assertDoesNotExist()
    }

    @Test
    fun `o poza existenta chiar se deseneaza`() {
        // Perechea celor doua teste de absenta de mai sus. Fara ea, o miniatura
        // care nu deseneaza NICIODATA nimic ar trece toate testele — absenta
        // corecta si componenta moarta arata la fel.
        val context = ApplicationProvider.getApplicationContext<Context>()
        val folder = File(context.filesDir, StocarePoze.SUBFOLDER).apply { mkdirs() }
        val fisier = File(folder, "vizibila.jpg")
        fisier.writeBytes(
            ByteArrayOutputStream().also {
                Bitmap.createBitmap(60, 40, Bitmap.Config.ARGB_8888)
                    .compress(Bitmap.CompressFormat.JPEG, 90, it)
            }.toByteArray()
        )

        compose.setContent {
            TemaMedPlanner { MiniaturaPoza(cale = "photos/vizibila.jpg", descriere = "Nolpaza") }
        }

        compose.onNodeWithContentDescription("Nolpaza").assertExists()
    }
}
