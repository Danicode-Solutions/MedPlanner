package com.medplanner.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.medplanner.alarm.ContinutAlarma
import com.medplanner.alarm.RandAlarma
import com.medplanner.ui.alarma.EcranAlarma
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Poza cutiei pe ecranul de alarma.
 *
 * Ceea ce conteaza aici nu e ca poza se deseneaza — asta se verifica manual, pe
 * telefon, unde exista un fisier real. Ceea ce trebuie garantat pe JVM e ca
 * ABSENTA fisierului nu strica nimic: textul, informatia esentiala la 3
 * dimineata, ramane vizibil indiferent daca poza exista sau nu.
 */
@RunWith(RobolectricTestRunner::class)
class EcranAlarmaPozaTest {

    @get:Rule val compose = createComposeRule()

    private fun afiseaza(randuri: List<RandAlarma>) {
        compose.setContent {
            TemaMedPlanner {
                EcranAlarma(
                    continut = ContinutAlarma(
                        dozaIds = randuri.indices.map { "d$it" },
                        titlu = "Este ora medicamentului",
                        randuri = randuri,
                    ),
                    amanari = listOf(15, 30),
                    laAmLuatTot = {},
                    laAmanare = {},
                    laSarPeste = {},
                    laConfirmareIndividuala = {},
                )
            }
        }
    }

    @Test
    fun `textul ramane acolo si fara poza`() {
        afiseaza(listOf(RandAlarma("Maria — Nolpaza, 1 pastilă", pozaCale = null)))

        compose.onNodeWithText("Maria — Nolpaza, 1 pastilă").performScrollTo().assertExists()
    }

    @Test
    fun `o poza care lipseste de pe telefon nu ascunde textul`() {
        afiseaza(listOf(RandAlarma("Maria — Nolpaza", pozaCale = "photos/nu-exista.jpg")))

        // Cazul care va aparea la sincronizare, in 3C: calea se replica, fisierul
        // nu. Textul e informatia esentiala si nu are voie sa dispara.
        compose.onNodeWithText("Maria — Nolpaza").performScrollTo().assertExists()
    }

    @Test
    fun `doua medicamente au fiecare randul lui`() {
        afiseaza(
            listOf(
                RandAlarma("Maria — Nolpaza", pozaCale = null),
                RandAlarma("Maria — Concor", pozaCale = null),
            )
        )

        compose.onNodeWithText("Maria — Nolpaza").performScrollTo().assertExists()
        compose.onNodeWithText("Maria — Concor").performScrollTo().assertExists()
    }

    @Test
    fun `fiecare Am luat individual isi spune medicamentul si persoana`() {
        afiseaza(
            listOf(
                RandAlarma("Maria — Nolpaza", pozaCale = null),
                RandAlarma("Maria — Concor", pozaCale = null),
            )
        )

        compose.onNodeWithContentDescription("Am luat Maria — Nolpaza").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Am luat Maria — Concor").performScrollTo().assertExists()
    }
}
