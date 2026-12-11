package com.medplanner.ui.configurare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.ui.comun.BaraCuInapoi
import com.medplanner.ui.comun.Banner
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.Eticheta
import com.medplanner.ui.comun.Ton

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
    Column(modifier = Modifier.fillMaxSize()) {
        BaraCuInapoi(titlu = stringResource(R.string.configurare_titlu), laInapoi = laInapoi)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.configurare_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )

            pasi.forEach { pas ->
                CardMp {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Starea are si text, nu doar culoare — regula de
                        // accesibilitate din spec sectiunea 8.7.
                        when (pas.gata) {
                            true -> Eticheta(
                                text = stringResource(R.string.configurare_gata),
                                ton = Ton.SUCCES,
                                pictograma = Icons.Rounded.Check,
                            )
                            false -> Eticheta(
                                text = "De făcut",
                                ton = Ton.AVERTIZARE,
                                pictograma = Icons.Rounded.Warning,
                            )
                            null -> Eticheta(
                                text = "Nu se poate verifica",
                                ton = Ton.NEUTRU,
                                pictograma = Icons.Rounded.Info,
                            )
                        }
                        Text(pas.titlu, style = MaterialTheme.typography.titleMedium)
                        Text(
                            pas.explicatie,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (pas.gata != true || pas.butonMereu) {
                            ButonSecundar(
                                text = stringResource(
                                    if (pas.gata == null || pas.butonMereu) {
                                        R.string.configurare_verifica
                                    } else {
                                        R.string.configurare_deschide
                                    }
                                ),
                                laApasare = pas.actiune,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            CardMp {
                Text(instructiuniAutostart, style = MaterialTheme.typography.bodyMedium)
            }

            CardMp {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.autotest_titlu),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.autotest_explicatie),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (autoTestPornit) {
                        Banner(
                            text = stringResource(R.string.autotest_pornit),
                            ton = Ton.SUCCES,
                            pictograma = Icons.Rounded.Check,
                        )
                    }
                    ButonSecundar(
                        text = stringResource(R.string.autotest_porneste),
                        laApasare = laAutoTest,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            ButonSecundar(
                text = stringResource(R.string.sanatate_deschide),
                laApasare = laSanatate,
                pictograma = Icons.Rounded.Info,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
