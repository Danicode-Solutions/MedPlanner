package com.medplanner.ui.istoric

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.prezentare.caProcent
import com.medplanner.ui.comun.BaraCuInapoi
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.comun.oraScurta
import com.medplanner.ui.comun.ziRelativa
import java.time.LocalDate

/**
 * Sub acest prag, o abatere nu se numeste intarziere. Zece minute intr-un
 * istoric sanatos, scrise ca „intarziere", fac ecranul sa para plin de abateri
 * si il invata pe utilizator sa nu se mai uite la el.
 */
private const val PRAG_INTARZIERE_MINUTE = 15L

/** Starea are semn si text, nu doar culoare — regula din spec, sectiunea 8.7. */
internal fun textStare(rand: RandIstoric): String {
    val ora = rand.confirmatLaOra
    val intarziere = rand.intarziereMinute ?: 0L

    return when {
        rand.stare == StareDoza.LUATA && ora != null && intarziere >= PRAG_INTARZIERE_MINUTE ->
            "✓ Luat la ${oraScurta(ora)}, cu $intarziere min întârziere"
        rand.stare == StareDoza.LUATA && ora != null -> "✓ Luat la ${oraScurta(ora)}"
        rand.stare == StareDoza.LUATA -> "✓ Luat"
        rand.stare == StareDoza.SARITA -> "✗ Sărit"
        rand.trecuta -> "● Restanță"
        else -> "● În așteptare"
    }
}

/**
 * Propozitii, nu un tabel de cifre. Cea de-a treia e singura actionabila: un
 * medicament ratat sistematic arata o ora prost aleasa, nu lipsa de disciplina.
 */
internal fun textStatistici(statistici: StatisticiIstoric): List<String> {
    // „Nu există doze" ar contrazice lista de dedesubt, care poate avea doze de
    // azi neajunse încă la rând. Statisticile privesc doar ce a trecut.
    if (statistici.trecute == 0) return listOf("Încă nu există doze trecute în intervalul ales.")

    val linii = mutableListOf<String>()

    statistici.aderenta?.let {
        linii += "Aderență: ${caProcent(it)}% — ${statistici.luate} luate din ${statistici.trecute}"
    }
    statistici.intarziereMedieMinute?.let { linii += "Întârziere medie: $it min" }
    statistici.celMaiRatat?.let { linii += "Cel mai des ratat: $it" }

    return linii
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcranIstoric(
    stare: StareIstoric,
    azi: LocalDate,
    laPersoana: (String?) -> Unit,
    laInterval: (Int) -> Unit,
    laInapoi: (() -> Unit)? = null,
    laRaport: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Cu bara, cand ecranul e deschis dintr-o fisa; fara, cand e fila din
        // bara de jos si nu exista un „inapoi".
        if (laInapoi != null) {
            BaraCuInapoi(titlu = stringResource(R.string.nav_istoric), laInapoi = laInapoi)
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (laInapoi == null) {
                Text(
                    text = stringResource(R.string.nav_istoric),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            if (stare.persoane.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = stare.persoanaFiltrata == null,
                        onClick = { laPersoana(null) },
                        label = { Text(stringResource(R.string.istoric_toate_persoanele)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    stare.persoane.forEach { persoana ->
                        FilterChip(
                            selected = stare.persoanaFiltrata == persoana.id,
                            onClick = { laPersoana(persoana.id) },
                            label = { Text(persoana.nume) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                INTERVALE.forEach { zile ->
                    FilterChip(
                        selected = stare.zileInapoi == zile,
                        onClick = { laInterval(zile) },
                        label = { Text(stringResource(R.string.istoric_interval, zile)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    textStatistici(stare.statistici).forEach {
                        Text(it, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            if (laRaport != null) {
                // `persoanaPentruRaport`, nu `persoanaFiltrata`: cu o singura
                // persoana in gospodarie filtrul nici nu se deseneaza, deci
                // nimeni n-ar putea alege, iar mesajul de mai jos ar cere ceva
                // imposibil.
                if (stare.persoanaPentruRaport != null) {
                    Button(onClick = laRaport, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.raport_buton))
                    }
                } else {
                    // Un raport „pentru toata lumea" n-are sens la medic — fiecare
                    // pacient are propria hartie. De-asta lipsa persoanei nu ascunde
                    // butonul in tacere, ci spune ce lipseste.
                    Text(
                        text = stringResource(R.string.raport_alege_persoana),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (stare.zile.isEmpty()) {
                Text(
                    text = stringResource(R.string.istoric_gol),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            stare.zile.forEach { (zi, randuri) ->
                HorizontalDivider()
                Text(ziRelativa(zi, azi), style = MaterialTheme.typography.titleMedium)
                randuri.forEach { Rand(it) }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Rand(rand: RandIstoric) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PastilaPersoana(rand.initiala, rand.culoare, rand.numePersoana)
        Column(modifier = Modifier.weight(1f)) {
            Text(rand.denumire, style = MaterialTheme.typography.bodyLarge)
            Text(rand.dozaText, style = MaterialTheme.typography.bodyMedium)
            Text(textStare(rand), style = MaterialTheme.typography.bodyMedium)
        }
        Text(oraScurta(rand.ora), style = MaterialTheme.typography.titleMedium)
    }
}
