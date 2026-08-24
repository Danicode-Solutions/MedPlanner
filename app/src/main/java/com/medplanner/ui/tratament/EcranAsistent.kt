package com.medplanner.ui.tratament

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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.domain.model.FormaMedicament
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.prezentare.descrie
import com.medplanner.ui.comun.AlegePoza
import com.medplanner.ui.comun.BaraCuInapoi
import com.medplanner.ui.comun.DialogData
import com.medplanner.ui.comun.dataInCuvinte
import com.medplanner.ui.comun.oraScurta
import java.time.DayOfWeek
import java.time.LocalTime

@Composable
fun EcranAsistent(
    stare: StareAsistent,
    persoane: List<Persoana>,
    probleme: List<ProblemaValidare>,
    areIstoric: Boolean,
    previzualizare: () -> List<com.medplanner.domain.dozare.OcurentaPlanificata>,
    laActualizare: ((StareAsistent) -> StareAsistent) -> Unit,
    laPas: (PasAsistent) -> Unit,
    laInainte: () -> Unit,
    laInapoi: () -> Unit,
    laSalvare: () -> Unit,
    laPozaNoua: (android.net.Uri) -> Unit = {},
    laStergerePoza: () -> Unit = {},
    eroarePoza: String? = null,
    laEroarePozaVazuta: () -> Unit = {},
    laInchidere: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BaraCuInapoi(
            titlu = if (stare.idExistent != null) "Modifică tratamentul" else "Tratament nou",
            laInapoi = laInchidere,
        )

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
        LinearProgressIndicator(
            progress = { (stare.pasCurent.ordinal + 1) / PasAsistent.entries.size.toFloat() },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Pasul ${stare.pasCurent.ordinal + 1} din ${PasAsistent.entries.size}",
            style = MaterialTheme.typography.labelLarge,
        )

        when (stare.pasCurent) {
            PasAsistent.PERSOANA -> PasPersoana(
                stare, persoane, laActualizare, laPozaNoua, laStergerePoza, eroarePoza, laEroarePozaVazuta,
            )
            PasAsistent.PROGRAM -> PasProgram(stare, laActualizare)
            PasAsistent.PERIOADA -> PasPerioada(stare, laActualizare)
            PasAsistent.STOC -> PasStoc(stare, laActualizare)
            PasAsistent.REZUMAT -> PasRezumat(stare, probleme, areIstoric, previzualizare, laPas)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (stare.pasCurent != PasAsistent.PERSOANA) {
                OutlinedButton(
                    onClick = laInapoi,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                ) { Text("Înapoi") }
            }

            if (stare.pasCurent == PasAsistent.REZUMAT) {
                Button(
                    onClick = laSalvare,
                    enabled = probleme.isEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                ) { Text("Salvează") }
            } else {
                Button(
                    onClick = laInainte,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                ) {
                    // Pasul de stoc se poate sari: butonul o spune explicit.
                    Text(if (stare.pasCurent == PasAsistent.STOC) "Sar peste" else "Continuă")
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PasPersoana(
    stare: StareAsistent,
    persoane: List<Persoana>,
    laActualizare: ((StareAsistent) -> StareAsistent) -> Unit,
    laPozaNoua: (android.net.Uri) -> Unit,
    laStergerePoza: () -> Unit,
    eroarePoza: String?,
    laEroarePozaVazuta: () -> Unit,
) {
    Text("Cine și ce medicament", style = MaterialTheme.typography.headlineSmall)

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        persoane.forEach { persoana ->
            FilterChip(
                selected = stare.persoanaId == persoana.id,
                onClick = { laActualizare { it.copy(persoanaId = persoana.id) } },
                label = { Text(persoana.nume) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }

    OutlinedTextField(
        value = stare.denumire,
        onValueChange = { nou -> laActualizare { it.copy(denumire = nou) } },
        label = { Text("Denumirea medicamentului") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = stare.doza,
        onValueChange = { nou -> laActualizare { it.copy(doza = nou) } },
        label = { Text("Doza, de exemplu „1 pastilă”") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    Text("Formă", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FormaMedicament.entries.forEach { forma ->
            FilterChip(
                selected = stare.forma == forma,
                onClick = { laActualizare { it.copy(forma = forma) } },
                label = { Text(numeForma(forma)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }

    AlegePoza(
        pozaCale = stare.pozaCale,
        laPozaNoua = laPozaNoua,
        laStergere = laStergerePoza,
    )

    // Semn text, nu doar culoare — regula din spec, sectiunea 8.7. Fisierul
    // ales din galerie poate fi orice, inclusiv unul corupt sau nefotografic.
    if (eroarePoza != null) {
        Text("! $eroarePoza", style = MaterialTheme.typography.bodyMedium)
        TextButton(
            onClick = laEroarePozaVazuta,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.backup_am_inteles)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PasProgram(
    stare: StareAsistent,
    laActualizare: ((StareAsistent) -> StareAsistent) -> Unit,
) {
    Text("Când se ia", style = MaterialTheme.typography.headlineSmall)

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AlegereProgram.entries.forEach { alegere ->
            FilterChip(
                selected = stare.alegereProgram == alegere,
                onClick = { laActualizare { it.copy(alegereProgram = alegere) } },
                label = { Text(numeAlegereProgram(alegere)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }

    when (stare.alegereProgram) {
        AlegereProgram.ORE_FIXE -> ConfigurareOreFixe(stare, laActualizare)
        AlegereProgram.INTERVAL -> ConfigurareInterval(stare, laActualizare)
        AlegereProgram.LA_NEVOIE -> ConfigurareLaNevoie(stare, laActualizare)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConfigurareOreFixe(
    stare: StareAsistent,
    laActualizare: ((StareAsistent) -> StareAsistent) -> Unit,
) {
    var adaugaOra by remember { mutableStateOf(false) }

    Text("Ore", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stare.ore.sorted().forEach { ora ->
            FilterChip(
                selected = true,
                onClick = { laActualizare { s -> s.copy(ore = s.ore - ora) } },
                label = { Text("${oraScurta(ora)} ✕") },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
        OutlinedButton(
            onClick = { adaugaOra = true },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("+ Oră") }
    }

    Text("Zile", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TiparZile.entries.forEach { tipar ->
            FilterChip(
                selected = stare.tiparZile == tipar,
                onClick = { laActualizare { it.copy(tiparZile = tipar) } },
                label = { Text(numeTipar(tipar)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }

    if (stare.tiparZile == TiparZile.ZILE_SAPTAMANA) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayOfWeek.entries.forEach { zi ->
                FilterChip(
                    selected = zi in stare.zileSaptamana,
                    onClick = {
                        laActualizare { s ->
                            s.copy(
                                zileSaptamana = if (zi in s.zileSaptamana) {
                                    s.zileSaptamana - zi
                                } else {
                                    s.zileSaptamana + zi
                                }
                            )
                        }
                    },
                    label = { Text(numeZi(zi)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }

    if (stare.tiparZile == TiparZile.LA_N_ZILE) {
        CampNumeric(
            eticheta = "La câte zile",
            valoare = stare.intervalZile,
            laSchimbare = { nou -> laActualizare { it.copy(intervalZile = nou ?: 1) } },
        )
    }

    if (adaugaOra) {
        DialogOra(
            initiala = LocalTime.of(8, 0),
            laRenuntare = { adaugaOra = false },
            laAlegere = { ora ->
                laActualizare { s -> s.copy(ore = (s.ore + ora).distinct().sorted()) }
                adaugaOra = false
            },
        )
    }
}

@Composable
private fun ConfigurareInterval(
    stare: StareAsistent,
    laActualizare: ((StareAsistent) -> StareAsistent) -> Unit,
) {
    var alegeAncora by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = { alegeAncora = true },
        modifier = Modifier.heightIn(min = 56.dp),
    ) { Text("Prima doză la ${oraScurta(stare.oraAncora)}") }

    CampNumeric(
        eticheta = "La câte ore",
        valoare = stare.intervalOre,
        laSchimbare = { nou -> laActualizare { it.copy(intervalOre = nou ?: 1) } },
    )

    if (alegeAncora) {
        DialogOra(
            initiala = stare.oraAncora,
            laRenuntare = { alegeAncora = false },
            laAlegere = { ora ->
                laActualizare { it.copy(oraAncora = ora) }
                alegeAncora = false
            },
        )
    }
}

@Composable
private fun ConfigurareLaNevoie(
    stare: StareAsistent,
    laActualizare: ((StareAsistent) -> StareAsistent) -> Unit,
) {
    CampNumeric(
        eticheta = "Interval minim între doze (minute)",
        valoare = stare.intervalMinimMinute,
        laSchimbare = { nou -> laActualizare { it.copy(intervalMinimMinute = nou) } },
    )
    CampNumeric(
        eticheta = "Maxim pe zi",
        valoare = stare.maximZilnic,
        laSchimbare = { nou -> laActualizare { it.copy(maximZilnic = nou) } },
    )
    Text(
        text = "Ambele sunt opționale. Aplicația avertizează dacă le depășești, dar nu te oprește.",
        style = MaterialTheme.typography.bodySmall,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PasPerioada(
    stare: StareAsistent,
    laActualizare: ((StareAsistent) -> StareAsistent) -> Unit,
) {
    var alegeStart by remember { mutableStateOf(false) }
    var alegeStop by remember { mutableStateOf(false) }

    Text("Cât timp", style = MaterialTheme.typography.headlineSmall)

    OutlinedButton(
        onClick = { alegeStart = true },
        modifier = Modifier.heightIn(min = 56.dp),
    ) { Text("Începe pe ${dataInCuvinte(stare.dataStart)}") }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AlegereTerminare.entries.forEach { alegere ->
            FilterChip(
                selected = stare.alegereTerminare == alegere,
                onClick = { laActualizare { it.copy(alegereTerminare = alegere) } },
                label = { Text(numeTerminare(alegere)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }

    when (stare.alegereTerminare) {
        AlegereTerminare.FARA_TERMEN -> Unit
        AlegereTerminare.LA_DATA -> OutlinedButton(
            onClick = { alegeStop = true },
            modifier = Modifier.heightIn(min = 56.dp),
        ) { Text(stare.dataStop?.let { "Până pe ${dataInCuvinte(it)}" } ?: "Alege data de sfârșit") }

        AlegereTerminare.DUPA_N_ZILE -> CampNumeric(
            eticheta = "Câte zile",
            valoare = stare.numarZile,
            laSchimbare = { nou -> laActualizare { it.copy(numarZile = nou) } },
        )
    }

    Text("Relația cu masa", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RelatieMasa.entries.forEach { relatie ->
            FilterChip(
                selected = stare.relatieMasa == relatie,
                onClick = { laActualizare { it.copy(relatieMasa = relatie) } },
                label = { Text(numeRelatie(relatie)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }

    if (alegeStart) {
        DialogData(
            initiala = stare.dataStart,
            laRenuntare = { alegeStart = false },
            laAlegere = { data ->
                laActualizare { it.copy(dataStart = data) }
                alegeStart = false
            },
        )
    }
    if (alegeStop) {
        DialogData(
            initiala = stare.dataStop ?: stare.dataStart,
            laRenuntare = { alegeStop = false },
            laAlegere = { data ->
                laActualizare { it.copy(dataStop = data) }
                alegeStop = false
            },
        )
    }
}

@Composable
private fun PasStoc(
    stare: StareAsistent,
    laActualizare: ((StareAsistent) -> StareAsistent) -> Unit,
) {
    Text("Stoc", style = MaterialTheme.typography.headlineSmall)
    Text(
        text = "Opțional. Dacă îl completezi, aplicația te anunță când medicamentul e pe terminate.",
        style = MaterialTheme.typography.bodyMedium,
    )

    CampZecimal(
        eticheta = "Câte unități ai",
        valoare = stare.stocCurent,
        laSchimbare = { nou -> laActualizare { it.copy(stocCurent = nou) } },
    )
    CampZecimal(
        eticheta = "Cât se consumă pe doză",
        valoare = stare.unitatePeDoza,
        laSchimbare = { nou -> laActualizare { it.copy(unitatePeDoza = nou ?: 1.0) } },
    )
    CampNumeric(
        eticheta = "Avertizează cu câte zile înainte",
        valoare = stare.pragZile,
        laSchimbare = { nou -> laActualizare { it.copy(pragZile = nou) } },
    )
}

@Composable
private fun PasRezumat(
    stare: StareAsistent,
    probleme: List<ProblemaValidare>,
    areIstoric: Boolean,
    previzualizare: () -> List<com.medplanner.domain.dozare.OcurentaPlanificata>,
    laPas: (PasAsistent) -> Unit,
) {
    Text("Verifică", style = MaterialTheme.typography.headlineSmall)

    if (probleme.isNotEmpty()) {
        probleme.forEach { problema ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("! ${problema.mesaj}", style = MaterialTheme.typography.bodyLarge)
                    TextButton(
                        onClick = { laPas(problema.pas) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Mergi la pas") }
                }
            }
        }
        return
    }

    val tratament = stare.spreTratament("", "", 0L, "previzualizare")
    tratament?.let {
        Text(
            text = descrie(it).replaceFirstChar(Char::uppercase),
            style = MaterialTheme.typography.titleLarge,
        )
    }

    if (areIstoric) {
        Text(
            text = "Dozele deja confirmate rămân în istoric. Se modifică doar dozele viitoare.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }

    val urmatoarele = previzualizare()
    if (urmatoarele.isEmpty()) {
        Text(
            text = "Fără alarme — dozele se înregistrează manual.",
            style = MaterialTheme.typography.bodyLarge,
        )
    } else {
        Text("Următoarele doze", style = MaterialTheme.typography.titleMedium)
        urmatoarele.forEach { ocurenta ->
            Text(
                text = "${ocurenta.local.dayOfMonth}.${ocurenta.local.monthValue} · " +
                    oraScurta(ocurenta.local.toLocalTime()),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun CampNumeric(eticheta: String, valoare: Int?, laSchimbare: (Int?) -> Unit) {
    OutlinedTextField(
        value = valoare?.toString().orEmpty(),
        onValueChange = { text -> laSchimbare(text.filter(Char::isDigit).toIntOrNull()) },
        label = { Text(eticheta) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CampZecimal(eticheta: String, valoare: Double?, laSchimbare: (Double?) -> Unit) {
    OutlinedTextField(
        value = valoare?.toString().orEmpty(),
        onValueChange = { text -> laSchimbare(text.replace(',', '.').toDoubleOrNull()) },
        label = { Text(eticheta) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogOra(initiala: LocalTime, laRenuntare: () -> Unit, laAlegere: (LocalTime) -> Unit) {
    val stare = rememberTimePickerState(initiala.hour, initiala.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = laRenuntare,
        confirmButton = {
            TextButton(onClick = { laAlegere(LocalTime.of(stare.hour, stare.minute)) }) {
                Text("Alege")
            }
        },
        dismissButton = { TextButton(onClick = laRenuntare) { Text("Renunță") } },
        text = { TimePicker(state = stare) },
    )
}

private fun numeForma(forma: FormaMedicament): String = when (forma) {
    FormaMedicament.PASTILA -> "Pastilă"
    FormaMedicament.CAPSULA -> "Capsulă"
    FormaMedicament.SIROP -> "Sirop"
    FormaMedicament.PICATURI -> "Picături"
    FormaMedicament.INJECTIE -> "Injecție"
    FormaMedicament.PLASTURE -> "Plasture"
    FormaMedicament.INHALATOR -> "Inhalator"
    FormaMedicament.ALTA -> "Alta"
}

private fun numeAlegereProgram(alegere: AlegereProgram): String = when (alegere) {
    AlegereProgram.ORE_FIXE -> "Ore fixe"
    AlegereProgram.INTERVAL -> "La fiecare N ore"
    AlegereProgram.LA_NEVOIE -> "La nevoie"
}

private fun numeTipar(tipar: TiparZile): String = when (tipar) {
    TiparZile.ZILNIC -> "În fiecare zi"
    TiparZile.ZILE_SAPTAMANA -> "Anumite zile"
    TiparZile.LA_N_ZILE -> "La N zile"
}

private fun numeTerminare(alegere: AlegereTerminare): String = when (alegere) {
    AlegereTerminare.FARA_TERMEN -> "Fără termen"
    AlegereTerminare.LA_DATA -> "Până la o dată"
    AlegereTerminare.DUPA_N_ZILE -> "Un număr de zile"
}

private fun numeRelatie(relatie: RelatieMasa): String = when (relatie) {
    RelatieMasa.INDIFERENT -> "Indiferent"
    RelatieMasa.INAINTE_MASA -> "Înainte de masă"
    RelatieMasa.IN_TIMPUL_MESEI -> "În timpul mesei"
    RelatieMasa.DUPA_MASA -> "După masă"
    RelatieMasa.PE_STOMACUL_GOL -> "Pe stomacul gol"
}

private fun numeZi(zi: DayOfWeek): String = when (zi) {
    DayOfWeek.MONDAY -> "Lu"
    DayOfWeek.TUESDAY -> "Ma"
    DayOfWeek.WEDNESDAY -> "Mi"
    DayOfWeek.THURSDAY -> "Jo"
    DayOfWeek.FRIDAY -> "Vi"
    DayOfWeek.SATURDAY -> "Sâ"
    DayOfWeek.SUNDAY -> "Du"
}
