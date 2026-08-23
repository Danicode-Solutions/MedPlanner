package com.medplanner.ui.sanatate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.alarm.RezumatSanatate
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.ui.comun.BaraCuInapoi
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BaraCuInapoi(titlu = stringResource(R.string.sanatate_titlu), laInapoi = laInapoi)

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
        val rezumat = stare.rezumat
        if (rezumat != null) {
            Text(verdict(rezumat), style = MaterialTheme.typography.bodyLarge)

            if (rezumat.intarziate > 0 || rezumat.recuperate > 0) {
                OutlinedButton(
                    onClick = laConfigurare,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.configurare_titlu))
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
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
            Text("Ultimele probe", style = MaterialTheme.typography.titleMedium)
            stare.probe.forEach { proba ->
                Text(
                    text = "${momentul(proba.planificatLa, zona)} · întârziere " +
                        "${(proba.intarziereMs ?: 0L) / 1000} s",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        HorizontalDivider()
        Text("Jurnal, ultimele 7 zile", style = MaterialTheme.typography.titleMedium)

        // Ecranul pe care il citeste cineva care depaneaza. Cand e nevoie de el,
        // e nevoie de el intreg.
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

@Composable
private fun Cifra(eticheta: String, valoare: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(eticheta, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(valoare, style = MaterialTheme.typography.bodyMedium)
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
        val maxim = (rezumat.intarziereMaximaMs ?: 0L) / 60_000
        "În ultimele 7 zile, ${rezumat.intarziate} alarme au sunat târziu (cel mult $maxim minute) " +
            "și ${rezumat.recuperate} au fost recuperate de câinele de pază. " +
            "Verifică setările de pornire automată."
    }
}
