package com.medplanner.ui.setari

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.domain.model.Persoana
import com.medplanner.ui.comun.PastilaPersoana

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcranSetari(
    permisiuniIncomplete: Boolean,
    durataSunare: Int,
    arhivate: List<Persoana>,
    versiune: String,
    laDurataSunare: (Int) -> Unit,
    laConfigurare: () -> Unit,
    laSanatate: () -> Unit,
    laAutoTest: () -> Unit,
    laReactivare: (String) -> Unit,
    // Sectiunea intra ca lambda, nu desfacuta in parametri: asa `EcranSetari`
    // ramane fara dependente de `Uri` sau de lansatoare de activitati.
    sectiuneBackup: @Composable () -> Unit,
    sectiuneSincronizare: @Composable () -> Unit,
    sectiuneAcestTelefon: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.nav_setari), style = MaterialTheme.typography.headlineMedium)

        // Avertismentul sta in capul ecranului, nu ingropat in lista: o
        // permisiune lipsa inseamna alarme care nu suna.
        if (permisiuniIncomplete) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "! " + stringResource(R.string.setari_avertisment_permisiuni),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    FilledTonalButton(
                        onClick = laConfigurare,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.configurare_titlu)) }
                }
            }
        }

        Text("Alarme", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "Cât sună alarma înainte să tacă. După acest timp doza rămâne în așteptare.",
            style = MaterialTheme.typography.bodyMedium,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 5, 10).forEach { minute ->
                FilterChip(
                    selected = durataSunare == minute,
                    onClick = { laDurataSunare(minute) },
                    label = { Text("$minute min") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }

        HorizontalDivider()

        Text("Fiabilitate", style = MaterialTheme.typography.titleLarge)
        if (!permisiuniIncomplete) {
            OutlinedButton(
                onClick = laConfigurare,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.configurare_titlu)) }
        }
        OutlinedButton(
            onClick = laSanatate,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.sanatate_deschide)) }
        OutlinedButton(
            onClick = laAutoTest,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.autotest_porneste)) }

        HorizontalDivider()
        sectiuneAcestTelefon()

        HorizontalDivider()
        sectiuneSincronizare()

        HorizontalDivider()
        sectiuneBackup()

        if (arhivate.isNotEmpty()) {
            HorizontalDivider()
            Text("Persoane arhivate", style = MaterialTheme.typography.titleLarge)
            arhivate.forEach { persoana ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PastilaPersoana(persoana.initiala, persoana.culoare, persoana.nume)
                    Text(persoana.nume, modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { laReactivare(persoana.id) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Reactivează") }
                }
            }
        }

        HorizontalDivider()

        Text("Despre", style = MaterialTheme.typography.titleLarge)
        Text("MedPlanner $versiune", style = MaterialTheme.typography.bodyMedium)
        Text(
            text = "MedPlanner nu oferă consiliere medicală și nu verifică interacțiuni între " +
                "medicamente. Este un instrument de evidență și memorie.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
