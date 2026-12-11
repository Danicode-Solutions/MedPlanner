package com.medplanner.ui.sanatate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.alarm.RezumatSanatate
import com.medplanner.domain.prezentare.cuNumar
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.ui.comun.Banner
import com.medplanner.ui.comun.BaraCuInapoi
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.TitluSectiune
import com.medplanner.ui.comun.Ton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val FORMAT_MOMENT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM HH:mm:ss")

@Composable
fun EcranSanatateAlarme(
    stare: StareSanatate,
    laConfigurare: () -> Unit,
    laInapoi: () -> Unit,
) {
    val zona = ZoneId.systemDefault()

    Column(modifier = Modifier.fillMaxSize()) {
        BaraCuInapoi(titlu = stringResource(R.string.sanatate_titlu), laInapoi = laInapoi)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val rezumat = stare.rezumat
            if (rezumat != null) {
                val aProbleme = rezumat.intarziate > 0 || rezumat.recuperate > 0
                // Verdictul poarta si pictograma si text: starea nu se da doar prin culoare.
                Banner(
                    text = verdict(rezumat),
                    ton = if (aProbleme) Ton.AVERTIZARE else Ton.SUCCES,
                    pictograma = if (aProbleme) Icons.Rounded.Warning else Icons.Rounded.Check,
                )
                if (aProbleme) {
                    ButonSecundar(
                        text = stringResource(R.string.configurare_titlu),
                        laApasare = laConfigurare,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                TitluSectiune("Ultimele 7 zile")
                CardMp {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Cifra("Declanșate", rezumat.declansate.toString())
                        Cifra("La timp", rezumat.laTimp.toString())
                        Cifra("Întârziate", rezumat.intarziate.toString())
                        Cifra("Recuperate de câinele de pază", rezumat.recuperate.toString())
                        Cifra(
                            "Întârzierea maximă",
                            rezumat.intarziereMaximaMs
                                ?.let { "${it / 60_000} min ${(it % 60_000) / 1000} s" }
                                ?: "—",
                        )
                    }
                }
            }

            if (stare.probe.isNotEmpty()) {
                TitluSectiune("Ultimele probe")
                CardMp {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        stare.probe.forEach { proba ->
                            Text(
                                text = "${momentul(proba.planificatLa, zona)} · întârziere " +
                                    "${(proba.intarziereMs ?: 0L) / 1000} s",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            TitluSectiune("Jurnal, ultimele 7 zile")

            // Ecranul pe care il citeste cineva care depaneaza. Cand e nevoie de el,
            // e nevoie de el intreg.
            CardMp {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    stare.evenimente.forEach { eveniment ->
                        Text(
                            text = buildString {
                                append(momentul(Instant.ofEpochMilli(eveniment.actualAt), zona))
                                append(" · ")
                                append(eveniment.tip.name.lowercase().replace('_', ' '))

                                // Intarzierea are sens doar la declansare. La armare, delta
                                // masoara cat de departe in viitor e alarma — informatie
                                // utila, dar nu o intarziere; afisata ca atare ar deruta.
                                if (eveniment.tip == TipEvenimentAlarma.DECLANSATA) {
                                    eveniment.deltaMs?.let { append(" · întârziere ").append(it / 1000).append(" s") }
                                } else {
                                    eveniment.plannedAt?.let {
                                        append(" · pentru ").append(momentul(Instant.ofEpochMilli(it), zona))
                                    }
                                }

                                append(" · ").append(eveniment.sursa)
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Cifra(eticheta: String, valoare: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(eticheta, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(valoare, style = MaterialTheme.typography.titleSmall)
    }
}

private fun momentul(instant: Instant, zona: ZoneId): String =
    FORMAT_MOMENT.format(instant.atZone(zona))

/**
 * Un verdict intr-o singura propozitie, nu o lista de cifre pe care utilizatorul
 * trebuie sa le interpreteze singur.
 */
private fun verdict(rezumat: RezumatSanatate): String = when {
    rezumat.declansate == 0 ->
        "Nu a sunat nicio alarmă în ultimele 7 zile. Nu neapărat un semn rău — poate nu au existat doze."

    rezumat.intarziate == 0 && rezumat.recuperate == 0 ->
        "Alarmele au sunat la timp în ultimele 7 zile."

    else -> {
        fun recuperate(n: Int) = if (n == 1) "una a fost recuperată" else "$n din ele au fost recuperate"
        val maxim = (rezumat.intarziereMaximaMs ?: 0L) / 60_000
        val alarme = cuNumar(rezumat.intarziate, "alarmă a sunat", "alarme au sunat")
        "În ultimele 7 zile, $alarme târziu (cel mult ${cuNumar(maxim.toInt(), "minut", "minute")}) " +
            "și ${recuperate(rezumat.recuperate)} de câinele de pază. " +
            "Verifică setările de pornire automată."
    }
}
