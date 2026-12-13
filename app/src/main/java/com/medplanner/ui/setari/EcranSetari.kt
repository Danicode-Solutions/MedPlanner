package com.medplanner.ui.setari

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.domain.model.Persoana
import com.medplanner.ui.comun.AntetEcran
import com.medplanner.ui.comun.BannerPermisiuni
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.ButonText
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.PastilaFiltru
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.comun.TitluSectiune
import com.medplanner.ui.comun.Ton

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
    sectiuneDonatii: @Composable () -> Unit,
    sectiuneSincronizare: @Composable () -> Unit,
    sectiuneAcestTelefon: @Composable () -> Unit,
    // Cerere de la linkul „Susține MedPlanner" din Azi: aduce cardul de donatii in
    // vizor, apoi anunta ca a terminat ca sa nu se repete la fiecare revenire.
    deruleazaLaDonatii: Boolean = false,
    laDerulareFacuta: () -> Unit = {},
) {
    // Titlul sectiunii ajunge sus, nu doar „in vizor": cu bringIntoView cardul
    // se oprea la marginea de jos, iar butoanele de pret, venite dupa raspunsul
    // Google Play, ramaneau sub ecran.
    val derulare = rememberScrollState()
    var yDonatii by remember { mutableIntStateOf(-1) }
    LaunchedEffect(deruleazaLaDonatii, yDonatii) {
        if (deruleazaLaDonatii && yDonatii >= 0) {
            // Cand omul trage de ecran in timpul animatiei, derularea e anulata, dar
            // efectul ramane activ: cererea se socoteste facuta, altfel ecranul ar
            // sari iar la card la urmatoarea vizita. Cand se schimba pozitia
            // sectiunii (sectiunile de sus se incarca pe rand), efectul insusi e
            // anulat si reluat cu noua pozitie: atunci cererea ramane.
            try {
                derulare.animateScrollTo(yDonatii)
                laDerulareFacuta()
            } catch (e: CancellationException) {
                if (isActive) laDerulareFacuta() else throw e
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AntetEcran(titlu = stringResource(R.string.nav_setari))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(derulare)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Avertismentul sta in capul ecranului, nu ingropat in lista: o
            // permisiune lipsa inseamna alarme care nu suna.
            if (permisiuniIncomplete) {
                BannerPermisiuni(laConfigurare = laConfigurare)
            }

            TitluSectiune("Alarme")
            CardMp {
                Text(
                    text = "Cât sună alarma înainte să tacă. După acest timp doza rămâne în așteptare.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    listOf(1, 2, 5, 10).forEach { minute ->
                        PastilaFiltru(
                            text = "$minute min",
                            selectata = durataSunare == minute,
                            laApasare = { laDurataSunare(minute) },
                        )
                    }
                }
                // Efectul alegerii, scris langa ea.
                Text(
                    text = "Acum: alarma sună $durataSunare min.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            TitluSectiune("Fiabilitate")
            CardMp {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!permisiuniIncomplete) {
                        ButonSecundar(
                            text = stringResource(R.string.configurare_titlu),
                            laApasare = laConfigurare,
                            pictograma = Icons.Rounded.Settings,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    ButonSecundar(
                        text = stringResource(R.string.sanatate_deschide),
                        laApasare = laSanatate,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ButonSecundar(
                        text = stringResource(R.string.autotest_porneste),
                        laApasare = laAutoTest,
                        pictograma = Icons.Rounded.Refresh,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            sectiuneAcestTelefon()

            sectiuneSincronizare()

            sectiuneBackup()

            if (arhivate.isNotEmpty()) {
                TitluSectiune("Persoane arhivate")
                CardMp {
                    arhivate.forEach { persoana ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(vertical = 4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                PastilaPersoana(persoana.initiala, persoana.culoare, persoana.nume)
                                Text(
                                    persoana.nume,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            ButonText(
                                text = "Reactivează",
                                laApasare = { laReactivare(persoana.id) },
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier.onGloballyPositioned {
                    yDonatii = it.positionInParent().y.roundToInt()
                },
            ) {
                sectiuneDonatii()
            }

            TitluSectiune("Despre")
            CardMp {
                Text("MedPlanner $versiune", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "MedPlanner nu oferă consiliere medicală și nu verifică interacțiuni între " +
                        "medicamente. Este un instrument de evidență și memorie.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
