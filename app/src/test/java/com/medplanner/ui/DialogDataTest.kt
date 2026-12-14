package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.comun.DialogData
import com.medplanner.ui.comun.scaraCalendar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Calendarul de alegere a datei trebuie sa se vada intreg si pe telefoanele
 * inguste. Intr-un `AlertDialog` obisnuit, ultimele coloane ieseau din dialog:
 * in romana, unde saptamana incepe luni, sambata era taiata si duminica lipsea.
 */
@RunWith(RobolectricTestRunner::class)
class DialogDataTest {

    @get:Rule val compose = createComposeRule()

    private fun afiseaza() {
        compose.setContent {
            TemaMedPlanner {
                // Decembrie 2026: sambata 26 si duminica 27 cad pe ultimele coloane.
                DialogData(
                    initiala = LocalDate.of(2026, 12, 14),
                    laRenuntare = {},
                    laAlegere = {},
                )
            }
        }
    }

    /** Ziua e vizibila si nu e taiata de marginea dialogului. */
    private fun ziuaSeVedeIntreaga(zi: String) {
        val nod = compose.onNodeWithText(zi, substring = true)
        nod.assertIsDisplayed()
        val semantica = nod.fetchSemanticsNode()
        assertThat(semantica.boundsInWindow.width)
            .isAtLeast(semantica.size.width.toFloat() - 1f)
    }

    @Test
    @Config(qualifiers = "ro-w340dp-h720dp")
    fun `pe un telefon ingust sambata si duminica se vad intregi`() {
        afiseaza()

        ziuaSeVedeIntreaga("26 decembrie")
        ziuaSeVedeIntreaga("27 decembrie")
    }

    @Test
    @Config(qualifiers = "ro-w411dp-h891dp")
    fun `pe un telefon obisnuit sambata si duminica se vad intregi`() {
        afiseaza()

        ziuaSeVedeIntreaga("26 decembrie")
        ziuaSeVedeIntreaga("27 decembrie")
    }

    @Test
    fun `calendarul se micsoreaza doar cand nu incape`() {
        assertThat(scaraCalendar(411)).isEqualTo(1f)
        assertThat(scaraCalendar(384)).isEqualTo(1f)
        assertThat(scaraCalendar(340)).isWithin(0.001f).of(316f / 360f)
        // Nu coboara sub 0,6, ca zilele sa ramana destul de mari de atins.
        assertThat(scaraCalendar(150)).isEqualTo(0.6f)
    }
}
