package com.medplanner.ui.azi

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.domain.model.StareDoza
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.comun.oraScurta
import java.time.LocalTime

@Composable
fun EcranAzi(
    stare: StareAzi,
    oraCurenta: LocalTime,
    laApasareDoza: (DozaCuContext) -> Unit,
    laFiltrare: (String?) -> Unit,
    laMarcheazaToate: () -> Unit,
    laAmLuatAcum: (String) -> Unit = {},
) {
    var ceremonieMarcare by remember { mutableStateOf(false) }

    if (ceremonieMarcare) {
        AlertDialog(
            onDismissRequest = { ceremonieMarcare = false },
            title = { Text("Marchezi ${stare.restante.size} doze ca sărite?") },
            text = { Text("Acțiunea nu se poate anula.") },
            confirmButton = {
                TextButton(onClick = {
                    ceremonieMarcare = false
                    laMarcheazaToate()
                }) { Text("Confirmă") }
            },
            dismissButton = {
                TextButton(onClick = { ceremonieMarcare = false }) { Text("Renunță") }
            },
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (stare.restante.isNotEmpty()) {
            item {
                Text(
                    text = etichetaRestante(stare.restante.size),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            items(stare.restante, key = { it.doza.id }) { doza ->
                RandDoza(doza, laApasareDoza)
            }
            item {
                TextButton(
                    onClick = { ceremonieMarcare = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Marchează toate ca sărite")
                }
            }
            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }
        }

        if (stare.persoane.size > 1) {
            item { RandFiltre(stare, laFiltrare) }
        }

        stare.aziDupaOra.forEach { (ora, doze) ->
            item(key = "ora-$ora") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(oraScurta(ora), style = MaterialTheme.typography.titleMedium)
                    if (ora <= oraCurenta) {
                        Text(
                            text = "  ·  trecut",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            items(doze, key = { it.doza.id }) { doza ->
                RandDoza(doza, laApasareDoza)
            }
        }

        if (stare.laNevoie.isNotEmpty()) {
            item {
                Text(
                    text = "La nevoie",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 20.dp),
                )
            }
            items(stare.laNevoie, key = { it.tratament.id }) { intrare ->
                CardLaNevoie(intrare) { laAmLuatAcum(intrare.tratament.id) }
            }
        }

        if (stare.aziDupaOra.isEmpty() && stare.restante.isEmpty() && stare.laNevoie.isEmpty()) {
            item {
                Text(
                    text = "Nimic de luat azi.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 32.dp),
                )
            }
        }
    }
}

@Composable
private fun RandFiltre(stare: StareAzi, laFiltrare: (String?) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = stare.persoanaFiltrata == null,
            onClick = { laFiltrare(null) },
            label = { Text("Toți") },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        stare.persoane.forEach { persoana ->
            FilterChip(
                selected = stare.persoanaFiltrata == persoana.id,
                onClick = { laFiltrare(persoana.id) },
                label = { Text(persoana.nume) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun RandDoza(doza: DozaCuContext, laApasare: (DozaCuContext) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp),
        onClick = { laApasare(doza) },
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PastilaPersoana(doza.initiala, doza.culoare, doza.numePersoana)

            Column(modifier = Modifier.weight(1f)) {
                Text(doza.denumire, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = buildString {
                        append(doza.dozaText)
                        etichetaMasa(doza)?.let { append(" · ").append(it) }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            // Starea are pictograma SI text — niciodata doar culoare.
            Text(
                text = etichetaStare(doza.doza.stare, doza.doza.amanatPanaLa != null),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

private fun etichetaRestante(numar: Int): String =
    if (numar == 1) "1 restanță" else "$numar restanțe"

private fun etichetaStare(stare: StareDoza, amanata: Boolean): String = when {
    stare == StareDoza.LUATA -> "✓ Luată"
    stare == StareDoza.SARITA -> "⊘ Sărită"
    amanata -> "◷ Amânată"
    else -> "● În așteptare"
}

private fun etichetaMasa(doza: DozaCuContext): String? = when (doza.relatieMasa) {
    com.medplanner.domain.model.RelatieMasa.INDIFERENT -> null
    com.medplanner.domain.model.RelatieMasa.INAINTE_MASA -> "Înainte de masă"
    com.medplanner.domain.model.RelatieMasa.IN_TIMPUL_MESEI -> "În timpul mesei"
    com.medplanner.domain.model.RelatieMasa.DUPA_MASA -> "După masă"
    com.medplanner.domain.model.RelatieMasa.PE_STOMACUL_GOL -> "Pe stomacul gol"
}
