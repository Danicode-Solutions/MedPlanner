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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.Tratament
import com.medplanner.domain.prezentare.caProcent
import com.medplanner.domain.prezentare.descrie
import com.medplanner.domain.prezentare.liniaDeStoc
import com.medplanner.ui.comun.BaraCuInapoi
import com.medplanner.ui.comun.ButonPrincipal
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.ButonText
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.DialogData
import com.medplanner.ui.comun.Eticheta
import com.medplanner.ui.comun.MiniaturaPoza
import com.medplanner.ui.comun.PastilaFiltru
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.comun.TitluSectiune
import com.medplanner.ui.comun.Ton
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

    Column(modifier = Modifier.fillMaxSize()) {
        BaraCuInapoi(titlu = "Fișa persoanei", laInapoi = laInapoi)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CardMp {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PastilaPersoana(persoana.initiala, persoana.culoare, persoana.nume, dimensiune = 48)
                    Text(
                        persoana.nume,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                }

                Text(
                    text = stare.aderenta?.let { "Aderență în ultimele 30 de zile: ${caProcent(it)}%" }
                        ?: "Aderență: încă nu există doze trecute.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                )

                // Procentul de mai sus spune „cât"; istoricul spune „care" si „când".
                ButonSecundar(
                    text = stringResource(R.string.istoric_vezi),
                    laApasare = laIstoric,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            TitluSectiune("Date personale")
            CardMp {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nume,
                        onValueChange = { nume = it },
                        label = { Text("Nume") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Data nasterii e optionala; butonul spune ce face, iar sub el
                    // „Sterge data nasterii" pentru cazul in care a fost completata din greseala.
                    Text(
                        text = "Data nașterii e opțională.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ButonSecundar(
                        text = dataNasterii
                            ?.let { "Data nașterii: ${dataInCuvinte(it)}" }
                            ?: "Adaugă data nașterii",
                        laApasare = { alegeData = true },
                        pictograma = Icons.Rounded.DateRange,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Stergerea nu mai sta ascunsa doar in dialogul de data.
                    if (dataNasterii != null) {
                        ButonText(
                            text = "Șterge data nașterii",
                            laApasare = { dataNasterii = null },
                            pictograma = Icons.Rounded.Delete,
                            ton = Ton.EROARE,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Alergii, diagnostic, observații") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Amandoua intrebarile au sens numai cu mai multe telefoane in
            // gospodarie. Pe un telefon singur ar fi doua randuri de zgomot intr-un
            // ecran folosit de cineva de 75 de ani.
            if (stare.dispozitive.size > 1) {
                TitluSectiune("Alarme")
                CardMp {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.fisa_proprietar),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PastilaFiltru(
                                text = stringResource(R.string.fisa_proprietar_oricare),
                                selectata = proprietar == null,
                                laApasare = { proprietar = null },
                            )
                            stare.dispozitive.forEach { dispozitiv ->
                                PastilaFiltru(
                                    text = dispozitiv.nume,
                                    selectata = proprietar == dispozitiv.id,
                                    laApasare = { proprietar = dispozitiv.id },
                                )
                            }
                        }
                        // Efectul alegerii, scris langa ea.
                        val numeProprietar = stare.dispozitive.firstOrNull { it.id == proprietar }?.nume
                        // „După salvare": alegerea se aplică abia la „Salvează fișa".
                        // Telefonul ales poate lipsi din lista (scos din gospodarie):
                        // rutarea suna atunci doar pe el, deci pe niciun telefon.
                        Text(
                            text = when {
                                proprietar == null ->
                                    "După salvare, alarmele sună pe toate telefoanele din gospodărie."
                                numeProprietar == null ->
                                    "Telefonul ales nu mai face parte din gospodărie, deci alarmele nu " +
                                        "sună pe niciun telefon. Alege un telefon din listă și salvează fișa."
                                else -> "După salvare, alarmele sună doar pe $numeProprietar."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Text(
                            stringResource(R.string.fisa_escaladare),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PastilaFiltru(
                                text = stringResource(R.string.fisa_escaladare_niciodata),
                                selectata = escaladare == null,
                                laApasare = { escaladare = null },
                            )
                            listOf(15, 30, 60).forEach { minute ->
                                PastilaFiltru(
                                    text = stringResource(R.string.fisa_escaladare_minute, minute),
                                    selectata = escaladare == minute,
                                    laApasare = { escaladare = minute },
                                )
                            }
                        }
                        Text(
                            text = escaladare?.let {
                                "După salvare, dacă doza nu e confirmată în $it min, îngrijitorul primește o alertă."
                            } ?: "După salvare, îngrijitorul nu primește nicio alertă dacă doza nu e confirmată.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            TitluSectiune("Medic")
            CardMp {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = medic,
                        onValueChange = { medic = it },
                        label = { Text("Medic curant") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = telefon,
                        onValueChange = { telefon = it },
                        label = { Text("Telefon medic") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (telefon.isNotBlank()) {
                        // ACTION_DIAL, nu ACTION_CALL: nu cerem permisiunea de telefonie
                        // pentru a deschide tastatura de apelare.
                        ButonSecundar(
                            text = "Sună",
                            laApasare = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${telefon.trim()}"))
                                    )
                                }
                            },
                            pictograma = Icons.Rounded.Phone,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            ButonPrincipal(
                text = "Salvează fișa",
                laApasare = ::salveaza,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )

            TitluSectiune("Tratamente")

            stare.active.forEach { intrare ->
                CardTratament(intrare, laComutareActiv, laEditareTratament) { deSters = intrare.tratament }
            }

            if (stare.oprite.isNotEmpty()) {
                TitluSectiune("Oprite")
                stare.oprite.forEach { intrare ->
                    CardTratament(intrare, laComutareActiv, laEditareTratament) { deSters = intrare.tratament }
                }
            }

            if (stare.active.isEmpty() && stare.oprite.isEmpty()) {
                Text(
                    "Niciun tratament încă.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            ButonSecundar(
                text = "Adaugă tratament",
                laApasare = laTratamentNou,
                pictograma = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
            )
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
            // „Șterge data" doar cand exista o data; la prima alegere, „Renunță".
            laStergere = if (dataNasterii != null) {
                {
                    dataNasterii = null
                    alegeData = false
                }
            } else {
                null
            },
        )
    }

    deSters?.let { tratament ->
        AlertDialog(
            onDismissRequest = { deSters = null },
            title = { Text("Ștergi „${tratament.denumire}”?") },
            text = { Text("Tratamentul și dozele lui viitoare dispar. Acțiunea nu se poate anula.") },
            confirmButton = {
                ButonText(
                    text = "Șterge",
                    laApasare = {
                        laStergere(tratament.id)
                        deSters = null
                    },
                    ton = Ton.EROARE,
                )
            },
            dismissButton = {
                ButonText(text = "Renunță", laApasare = { deSters = null })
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
    CardMp {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                // Cititorul de ecran trebuie sa stie CE porneste comutatorul,
                // nu doar ca e pornit.
                val numeComutator = "${intrare.tratament.denumire}, tratament activ"
                Switch(
                    checked = intrare.tratament.activ,
                    onCheckedChange = { laComutareActiv(intrare.tratament) },
                    modifier = Modifier.semantics { contentDescription = numeComutator },
                )
            }
            Text(descrie(intrare.tratament), style = MaterialTheme.typography.bodyMedium)
            // Stocul se vede aici, nu doar adanc in Modifica: cine are putine
            // pastile vrea sa afle cat mai ajung fara sa deschida un asistent.
            liniaDeStoc(intrare.tratament)?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Starea se spune si in cuvinte, nu doar prin pozitia comutatorului.
            if (intrare.tratament.activ) {
                Eticheta(text = "Activ", ton = Ton.SUCCES, pictograma = Icons.Rounded.Check)
            } else {
                Eticheta(text = "Oprit", ton = Ton.NEUTRU)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ButonText(
                    text = "Modifică",
                    laApasare = { laEditare(intrare.tratament.id) },
                    pictograma = Icons.Rounded.Edit,
                    modifier = Modifier.weight(1f),
                )

                // Un tratament cu istoric se poate doar opri: stergerea i-ar
                // ascunde si dozele confirmate din evidenta.
                if (intrare.poateFiSters) {
                    ButonText(
                        text = "Șterge",
                        laApasare = laCerereStergere,
                        pictograma = Icons.Rounded.Delete,
                        ton = Ton.EROARE,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
