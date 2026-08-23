package com.medplanner.ui.setari

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R

/**
 * Versiune minima. Task 11 adauga durata sunarii, persoanele arhivate si
 * sectiunea „Despre".
 *
 * Avertismentul de permisiuni sta in capul ecranului, nu ingropat in lista:
 * o permisiune lipsa inseamna alarme care nu suna.
 */
@Composable
fun EcranSetari(
    permisiuniIncomplete: Boolean,
    laConfigurare: () -> Unit,
    laSanatate: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.nav_setari), style = MaterialTheme.typography.headlineMedium)

        if (permisiuniIncomplete) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.setari_avertisment_permisiuni),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    FilledTonalButton(
                        onClick = laConfigurare,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.configurare_titlu))
                    }
                }
            }
        } else {
            OutlinedButton(
                onClick = laConfigurare,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.configurare_titlu))
            }
        }

        OutlinedButton(
            onClick = laSanatate,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.sanatate_deschide))
        }
    }
}
