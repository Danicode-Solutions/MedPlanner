package com.medplanner.ui.configurare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.ui.comun.BaraCuInapoi

/**
 * Un pas de configurare.
 *
 * [gata] este `null` cand starea nu poate fi citita — cazul autostart-ului.
 * A inventa `false` acolo ar face utilizatorul sa creada ca aplicatia stie ceva
 * ce nu stie.
 *
 * [butonMereu] tine butonul la vedere chiar si cand pasul pare gata, pentru
 * pasii unde starea citita nu e de incredere. Vezi pasul „ecran plin".
 */
data class PasConfigurare(
    val titlu: String,
    val explicatie: String,
    val gata: Boolean?,
    val actiune: () -> Unit,
    val butonMereu: Boolean = false,
)

@Composable
fun EcranConfigurare(
    pasi: List<PasConfigurare>,
    instructiuniAutostart: String,
    autoTestPornit: Boolean,
    laAutoTest: () -> Unit,
    laSanatate: () -> Unit,
    laInapoi: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BaraCuInapoi(titlu = stringResource(R.string.configurare_titlu), laInapoi = laInapoi)

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
        Text(stringResource(R.string.configurare_intro), style = MaterialTheme.typography.bodyLarge)

        pasi.forEach { pas ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Starea are si semn text, nu doar culoare — regula de
                        // accesibilitate din spec sectiunea 8.7.
                        Text(
                            text = when (pas.gata) {
                                true -> "✓"
                                false -> "!"
                                null -> "?"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.widthIn(min = 32.dp),
                        )
                        Text(
                            text = pas.titlu,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(pas.explicatie, style = MaterialTheme.typography.bodyMedium)

                    if (pas.gata != true || pas.butonMereu) {
                        OutlinedButton(
                            onClick = pas.actiune,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                stringResource(
                                    if (pas.gata == null || pas.butonMereu) {
                                        R.string.configurare_verifica
                                    } else {
                                        R.string.configurare_deschide
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }

        Text(instructiuniAutostart, style = MaterialTheme.typography.bodyMedium)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.autotest_titlu), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.autotest_explicatie), style = MaterialTheme.typography.bodyMedium)
                if (autoTestPornit) {
                    Text(
                        text = stringResource(R.string.autotest_pornit),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                FilledTonalButton(
                    onClick = laAutoTest,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.autotest_porneste))
                }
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
}
