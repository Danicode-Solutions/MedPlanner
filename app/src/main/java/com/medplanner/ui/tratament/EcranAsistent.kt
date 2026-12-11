package com.medplanner.ui.tratament

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.domain.model.FormaMedicament
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.prezentare.descrie
import com.medplanner.ui.comun.AlegePoza
import com.medplanner.ui.comun.AntetEcran
import com.medplanner.ui.comun.Banner
import com.medplanner.ui.comun.BaraProgresAntet
import com.medplanner.ui.comun.ButonPrincipal
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.ButonText
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.DialogData
import com.medplanner.ui.comun.PastilaFiltru
import com.medplanner.ui.comun.Pictograme
import com.medplanner.ui.comun.TitluSectiune
import com.medplanner.ui.comun.Ton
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
    areModificari: Boolean = false,
) {
    val total = PasAsistent.entries.size
    val numarPas = stare.pasCurent.ordinal + 1

    // Iesirea din asistent (sageata de sus si butonul Inapoi al sistemului)
    // intreaba doar cand ar pierde ceva; altfel iese direct. Butonul „Inapoi"
    // de jos ramane pasul anterior si nu trece pe aici.
    var confirmaIesirea by rememberSaveable { mutableStateOf(false) }
    val cereIesirea = { if (areModificari) confirmaIesirea = true else laInchidere() }
    BackHandler(enabled = areModificari && !confirmaIesirea) { confirmaIesirea = true }

    if (confirmaIesirea) {
        AlertDialog(
            onDismissRequest = { confirmaIesirea = false },
            title = { Text("Renunți la modificări?") },
            text = {
                Text(
                    if (stare.idExistent != null) {
                        "Tratamentul rămâne cum era; schimbările de acum se pierd."
                    } else {
                        "Ce ai completat până acum nu se salvează și se pierde."
                    }
                )
            },
            confirmButton = {
                ButonText(
                    text = "Renunță la modificări",
                    laApasare = {
                        confirmaIesirea = false
                        laInchidere()
                    },
                    ton = Ton.EROARE,
                )
            },
            dismissButton = {
                ButonText(text = "Continuă completarea", laApasare = { confirmaIesirea = false })
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Antetul ramane fix sus, cu progresul pasilor; doar pasul deruleaza.
        AntetEcran(
            titlu = if (stare.idExistent != null) "Modifică tratamentul" else "Tratament nou",
            laInapoi = cereIesirea,
        ) {
            BaraProgresAntet(
                fractie = numarPas / total.toFloat(),
                text = "Pasul $numarPas din $total · ${numePas(stare.pasCurent)}",
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Cheia: cand se incarca un tratament existent, campurile cu text
            // propriu se recreeaza din starea noua.
            key(stare.idExistent) {
                when (stare.pasCurent) {
                    PasAsistent.PERSOANA -> PasPersoana(
                        stare, persoane, laActualizare, laPozaNoua, laStergerePoza, eroarePoza, laEroarePozaVazuta,
                    )
                    PasAsistent.PROGRAM -> PasProgram(stare, laActualizare)
                    PasAsistent.PERIOADA -> PasPerioada(stare, laActualizare)
                    PasAsistent.STOC -> PasStoc(stare, laActualizare)
                    PasAsistent.REZUMAT -> PasRezumat(stare, probleme, areIstoric, previzualizare, laPas)
                }
            }

            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (stare.pasCurent != PasAsistent.PERSOANA) {
                    ButonSecundar(
                        text = "Înapoi",
                        laApasare = laInapoi,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                    )
                }

                if (stare.pasCurent == PasAsistent.REZUMAT) {
                    ButonPrincipal(
                        text = "Salvează",
                        laApasare = laSalvare,
                        activ = probleme.isEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                    )
                } else {
                    ButonPrincipal(
                        // Pasul de stoc se poate sari doar cat e gol: butonul o spune.
                        text = etichetaButonInainte(stare),
                        laApasare = laInainte,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                    )
                }
            }
        }
    }
}

/** Un card cu campuri, unul sub altul, cu aer intre ele. */
@Composable
private fun CardCampuri(continut: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    CardMp {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = continut)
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
    TitluSectiune("Cine ia medicamentul")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        persoane.forEach { persoana ->
            PastilaFiltru(
                text = persoana.nume,
                selectata = stare.persoanaId == persoana.id,
                laApasare = { laActualizare { it.copy(persoanaId = persoana.id) } },
            )
        }
    }

    TitluSectiune("Ce medicament")
    CardCampuri {
        OutlinedTextField(
            value = stare.denumire,
            onValueChange = { nou -> laActualizare { it.copy(denumire = nou) } },
            label = { Text("Denumirea medicamentului") },
            supportingText = { Text("Cum scrie pe cutie.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = stare.doza,
            onValueChange = { nou -> laActualizare { it.copy(doza = nou) } },
            label = { Text("Doza, de exemplu „1 pastilă”") },
            supportingText = { Text("Cât se ia o dată. Apare pe alarmă.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    TitluSectiune("Forma")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FormaMedicament.entries.forEach { forma ->
            PastilaFiltru(
                text = numeForma(forma),
                selectata = stare.forma == forma,
                laApasare = { laActualizare { it.copy(forma = forma) } },
            )
        }
    }

    CardMp {
        AlegePoza(
            pozaCale = stare.pozaCale,
            laPozaNoua = laPozaNoua,
            laStergere = laStergerePoza,
        )
    }

    // Semn text, nu doar culoare — regula din spec, sectiunea 8.7. Fisierul
    // ales din galerie poate fi orice, inclusiv unul corupt sau nefotografic.
    if (eroarePoza != null) {
        Banner(
            text = eroarePoza,
            ton = Ton.EROARE,
            pictograma = Icons.Rounded.Warning,
            actiuni = {
                ButonText(
                    text = stringResource(R.string.backup_am_inteles),
                    laApasare = laEroarePozaVazuta,
                    ton = Ton.EROARE,
                )
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PasProgram(
    stare: StareAsistent,
    laActualizare: ((StareAsistent) -> StareAsistent) -> Unit,
) {
    TitluSectiune("Cum se ia")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AlegereProgram.entries.forEach { alegere ->
            PastilaFiltru(
                text = numeAlegereProgram(alegere),
                selectata = stare.alegereProgram == alegere,
                laApasare = { laActualizare { it.copy(alegereProgram = alegere) } },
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

    TitluSectiune("Orele la care sună alarma")
    CardCampuri {
        val ore = stare.ore.sorted()
        if (ore.isEmpty()) {
            Text(
                "Nicio oră aleasă încă. Adaugă cel puțin una.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Fiecare ora aleasa se vede clar, cu buton propriu de scoatere.
        ore.forEach { ora ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = oraScurta(ora),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                ButonText(
                    text = "Scoate",
                    laApasare = { laActualizare { s -> s.copy(ore = s.ore - ora) } },
                    pictograma = Icons.Rounded.Close,
                    ton = Ton.NEUTRU,
                )
            }
        }
        ButonSecundar(
            text = "Adaugă o oră",
            laApasare = { adaugaOra = true },
            pictograma = Icons.Rounded.Add,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    TitluSectiune("În ce zile")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TiparZile.entries.forEach { tipar ->
            PastilaFiltru(
                text = numeTipar(tipar),
                selectata = stare.tiparZile == tipar,
                laApasare = { laActualizare { it.copy(tiparZile = tipar) } },
            )
        }
    }

    if (stare.tiparZile == TiparZile.ZILE_SAPTAMANA) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DayOfWeek.entries.forEach { zi ->
                PastilaFiltru(
                    text = numeZi(zi),
                    selectata = zi in stare.zileSaptamana,
                    laApasare = {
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
                )
            }
        }
    }

    if (stare.tiparZile == TiparZile.LA_N_ZILE) {
        CardCampuri {
            CampNumeric(
                eticheta = "La câte zile",
                explicatie = "De exemplu 2 = o zi da, una nu.",
                // 0 = camp gol sau invalid: validarea (intervalul < 1) il refuza.
                valoare = stare.intervalZile.takeIf { it >= 1 },
                laSchimbare = { nou, _ -> laActualizare { it.copy(intervalZile = nou ?: 0) } },
                obligatoriu = true,
                minim = 1,
                mesajInvalid = "Scrie un număr întreg, cel puțin 1.",
            )
        }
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

    TitluSectiune("Programul din interval")
    CardCampuri {
        ButonSecundar(
            text = "Prima doză la ${oraScurta(stare.oraAncora)}",
            laApasare = { alegeAncora = true },
            pictograma = Pictograme.Ceas,
            mare = true,
            modifier = Modifier.fillMaxWidth(),
        )

        CampNumeric(
            eticheta = "La câte ore",
            explicatie = "De exemplu 8 = trei doze pe zi, la 8 ore distanță.",
            // 0 = camp gol sau invalid: validarea (intervalul < 1) il refuza.
            valoare = stare.intervalOre.takeIf { it >= 1 },
            laSchimbare = { nou, _ -> laActualizare { it.copy(intervalOre = nou ?: 0) } },
            obligatoriu = true,
            minim = 1,
            mesajInvalid = "Scrie un număr întreg, cel puțin 1.",
            maxim = MAXIM_INTERVAL_ORE,
            mesajPesteMaxim = MESAJ_INTERVAL_ORE_PESTE_MAXIM,
        )
    }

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
    TitluSectiune("Limite de siguranță (opționale)")
    CardCampuri {
        CampNumeric(
            eticheta = "Interval minim între doze (minute)",
            explicatie = "Cât trebuie să treacă între două doze.",
            valoare = stare.intervalMinimMinute,
            laSchimbare = { nou, brut ->
                laActualizare { it.copy(intervalMinimMinute = nou).cuTextInvalid("intervalMinimMinute", brut) }
            },
            textBrut = stare.campuriInvalide["intervalMinimMinute"],
        )
        CampNumeric(
            eticheta = "Maxim pe zi",
            explicatie = "Câte doze se pot lua într-o zi.",
            valoare = stare.maximZilnic,
            laSchimbare = { nou, brut ->
                laActualizare { it.copy(maximZilnic = nou).cuTextInvalid("maximZilnic", brut) }
            },
            textBrut = stare.campuriInvalide["maximZilnic"],
        )
    }
    Banner(
        text = "Ambele sunt opționale. Aplicația avertizează dacă le depășești, dar nu te oprește.",
        ton = Ton.NEUTRU,
        pictograma = Icons.Rounded.Info,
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

    TitluSectiune("De când")
    ButonSecundar(
        text = "Începe pe ${dataInCuvinte(stare.dataStart)}",
        laApasare = { alegeStart = true },
        pictograma = Icons.Rounded.DateRange,
        mare = true,
        modifier = Modifier.fillMaxWidth(),
    )

    TitluSectiune("Până când")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AlegereTerminare.entries.forEach { alegere ->
            PastilaFiltru(
                text = numeTerminare(alegere),
                selectata = stare.alegereTerminare == alegere,
                laApasare = { laActualizare { it.copy(alegereTerminare = alegere) } },
            )
        }
    }

    when (stare.alegereTerminare) {
        AlegereTerminare.FARA_TERMEN -> Unit
        AlegereTerminare.LA_DATA -> ButonSecundar(
            text = stare.dataStop?.let { "Până pe ${dataInCuvinte(it)}" } ?: "Alege data de sfârșit",
            laApasare = { alegeStop = true },
            pictograma = Icons.Rounded.DateRange,
            mare = true,
            modifier = Modifier.fillMaxWidth(),
        )

        AlegereTerminare.DUPA_N_ZILE -> CardCampuri {
            CampNumeric(
                eticheta = "Câte zile",
                explicatie = "Numărul de zile de la început, cât ține tratamentul.",
                valoare = stare.numarZile,
                laSchimbare = { nou, _ -> laActualizare { it.copy(numarZile = nou) } },
                obligatoriu = true,
                minim = 1,
                mesajInvalid = "Scrie un număr întreg, cel puțin 1.",
            )
        }
    }

    TitluSectiune("Relația cu masa")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RelatieMasa.entries.forEach { relatie ->
            PastilaFiltru(
                text = numeRelatie(relatie),
                selectata = stare.relatieMasa == relatie,
                laApasare = { laActualizare { it.copy(relatieMasa = relatie) } },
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
    Banner(
        text = "Opțional. Dacă îl completezi, aplicația te anunță când medicamentul e pe terminate.",
        ton = Ton.NEUTRU,
        pictograma = Icons.Rounded.Info,
    )

    CardCampuri {
        CampZecimal(
            eticheta = "Câte unități ai",
            explicatie = "Câte pastile, capsule sau doze au mai rămas acum.",
            valoare = stare.stocCurent,
            laSchimbare = { nou, brut ->
                laActualizare { it.copy(stocCurent = nou).cuTextInvalid("stocCurent", brut) }
            },
            mesajInvalid = "Scrie un număr, de exemplu 30 sau 12,5.",
            textBrut = stare.campuriInvalide["stocCurent"],
        )
        CampZecimal(
            eticheta = "Cât se consumă pe doză",
            explicatie = "De exemplu 1 sau 0,5 (jumătate de pastilă).",
            // 0 = camp gol sau invalid: cu stoc completat, validarea il refuza.
            valoare = stare.unitatePeDoza.takeIf { it > 0.0 },
            laSchimbare = { nou, _ -> laActualizare { it.copy(unitatePeDoza = nou ?: 0.0) } },
            obligatoriu = stare.stocCurent != null,
            valid = { it > 0.0 },
            mesajInvalid = "Scrie un număr mai mare decât zero, de exemplu 1 sau 0,5.",
        )
        CampNumeric(
            eticheta = "Avertizează cu câte zile înainte",
            explicatie = "Cu câte zile înainte să se termine primești anunțul.",
            valoare = stare.pragZile,
            laSchimbare = { nou, brut ->
                laActualizare { it.copy(pragZile = nou).cuTextInvalid("pragZile", brut) }
            },
            mesajInvalid = "Scrie un număr întreg de zile.",
            textBrut = stare.campuriInvalide["pragZile"],
        )
    }
}

@Composable
private fun PasRezumat(
    stare: StareAsistent,
    probleme: List<ProblemaValidare>,
    areIstoric: Boolean,
    previzualizare: () -> List<com.medplanner.domain.dozare.OcurentaPlanificata>,
    laPas: (PasAsistent) -> Unit,
) {
    if (probleme.isNotEmpty()) {
        TitluSectiune("De rezolvat înainte de salvare")
        probleme.forEach { problema ->
            Banner(
                text = problema.mesaj,
                ton = Ton.AVERTIZARE,
                pictograma = Icons.Rounded.Warning,
                actiuni = {
                    ButonSecundar(
                        text = "Mergi la pas",
                        laApasare = { laPas(problema.pas) },
                        ton = Ton.AVERTIZARE,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            )
        }
        return
    }

    val tratament = stare.spreTratament("", "", 0L, "previzualizare")
    tratament?.let {
        CardMp {
            Text(
                text = descrie(it).replaceFirstChar(Char::uppercase),
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }

    if (areIstoric) {
        Banner(
            text = "Dozele deja confirmate rămân în istoric. Se modifică doar dozele viitoare.",
            ton = Ton.NEUTRU,
            pictograma = Icons.Rounded.Info,
        )
    }

    val urmatoarele = previzualizare()
    if (urmatoarele.isEmpty()) {
        CardMp {
            Text(
                text = "Fără alarme — dozele se înregistrează manual.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    } else {
        TitluSectiune("Următoarele doze")
        CardMp {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                urmatoarele.forEach { ocurenta ->
                    Text(
                        text = "${ocurenta.local.dayOfMonth}.${ocurenta.local.monthValue} · " +
                            oraScurta(ocurenta.local.toLocalTime()),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}

/**
 * Camp numeric intreg. Textul ramane asa cum e tastat; modelul primeste valoarea
 * doar cand textul e valid, altfel `null`.
 *
 * Un camp golit nu sare la 1: din „8" in „6" se sterge 8 si se scrie 6, nu „16".
 * [minim] e cea mai mica valoare acceptata. Daca textul lipseste intr-un camp
 * [obligatoriu], sau nu e un numar acceptat, [mesajInvalid] apare chiar sub camp.
 */
@Composable
private fun CampNumeric(
    eticheta: String,
    valoare: Int?,
    laSchimbare: (Int?, String?) -> Unit,
    explicatie: String? = null,
    obligatoriu: Boolean = false,
    minim: Int = 0,
    mesajInvalid: String = "Scrie un număr întreg.",
    textBrut: String? = null,
    maxim: Int? = null,
    mesajPesteMaxim: String = "",
) {
    val parseaza = { text: String -> text.toIntOrNull()?.takeIf { it >= minim } }
    // Textul e al campului: nu se rescrie din model. O rescriere intarziata ar
    // lua tastele venite intre cadru si efect („605" ar deveni „650"). Singura
    // schimbare externa — tratamentul incarcat la editare — recreeaza campurile
    // (vezi `key` in EcranAsistent). [textBrut] reface un text invalid la revenire.
    var text by remember { mutableStateOf(textBrut ?: valoare?.toString().orEmpty()) }
    val parsat = parseaza(text)
    val peste = parsat != null && maxim != null && parsat > maxim
    val invalid = (if (text.isBlank()) obligatoriu else parsat == null) || peste

    OutlinedTextField(
        value = text,
        onValueChange = { nou ->
            text = nou.filter(Char::isDigit)
            val p = parseaza(text)
            // Textul invalid se raporteaza, ca validarea sa nu-l ia drept „necompletat".
            laSchimbare(p, text.takeIf { it.isNotBlank() && p == null })
        },
        label = { Text(eticheta) },
        isError = invalid,
        supportingText = textSub(
            when {
                peste -> mesajPesteMaxim
                invalid -> mesajInvalid
                else -> explicatie
            }
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Camp zecimal, cu virgula sau punct. „0," ramane „0," cat timp se scrie, ca
 * „0,5" sa se poata tasta. Aceleasi reguli ca la [CampNumeric]; [valid] spune
 * ce valori se accepta.
 */
@Composable
private fun CampZecimal(
    eticheta: String,
    valoare: Double?,
    laSchimbare: (Double?, String?) -> Unit,
    explicatie: String? = null,
    obligatoriu: Boolean = false,
    // isFinite: un sir lung de cifre lipit in camp se parseaza ca Infinity.
    valid: (Double) -> Boolean = { it >= 0.0 && it.isFinite() },
    mesajInvalid: String = "Scrie un număr, de exemplu 1 sau 0,5.",
    textBrut: String? = null,
) {
    val parseaza = { text: String ->
        text.replace(',', '.').toDoubleOrNull()?.takeIf(valid)
    }
    val formateaza = { d: Double? ->
        d?.let { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.', ',') }
            .orEmpty()
    }
    // Fara rescriere din model: vezi [CampNumeric].
    var text by remember { mutableStateOf(textBrut ?: formateaza(valoare)) }
    val parsat = parseaza(text)
    val invalid = if (text.isBlank()) obligatoriu else parsat == null

    OutlinedTextField(
        value = text,
        onValueChange = { nou ->
            text = nou.filter { it.isDigit() || it == ',' || it == '.' }
            val p = parseaza(text)
            laSchimbare(p, text.takeIf { it.isNotBlank() && p == null })
        },
        label = { Text(eticheta) },
        isError = invalid,
        supportingText = textSub(if (invalid) mesajInvalid else explicatie),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Null, nu o functie goala: altfel campul rezerva spatiu sub el degeaba. */
private fun textSub(text: String?): (@Composable () -> Unit)? =
    text?.let { { Text(it) } }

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

private fun numePas(pas: PasAsistent): String = when (pas) {
    PasAsistent.PERSOANA -> "Cine și ce medicament"
    PasAsistent.PROGRAM -> "Când se ia"
    PasAsistent.PERIOADA -> "Cât timp"
    PasAsistent.STOC -> "Stoc"
    PasAsistent.REZUMAT -> "Verifică"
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
