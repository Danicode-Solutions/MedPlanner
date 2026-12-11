package com.medplanner.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.tratament.AlegereProgram
import com.medplanner.ui.tratament.EcranAsistent
import com.medplanner.ui.tratament.PasAsistent
import com.medplanner.ui.tratament.StareAsistent
import com.medplanner.ui.tratament.cuTextInvalid
import com.medplanner.ui.tratament.etichetaButonInainte
import com.medplanner.ui.tratament.valideaza
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Campurile numerice ale asistentului isi tin textul asa cum a fost tastat:
 * un camp golit nu sare inapoi la 1, iar „0," nu se transforma in „0.0".
 */
@RunWith(RobolectricTestRunner::class)
class EcranAsistentCampuriTest {

    @get:Rule val compose = createComposeRule()

    private var stare by mutableStateOf(StareAsistent())

    private fun randeaza(initiala: StareAsistent) {
        stare = initiala
        compose.setContent {
            TemaMedPlanner {
                EcranAsistent(
                    stare = stare,
                    persoane = emptyList(),
                    probleme = emptyList(),
                    areIstoric = false,
                    previzualizare = { emptyList() },
                    laActualizare = { transformare -> stare = transformare(stare) },
                    laPas = {},
                    laInainte = {},
                    laInapoi = {},
                    laSalvare = {},
                )
            }
        }
    }

    @Test
    fun `din 8 ore in 6 ore, golind campul si scriind 6`() {
        randeaza(
            StareAsistent(
                pasCurent = PasAsistent.PROGRAM,
                alegereProgram = AlegereProgram.INTERVAL,
                intervalOre = 8,
            )
        )

        compose.onNodeWithText("La câte ore").performTextClearance()
        compose.onNodeWithText("La câte ore").performTextInput("6")

        assertThat(stare.intervalOre).isEqualTo(6)
        compose.onNodeWithText("6").assertIsDisplayed()
    }

    @Test
    fun `campul gol spune de ce nu e bun, iar validarea il refuza`() {
        randeaza(
            StareAsistent(
                pasCurent = PasAsistent.PROGRAM,
                alegereProgram = AlegereProgram.INTERVAL,
                intervalOre = 8,
            )
        )

        compose.onNodeWithText("La câte ore").performTextClearance()

        compose.onNodeWithText("Scrie un număr întreg, cel puțin 1.").assertIsDisplayed()
        assertThat(valideaza(stare.copy(persoanaId = "p", denumire = "x", doza = "1"))).isNotEmpty()
    }

    @Test
    fun `model care ramane cu o actualizare in urma nu strica tastarea rapida`() {
        // Fiecare actualizare ajunge in stare abia la urmatoarea: simuleaza tastele
        // venite intre cadru si aplicarea in model. „605" nu are voie sa devina „650".
        val asteapta = ArrayDeque<(StareAsistent) -> StareAsistent>()
        stare = StareAsistent(
            pasCurent = PasAsistent.STOC,
            stocCurent = 30.0,
        )
        compose.setContent {
            TemaMedPlanner {
                EcranAsistent(
                    stare = stare,
                    persoane = emptyList(),
                    probleme = emptyList(),
                    areIstoric = false,
                    previzualizare = { emptyList() },
                    laActualizare = { transformare ->
                        asteapta.addLast(transformare)
                        if (asteapta.size > 1) stare = asteapta.removeFirst()(stare)
                    },
                    laPas = {},
                    laInainte = {},
                    laInapoi = {},
                    laSalvare = {},
                )
            }
        }

        compose.onNodeWithText("Câte unități ai").performTextClearance()
        "605".forEach { compose.onNodeWithText("Câte unități ai").performTextInput(it.toString()) }

        compose.onNodeWithText("605").assertIsDisplayed()
    }

    @Test
    fun `peste 24 de ore campul spune de ce`() {
        randeaza(
            StareAsistent(
                pasCurent = PasAsistent.PROGRAM,
                alegereProgram = AlegereProgram.INTERVAL,
                intervalOre = 8,
            )
        )

        compose.onNodeWithText("La câte ore").performTextClearance()
        compose.onNodeWithText("La câte ore").performTextInput("48")

        compose.onNodeWithText("Pentru intervale mai mari de 24 de ore, folosește „la fiecare N zile”.")
            .assertIsDisplayed()
    }

    @Test
    fun `text gresit intr-un camp optional ajunge in stare ca sa blocheze salvarea`() {
        randeaza(StareAsistent(pasCurent = PasAsistent.STOC, stocCurent = 30.0))

        compose.onNodeWithText("Câte unități ai").performTextClearance()
        compose.onNodeWithText("Câte unități ai").performTextInput("12,,5")

        assertThat(stare.campuriInvalide).containsKey("stocCurent")
        assertThat(valideaza(stare.copy(persoanaId = "p", denumire = "x", doza = "1"))).isNotEmpty()
    }

    @Test
    fun `la stoc gol butonul de jos spune Sar peste`() {
        randeaza(StareAsistent(pasCurent = PasAsistent.STOC))

        // Butonul e sub pliu in fereastra mica a testului: conteaza ca exista.
        compose.onNodeWithText("Sar peste").assertExists()
        assertThat(etichetaButonInainte(stare)).isEqualTo("Sar peste")
    }

    @Test
    fun `dupa ce stocul e completat butonul de jos spune Continua`() {
        randeaza(StareAsistent(pasCurent = PasAsistent.STOC))

        compose.onNodeWithText("Câte unități ai").performTextInput("19")

        compose.onNodeWithText("Continuă").assertExists()
        compose.onNodeWithText("Sar peste").assertDoesNotExist()
        assertThat(etichetaButonInainte(stare)).isEqualTo("Continuă")
    }

    @Test
    fun `stoc cu text gresit are butonul Continua, nu Sar peste`() {
        val stareGresita = StareAsistent(pasCurent = PasAsistent.STOC)
            .cuTextInvalid("stocCurent", "12,,5")

        assertThat(etichetaButonInainte(stareGresita)).isEqualTo("Continuă")
    }

    @Test
    fun `pragul de zile completat sau gresit are tot Continua`() {
        val prag = StareAsistent(pasCurent = PasAsistent.STOC, pragZile = 3)
        val pragGresit = StareAsistent(pasCurent = PasAsistent.STOC)
            .cuTextInvalid("pragZile", "x")

        assertThat(etichetaButonInainte(prag)).isEqualTo("Continuă")
        assertThat(etichetaButonInainte(pragGresit)).isEqualTo("Continuă")
    }

    @Test
    fun `la celelalte pasi butonul ramane Continua`() {
        PasAsistent.entries.filter { it != PasAsistent.STOC }.forEach {
            assertThat(etichetaButonInainte(StareAsistent(pasCurent = it))).isEqualTo("Continuă")
        }
    }

    @Test
    fun `jumatate de pastila se poate scrie cu virgula`() {
        randeaza(
            StareAsistent(
                pasCurent = PasAsistent.STOC,
                stocCurent = 10.0,
                unitatePeDoza = 1.0,
            )
        )

        compose.onNodeWithText("Cât se consumă pe doză").performTextClearance()
        compose.onNodeWithText("Cât se consumă pe doză").performTextInput("0,")
        compose.onNodeWithText("Cât se consumă pe doză").performTextInput("5")

        assertThat(stare.unitatePeDoza).isEqualTo(0.5)
        compose.onNodeWithText("0,5").assertIsDisplayed()
    }
}
