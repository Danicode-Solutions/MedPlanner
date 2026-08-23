package com.medplanner.ui.alarma

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import com.medplanner.alarm.ContinutAlarma

/**
 * Ecranul care apare peste ecranul blocat.
 *
 * Butoanele au minim 56dp, peste minimul de accesibilitate de 48dp: se apasa pe
 * intuneric, de cineva pe jumatate treaz. Textul foloseste stiluri mari si
 * lasa continutul sa curga vertical, ca sa nu se rupa la scala de font 200%.
 */
@Composable
fun EcranAlarma(
    continut: ContinutAlarma,
    amanari: List<Int>,
    laAmLuatTot: () -> Unit,
    laAmanare: (Int) -> Unit,
    laSarPeste: () -> Unit,
    laConfirmareIndividuala: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(continut.titlu, style = MaterialTheme.typography.headlineLarge)

        continut.randuri.forEachIndexed { index, rand ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .padding(16.dp)
                        .heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = rand,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (continut.dozaIds.size > 1) {
                        TextButton(
                            onClick = { laConfirmareIndividuala(continut.dozaIds[index]) },
                            modifier = Modifier.heightIn(min = 56.dp),
                        ) {
                            Text(stringResource(R.string.alarma_am_luat))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.heightIn(min = 24.dp))

        Button(
            onClick = laAmLuatTot,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp),
        ) {
            Text(
                text = stringResource(
                    if (continut.dozaIds.size > 1) R.string.alarma_am_luat_tot else R.string.alarma_am_luat
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            amanari.forEach { minute ->
                OutlinedButton(
                    onClick = { laAmanare(minute) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.alarma_amana, minute))
                }
            }
        }

        TextButton(
            onClick = laSarPeste,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.alarma_sar_peste))
        }
    }
}
