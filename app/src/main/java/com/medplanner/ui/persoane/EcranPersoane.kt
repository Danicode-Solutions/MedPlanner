package com.medplanner.ui.persoane

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.medplanner.domain.prezentare.cuNumar
import com.medplanner.domain.prezentare.progresZilei
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.medplanner.ui.comun.AntetEcran
import com.medplanner.ui.comun.ButonText
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.Culori
import com.medplanner.ui.comun.Eticheta
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.comun.StareGoala
import com.medplanner.ui.comun.TitluSectiune
import com.medplanner.ui.comun.Ton

@Composable
fun EcranPersoane(
    persoane: List<PersoanaCuRezumat>,
    laApasare: (String) -> Unit,
    laAdaugare: (String, Int) -> Unit,
    laArhivare: (String) -> Unit,
    laReactivare: (String) -> Unit,
    deschideDialogulLaIntrare: Boolean = false,
    laDialogDeschis: () -> Unit = {},
) {
    var adaugaDeschis by remember { mutableStateOf(false) }

    // Venit din „Primii pasi" de pe Azi: dialogul „Persoana noua" se deschide
    // singur, ca omul sa nu mai caute butonul. Cererea se consuma o data.
    LaunchedEffect(deschideDialogulLaIntrare) {
        if (deschideDialogulLaIntrare) {
            adaugaDeschis = true
            laDialogDeschis()
        }
    }

    val active = persoane.filter { it.persoana.activa }
    val arhivate = persoane.filterNot { it.persoana.activa }

    Column(modifier = Modifier.fillMaxSize()) {
        AntetEcran(titlu = "Persoane")

        // Box, nu Scaffold: Scaffold-ul din activitate se ocupa deja de margini,
        // iar unul imbricat ar adauga inca o data spatiul barii de stare.
        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // Jos, loc pentru butonul plutitor, ca sa nu acopere ultimul card.
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (persoane.isEmpty()) {
                    item {
                        StareGoala(
                            titlu = "Nicio persoană încă.",
                            text = "Adaugă prima ca să poți introduce tratamente.",
                            pictograma = Icons.Rounded.Add,
                        )
                    }
                }

                items(active, key = { it.persoana.id }) { intrare ->
                    CardPersoana(intrare, laApasare) { laArhivare(intrare.persoana.id) }
                }

                if (arhivate.isNotEmpty()) {
                    item {
                        TitluSectiune("Arhivate")
                    }
                    items(arhivate, key = { it.persoana.id }) { intrare ->
                        CardPersoana(intrare, laApasare, arhivata = true) {
                            laReactivare(intrare.persoana.id)
                        }
                    }
                }
            }

            ExtendedFloatingActionButton(
                onClick = { adaugaDeschis = true },
                text = { Text("Adaugă persoană") },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .heightIn(min = 56.dp),
            )
        }
    }

    if (adaugaDeschis) {
        DialogAdaugaPersoana(
            culoriFolosite = persoane.map { it.persoana.culoare },
            laRenuntare = { adaugaDeschis = false },
            laConfirmare = { nume, culoare ->
                laAdaugare(nume, culoare)
                adaugaDeschis = false
            },
        )
    }
}

@Composable
private fun CardPersoana(
    intrare: PersoanaCuRezumat,
    laApasare: (String) -> Unit,
    arhivata: Boolean = false,
    laActiune: () -> Unit,
) {
    CardMp(
        modifier = Modifier.heightIn(min = 72.dp),
        laApasare = { laApasare(intrare.persoana.id) },
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PastilaPersoana(
                initiala = intrare.persoana.initiala,
                culoare = intrare.persoana.culoare,
                nume = intrare.persoana.nume,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(intrare.persoana.nume, style = MaterialTheme.typography.titleMedium)
                if (arhivata) {
                    Eticheta(text = "arhivată", ton = Ton.NEUTRU)
                } else {
                    Text(
                        text = rezumatDoze(intrare),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (intrare.restante > 0) {
                        Eticheta(
                            text = cuNumar(intrare.restante, "restanță", "restanțe"),
                            ton = Ton.AVERTIZARE,
                            pictograma = Icons.Rounded.Warning,
                        )
                    }
                }
                ButonText(
                    text = if (arhivata) "Reactivează" else "Arhivează",
                    laApasare = laActiune,
                )
            }
        }
    }
}

private fun rezumatDoze(intrare: PersoanaCuRezumat): String =
    if (intrare.dozeAzi == 0) {
        "Niciun tratament azi"
    } else {
        progresZilei(intrare.luateAzi, intrare.dozeAzi)
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogAdaugaPersoana(
    culoriFolosite: List<Int>,
    laRenuntare: () -> Unit,
    laConfirmare: (String, Int) -> Unit,
) {
    var nume by remember { mutableStateOf("") }
    var culoare by remember { mutableStateOf(Culori.urmatoarea(culoriFolosite)) }

    AlertDialog(
        onDismissRequest = laRenuntare,
        title = { Text("Persoană nouă") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = nume,
                    onValueChange = { nume = it },
                    label = { Text("Nume") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Culoarea ajută la recunoașterea persoanei în liste.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // FlowRow, nu Row: opt cercuri nu incap pe un rand la latimile
                // uzuale, iar un rand taiat ascunde jumatate din paleta.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Culori.PALETA.forEachIndexed { index, optiune ->
                        // Tinta de 48dp, cercul de 40dp in ea: minimul de
                        // atingere fara cercuri mai mari decat restul dialogului.
                        // Fiecare optiune are numele ei — „Culoare" de opt ori
                        // nu spune nimic cititorului de ecran.
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .selectable(
                                    selected = optiune == culoare,
                                    role = Role.RadioButton,
                                    onClick = { culoare = optiune },
                                )
                                .semantics {
                                    contentDescription = "Culoarea ${index + 1} din ${Culori.PALETA.size}"
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(optiune))
                                    .border(
                                        width = if (optiune == culoare) 3.dp else 0.dp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        shape = CircleShape,
                                    ),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { laConfirmare(nume, culoare) },
                enabled = nume.isNotBlank(),
            ) { Text("Adaugă") }
        },
        dismissButton = {
            TextButton(onClick = laRenuntare) { Text("Renunță") }
        },
    )
}
