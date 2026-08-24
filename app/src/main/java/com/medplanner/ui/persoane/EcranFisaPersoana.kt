package com.medplanner.ui.persoane

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.Tratament
import com.medplanner.domain.prezentare.caProcent
import com.medplanner.domain.prezentare.descrie
import com.medplanner.ui.comun.BaraCuInapoi
import com.medplanner.ui.comun.DialogData
import com.medplanner.ui.comun.MiniaturaPoza
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.comun.dataInCuvinte
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcranFisaPersoana(
    stare: StareFisa,
    laSalvare: (Persoana) -> Unit,
    laComutareActiv: (Tratament) -> Unit,
    laStergere: (String) -> Unit,
    laTratamentNou: () -> Unit,
    laEditareTratament: (String) -> Unit,
    laIstoric: () -> Unit,
    laInapoi: () -> Unit,
) {
    val persoana = stare.persoana ?: return
    val context = LocalContext.current

    var nume by remember(persoana.id) { mutableStateOf(persoana.nume) }
    var note by remember(persoana.id) { mutableStateOf(persoana.note) }
    var medic by remember(persoana.id) { mutableStateOf(persoana.medicNume.orEmpty()) }
    var telefon by remember(persoana.id) { mutableStateOf(persoana.medicTelefon.orEmpty()) }
    var dataNasterii by remember(persoana.id) { mutableStateOf(persoana.dataNasterii) }
    var proprietar by remember(persoana.id) { mutableStateOf(persoana.dispozitivProprietarId) }
    var escaladare by remember(persoana.id) { mutableStateOf(persoana.escaladareMinute) }
    var alegeData by remember { mutableStateOf(false) }
    var deSters by remember { mutableStateOf<Tratament?>(null) }

    // Salvare la iesire din camp, nu la fiecare tasta: fiecare scriere trece
    // prin repository si stampileaza modificatLa.
    fun salveaza() {
        laSalvare(
            persoana.copy(
                nume = nume.trim().ifBlank { persoana.nume },
                dataNasterii = dataNasterii,
                dispozitivProprietarId = proprietar,
                escaladareMinute = escaladare,
                note = note,
                medicNume = medic.trim().ifBlank { null },
                medicTelefon = telefon.trim().ifBlank { null },
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BaraCuInapoi(titlu = "Fișa persoanei", laInapoi = laInapoi)

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PastilaPersoana(persoana.initiala, persoana.culoare, persoana.nume, dimensiune = 48)
            Text(persoana.nume, style = MaterialTheme.typography.headlineMedium)
        }

        stare.aderenta?.let {
            Text(
                text = "Aderență în ultimele 30 de zile: ${caProcent(it)}%",
                style = MaterialTheme.typography.bodyLarge,
            )
        } ?: Text(
            text = "Aderență: încă nu există doze trecute.",
            style = MaterialTheme.typography.bodyLarge,
        )

        // Procentul de mai sus spune „cât"; istoricul spune „care" si „când".
        OutlinedButton(
            onClick = laIstoric,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.istoric_vezi)) }

        OutlinedTextField(
            value = nume,
            onValueChange = { nume = it },
            label = { Text("Nume") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        // Data nasterii e optionala; butonul spune ce face, iar dialogul are
        // „Sterge data" pentru cazul in care a fost completata din greseala.
        OutlinedButton(
            onClick = { alegeData = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(
                dataNasterii
                    ?.let { "Data nașterii: ${dataInCuvinte(it)}" }
                    ?: "Adaugă data nașterii"
            )
        }

        // Amandoua intrebarile au sens numai cu mai multe telefoane in
        // gospodarie. Pe un telefon singur ar fi doua randuri de zgomot intr-un
        // ecran folosit de cineva de 75 de ani.
        if (stare.dispozitive.size > 1) {
            Text(stringResource(R.string.fisa_proprietar), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = proprietar == null,
                    onClick = { proprietar = null },
                    label = { Text(stringResource(R.string.fisa_proprietar_oricare)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                stare.dispozitive.forEach { dispozitiv ->
                    FilterChip(
                        selected = proprietar == dispozitiv.id,
                        onClick = { proprietar = dispozitiv.id },
                        label = { Text(dispozitiv.nume) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            Text(stringResource(R.string.fisa_escaladare), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = escaladare == null,
                    onClick = { escaladare = null },
                    label = { Text(stringResource(R.string.fisa_escaladare_niciodata)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                listOf(15, 30, 60).forEach { minute ->
                    FilterChip(
                        selected = escaladare == minute,
                        onClick = { escaladare = minute },
                        label = { Text(stringResource(R.string.fisa_escaladare_minute, minute)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Alergii, diagnostic, observații") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = medic,
            onValueChange = { medic = it },
            label = { Text("Medic curant") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = telefon,
                onValueChange = { telefon = it },
                label = { Text("Telefon medic") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            if (telefon.isNotBlank()) {
                // ACTION_DIAL, nu ACTION_CALL: nu cerem permisiunea de telefonie
                // pentru a deschide tastatura de apelare.
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${telefon.trim()}"))
                            )
                        }
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text("Sună") }
            }
        }

        Button(
            onClick = ::salveaza,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) { Text("Salvează fișa") }

        HorizontalDivider()

        Text("Tratamente", style = MaterialTheme.typography.titleLarge)

        stare.active.forEach { intrare ->
            CardTratament(intrare, laComutareActiv, laEditareTratament) { deSters = intrare.tratament }
        }

        if (stare.oprite.isNotEmpty()) {
            Text("Oprite", style = MaterialTheme.typography.titleMedium)
            stare.oprite.forEach { intrare ->
                CardTratament(intrare, laComutareActiv, laEditareTratament) { deSters = intrare.tratament }
            }
        }

        if (stare.active.isEmpty() && stare.oprite.isEmpty()) {
            Text("Niciun tratament încă.", style = MaterialTheme.typography.bodyLarge)
        }

        OutlinedButton(
            onClick = laTratamentNou,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) { Text("Adaugă tratament") }
        }
    }

    if (alegeData) {
        DialogData(
            initiala = dataNasterii ?: LocalDate.of(1960, 1, 1),
            laRenuntare = { alegeData = false },
            laAlegere = {
                dataNasterii = it
                alegeData = false
            },
            laStergere = {
                dataNasterii = null
                alegeData = false
            },
        )
    }

    deSters?.let { tratament ->
        AlertDialog(
            onDismissRequest = { deSters = null },
            title = { Text("Ștergi „${tratament.denumire}”?") },
            text = { Text("Tratamentul și dozele lui viitoare dispar. Acțiunea nu se poate anula.") },
            confirmButton = {
                TextButton(onClick = {
                    laStergere(tratament.id)
                    deSters = null
                }) { Text("Șterge") }
            },
            dismissButton = {
                TextButton(onClick = { deSters = null }) { Text("Renunță") }
            },
        )
    }
}

@Composable
private fun CardTratament(
    intrare: TratamentInFisa,
    laComutareActiv: (Tratament) -> Unit,
    laEditare: (String) -> Unit,
    laCerereStergere: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Miniatura, inaintea denumirii: utilitatea reala e
                // identificarea cutiei corecte dintre mai multe asemanatoare.
                MiniaturaPoza(cale = intrare.tratament.pozaCale, descriere = intrare.tratament.denumire)
                Text(
                    text = intrare.tratament.denumire,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = intrare.tratament.activ,
                    onCheckedChange = { laComutareActiv(intrare.tratament) },
                )
            }
            Text(descrie(intrare.tratament), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { laEditare(intrare.tratament.id) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Modifică") }

                // Un tratament cu istoric se poate doar opri: stergerea i-ar
                // ascunde si dozele confirmate din evidenta.
                if (intrare.poateFiSters) {
                    TextButton(
                        onClick = laCerereStergere,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Șterge") }
                }
            }
        }
    }
}
