package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.setari.SectiuneSincronizare
import com.medplanner.ui.setari.StareEcranSincronizare
import com.medplanner.ui.setari.textUltimaSincronizare
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SectiuneSincronizareTest {

    @get:Rule val compose = createComposeRule()

    private val acum = 1_000_000_000L

    @Test
    fun `fara nicio runda se spune asta, nu se afiseaza o data falsa`() {
        assertThat(textUltimaSincronizare(null, acum))
            .isEqualTo("Nu s-a sincronizat încă niciodată.")
    }

    @Test
    fun `o sincronizare recenta se scrie in cuvinte`() {
        assertThat(textUltimaSincronizare(acum - 30_000L, acum))
            .isEqualTo("Sincronizat acum câteva secunde.")
    }

    @Test
    fun `o sincronizare de acum cateva minute se scrie in minute`() {
        assertThat(textUltimaSincronizare(acum - 5 * 60_000L, acum))
            .isEqualTo("Sincronizat acum 5 min.")
    }

    @Test
    fun `o sincronizare veche de ore se scrie in ore`() {
        assertThat(textUltimaSincronizare(acum - 3 * 3_600_000L, acum))
            .isEqualTo("Sincronizat acum 3 h.")
    }

    @Test
    fun `o sincronizare veche de zile se scrie in zile`() {
        assertThat(textUltimaSincronizare(acum - 2 * 86_400_000L, acum))
            .isEqualTo("Sincronizat acum 2 zile.")
    }

    @Test
    fun `modificarile care asteapta se numara pe ecran`() {
        compose.setContent {
            TemaMedPlanner {
                SectiuneSincronizare(
                    stare = StareEcranSincronizare(ultimaRunda = null, deTrimis = 3),
                    laSincronizareAcum = {},
                )
            }
        }

        compose.onNodeWithText("3 modificări așteaptă să plece.").assertIsDisplayed()
    }

    @Test
    fun `un esec se afiseaza cu semn text, nu doar cu culoare`() {
        compose.setContent {
            TemaMedPlanner {
                SectiuneSincronizare(
                    stare = StareEcranSincronizare(esec = "fără rețea"),
                    laSincronizareAcum = {},
                )
            }
        }

        compose.onNodeWithText("! Ultima încercare a eșuat: fără rețea").assertIsDisplayed()
    }

    @Test
    fun `butonul cere o runda`() {
        var cerut = false
        compose.setContent {
            TemaMedPlanner {
                SectiuneSincronizare(
                    stare = StareEcranSincronizare(),
                    laSincronizareAcum = { cerut = true },
                )
            }
        }

        compose.onNodeWithText("Sincronizează acum").performClick()

        assertThat(cerut).isTrue()
    }
}
