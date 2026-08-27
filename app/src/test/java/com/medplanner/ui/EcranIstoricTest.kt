package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.persoana
import com.medplanner.ui.istoric.EcranIstoric
import com.medplanner.ui.istoric.RandIstoric
import com.medplanner.ui.istoric.StareIstoric
import com.medplanner.ui.istoric.numeRaport
import com.medplanner.ui.istoric.textStare
import com.medplanner.ui.istoric.textStatistici
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class EcranIstoricTest {

    @get:Rule val compose = createComposeRule()

    private val azi = LocalDate.of(2026, 9, 10)

    private fun rand(
        id: String = "d1",
        zi: LocalDate = azi,
        ora: LocalTime = LocalTime.of(8, 0),
        stare: StareDoza = StareDoza.LUATA,
        trecuta: Boolean = true,
        intarziere: Long? = 0L,
        confirmatLa: LocalTime? = LocalTime.of(8, 0),
    ) = RandIstoric(
        dozaId = id,
        zi = zi,
        ora = ora,
        denumire = "Nolpaza",
        dozaText = "1 pastilă",
        numePersoana = "Maria",
        initiala = "M",
        culoare = 0xFF1B6CA8.toInt(),
        stare = stare,
        trecuta = trecuta,
        intarziereMinute = intarziere,
        confirmatLaOra = confirmatLa,
    )

    @Test
    fun `o doza luata la timp se scrie cu ora confirmarii`() {
        assertThat(textStare(rand())).isEqualTo("✓ Luat la 08:00")
    }

    @Test
    fun `o intarziere mare se scrie explicit`() {
        val text = textStare(rand(intarziere = 45, confirmatLa = LocalTime.of(8, 45)))

        assertThat(text).isEqualTo("✓ Luat la 08:45, cu 45 min întârziere")
    }

    @Test
    fun `o intarziere mica nu se numeste intarziere`() {
        // Zece minute nu sunt o problema de aderenta; scrise ca „intarziere",
        // ar face un istoric sanatos sa arate plin de abateri.
        val text = textStare(rand(intarziere = 10, confirmatLa = LocalTime.of(8, 10)))

        assertThat(text).isEqualTo("✓ Luat la 08:10")
    }

    @Test
    fun `o doza sarita si una restanta se disting in text`() {
        assertThat(textStare(rand(stare = StareDoza.SARITA, confirmatLa = null, intarziere = null)))
            .isEqualTo("✗ Sărit")
        assertThat(
            textStare(rand(stare = StareDoza.IN_ASTEPTARE, confirmatLa = null, intarziere = null))
        ).isEqualTo("● Restanță")
        assertThat(
            textStare(
                rand(
                    stare = StareDoza.IN_ASTEPTARE,
                    trecuta = false,
                    confirmatLa = null,
                    intarziere = null,
                )
            )
        ).isEqualTo("● În așteptare")
    }

    @Test
    fun `statisticile fara date spun asta, nu afiseaza zero`() {
        val linii = textStatistici(StatisticiIstoric.GOALA)

        // „doze trecute", nu „doze": lista de dedesubt poate avea doze de azi
        // care inca n-au venit, iar textul n-are voie s-o contrazica.
        assertThat(linii).containsExactly("Încă nu există doze trecute în intervalul ales.")
    }

    @Test
    fun `statisticile complete contin aderenta, intarzierea si medicamentul ratat`() {
        val linii = textStatistici(
            StatisticiIstoric(
                trecute = 10,
                luate = 8,
                sarite = 2,
                restante = 0,
                aderenta = 0.8,
                intarziereMedieMinute = 12,
                celMaiRatat = "Nolpaza",
            )
        )

        assertThat(linii).containsExactly(
            "Aderență: 80% — 8 luate din 10",
            "Întârziere medie: 12 min",
            "Cel mai des ratat: Nolpaza",
        ).inOrder()
    }

    @Test
    fun `ecranul afiseaza ziua, ora si medicamentul`() {
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(
                    stare = StareIstoric(zile = listOf(azi to listOf(rand()))),
                    azi = azi,
                    laPersoana = {},
                    laInterval = {},
                )
            }
        }

        compose.onNodeWithText("Azi").assertIsDisplayed()
        compose.onNodeWithText("08:00").assertIsDisplayed()
        compose.onNodeWithText("Nolpaza").assertIsDisplayed()
        compose.onNodeWithText("✓ Luat la 08:00").assertIsDisplayed()
    }

    @Test
    fun `un istoric gol spune ca e gol`() {
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(stare = StareIstoric(), azi = azi, laPersoana = {}, laInterval = {})
            }
        }

        compose.onNodeWithText("Niciun istoric în intervalul ales.").assertIsDisplayed()
    }

    @Test
    fun `alegerea unui interval ajunge la model`() {
        var ales = 0
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(
                    stare = StareIstoric(zile = listOf(azi to listOf(rand()))),
                    azi = azi,
                    laPersoana = {},
                    laInterval = { ales = it },
                )
            }
        }

        compose.onNodeWithText("Ultimele 7 zile").performClick()

        assertThat(ales).isEqualTo(7)
    }

    @Test
    fun `alegerea unei persoane ajunge la model`() {
        var ales: String? = "nimic"
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(
                    stare = StareIstoric(
                        zile = listOf(azi to listOf(rand())),
                        persoane = listOf(
                            persoana(id = "pers-1", nume = "Maria"),
                            persoana(id = "pers-2", nume = "Ion"),
                        ),
                    ),
                    azi = azi,
                    laPersoana = { ales = it },
                    laInterval = {},
                )
            }
        }

        compose.onNodeWithText("Ion").performClick()

        assertThat(ales).isEqualTo("pers-2")
    }

    @Test
    fun `butonul de raport apare cand e aleasa o persoana`() {
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(
                    stare = StareIstoric(
                        zile = listOf(azi to listOf(rand())),
                        persoanaFiltrata = "pers-1",
                    ),
                    azi = azi,
                    laPersoana = {},
                    laInterval = {},
                    laRaport = {},
                )
            }
        }

        compose.onNodeWithText("Raport pentru medic").performScrollTo().assertExists()
    }

    @Test
    fun `cu mai multe persoane si niciuna aleasa, butonul spune ce lipseste`() {
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(
                    stare = StareIstoric(
                        zile = listOf(azi to listOf(rand())),
                        persoane = listOf(persoana("pers-1", "Maria"), persoana("pers-2", "Ion")),
                        persoanaFiltrata = null,
                    ),
                    azi = azi,
                    laPersoana = {},
                    laInterval = {},
                    laRaport = {},
                )
            }
        }

        compose.onNodeWithText("Alege o persoană ca să poți genera raportul.")
            .performScrollTo()
            .assertExists()
    }

    @Test
    fun `cu o singura persoana raportul nu mai cere o alegere`() {
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(
                    stare = StareIstoric(
                        zile = listOf(azi to listOf(rand())),
                        persoane = listOf(persoana("pers-1", "Maria")),
                        persoanaFiltrata = null,
                    ),
                    azi = azi,
                    laPersoana = {},
                    laInterval = {},
                    laRaport = {},
                )
            }
        }

        // Filtrul de persoane nu se deseneaza cand exista una singura, deci
        // `persoanaFiltrata` nu are cum sa se umple. Cerand o alegere aici, am
        // fi facut raportul imposibil de generat in gospodaria cea mai
        // obisnuita — cea cu un singur pacient.
        compose.onNodeWithText("Raport pentru medic").performScrollTo().assertExists()
        compose.onNodeWithText("Alege o persoană ca să poți genera raportul.").assertDoesNotExist()
    }

    @Test
    fun `numele fisierului poarta persoana si data, in forma sortabila`() {
        assertThat(numeRaport("Maria Popescu", LocalDate.of(2026, 9, 1)))
            .isEqualTo("medplanner-maria-popescu-2026-09-01.pdf")
    }

    @Test
    fun `diacriticele si spatiile din nume nu ajung in numele fisierului`() {
        // Un nume de fisier cu „ș" sau spatii supravietuieste pe Android, dar se
        // sparge la primul client de e-mail mai vechi care il primeste.
        assertThat(numeRaport("Ștefan Ionescu", LocalDate.of(2026, 9, 1)))
            .isEqualTo("medplanner-stefan-ionescu-2026-09-01.pdf")
    }
}
