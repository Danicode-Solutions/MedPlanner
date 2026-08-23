package com.medplanner.ui.persoane

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.medplanner.ui.comun.Culori
import com.medplanner.ui.comun.PastilaPersoana

@Composable
fun EcranPersoane(
    persoane: List<PersoanaCuRezumat>,
    laApasare: (String) -> Unit,
    laAdaugare: (String, Int) -> Unit,
    laArhivare: (String) -> Unit,
    laReactivare: (String) -> Unit,
) {
    var adaugaDeschis by remember { mutableStateOf(false) }

    val active = persoane.filter { it.persoana.activa }
    val arhivate = persoane.filterNot { it.persoana.activa }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adaugaDeschis = true },
                text = { Text("Adaugă persoană") },
                icon = { Text("+") },
                modifier = Modifier.heightIn(min = 56.dp),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (persoane.isEmpty()) {
                item {
                    Text(
                        text = "Nicio persoană încă. Adaugă prima ca să poți introduce tratamente.",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 32.dp),
                    )
                }
            }

            items(active, key = { it.persoana.id }) { intrare ->
                CardPersoana(intrare, laApasare) { laArhivare(intrare.persoana.id) }
            }

            if (arhivate.isNotEmpty()) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Text("Arhivate", style = MaterialTheme.typography.titleMedium)
                }
                items(arhivate, key = { it.persoana.id }) { intrare ->
                    CardPersoana(intrare, laApasare, arhivata = true) {
                        laReactivare(intrare.persoana.id)
                    }
                }
            }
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp),
        onClick = { laApasare(intrare.persoana.id) },
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PastilaPersoana(
                initiala = intrare.persoana.initiala,
                culoare = intrare.persoana.culoare,
                nume = intrare.persoana.nume,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(intrare.persoana.nume, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (arhivata) "arhivată" else rezumat(intrare),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            TextButton(onClick = laActiune, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (arhivata) "Reactivează" else "Arhivează")
            }
        }
    }
}

private fun rezumat(intrare: PersoanaCuRezumat): String = buildString {
    if (intrare.dozeAzi == 0) {
        append("Niciun tratament azi")
    } else {
        append("${intrare.luateAzi} din ${intrare.dozeAzi} luate azi")
    }
    if (intrare.restante > 0) {
        append(" · ")
        append(if (intrare.restante == 1) "1 restanță" else "${intrare.restante} restanțe")
    }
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
                // FlowRow, nu Row: opt cercuri nu incap pe un rand la latimile
                // uzuale, iar un rand taiat ascunde jumatate din paleta.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Culori.PALETA.forEach { optiune ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(optiune))
                                .border(
                                    width = if (optiune == culoare) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape,
                                )
                                .clickable { culoare = optiune }
                                .semantics {
                                    contentDescription =
                                        if (optiune == culoare) "Culoare selectată" else "Culoare"
                                },
                        )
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
