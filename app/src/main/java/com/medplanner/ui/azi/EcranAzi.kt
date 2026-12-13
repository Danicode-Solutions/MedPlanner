package com.medplanner.ui.azi

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.domain.prezentare.cuNumar
import com.medplanner.domain.prezentare.etichetaRelatieMasa
import com.medplanner.domain.prezentare.progresZilei
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.StareDoza
import com.medplanner.ui.comun.AntetEcran
import com.medplanner.ui.comun.Banner
import com.medplanner.ui.comun.BannerPermisiuni
import com.medplanner.ui.comun.BaraProgresAntet
import com.medplanner.ui.comun.ButonPrincipal
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.Eticheta
import com.medplanner.ui.comun.PastilaFiltru
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.comun.Pictograme
import com.medplanner.ui.comun.StareGoala
import com.medplanner.ui.comun.TitluSectiune
import com.medplanner.ui.comun.Ton
import com.medplanner.ui.comun.dataLunga
import com.medplanner.ui.comun.oraScurta
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@Composable
fun EcranAzi(
    stare: StareAzi,
    oraCurenta: LocalTime,
    laApasareDoza: (DozaCuContext) -> Unit,
    laFiltrare: (String?) -> Unit,
    laMarcheazaToate: (List<String>) -> Unit,
    laAmLuatAcum: (String) -> Unit = {},
    laAmLuatRapid: (DozaCuContext) -> Unit = {},
    dataCurenta: LocalDate = LocalDate.now(),
    garda: GardaAtingeriDuble = remember { GardaAtingeriDuble() },
    permisiuniIncomplete: Boolean = false,
    laConfigurare: () -> Unit = {},
    laPersoanaNoua: () -> Unit = {},
    aratSustinere: Boolean = false,
    laSustinere: () -> Unit = {},
) {
    // Id-urile restantelor la deschiderea dialogului (null = dialog inchis): ecranul
    // se reciteste la minut, iar o doza devenita restanta intre timp nu a fost
    // vazuta de utilizator si nu are voie sa fie marcata odata cu celelalte.
    var ceremonieMarcare by remember { mutableStateOf<List<String>?>(null) }
    val acum = LocalDateTime.of(dataCurenta, oraCurenta)

    // A doua atingere imediat dupa o bifare nu mai bifeaza nimic: vezi
    // [GardaAtingeriDuble]. Garda vine din RutaAzi, comuna cu panoul.
    // Cand atingerea e refuzata, un mesaj scurt spune de ce nu s-a intamplat nimic.
    val context = LocalContext.current
    val dacaPermite: (() -> Unit) -> Unit = { actiune ->
        if (garda.permite()) {
            actiune()
        } else {
            Toast.makeText(context, "Așteaptă o clipă", Toast.LENGTH_SHORT).show()
        }
    }
    val bifeazaRapid: (DozaCuContext) -> Unit = { doza -> dacaPermite { laAmLuatRapid(doza) } }

    ceremonieMarcare?.let { idDeMarcat ->
        AlertDialog(
            onDismissRequest = { ceremonieMarcare = null },
            title = {
                Text(
                    if (idDeMarcat.size == 1) {
                        "Marchezi doza restantă ca sărită?"
                    } else {
                        "Marchezi ${cuNumar(idDeMarcat.size, "doză", "doze")} ca sărite?"
                    }
                )
            },
            text = { Text("Acțiunea nu se poate anula.") },
            confirmButton = {
                TextButton(onClick = {
                    ceremonieMarcare = null
                    laMarcheazaToate(idDeMarcat)
                }) { Text("Confirmă") }
            },
            dismissButton = {
                TextButton(onClick = { ceremonieMarcare = null }) { Text("Renunță") }
            },
        )
    }

    val grupe = remember(stare.aziDupaOra, stare.restante) { grupeFaraRestante(stare) }

    // Pe tratament, doar doza eligibila cea mai apropiata de acum primeste „Am luat".
    val cuButonRapid = dozeCuConfirmareRapida(
        restante = stare.restante,
        deAzi = grupe.flatMap { it.second },
        acum = acum,
    )

    // Prima ora inca nevenita care mai are ceva de luat: grupul ei se scrie
    // „urmeaza", ca sa se vada dintr-o privire unde e ziua. O ora bifata deja
    // dinainte nu mai „urmeaza".
    val oraUrmatoare = grupe.firstOrNull { (ora, doze) ->
        ora.isAfter(oraCurenta) && doze.any { it.doza.stare == StareDoza.IN_ASTEPTARE }
    }?.first

    Column(modifier = Modifier.fillMaxSize()) {
        AntetEcran(titlu = "Azi", subtitlu = dataLunga(dataCurenta)) {
            if (stare.progres.total > 0) {
                BaraProgresAntet(stare.progres.fractie, textProgres(stare.progres))
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Fara permisiuni, alarmele pot sa nu sune: avertismentul sta in capul
            // primului ecran, cu drumul spre configurare, nu doar in Setari.
            if (permisiuniIncomplete) {
                item(key = "banner-permisiuni") { BannerPermisiuni(laConfigurare) }
            }

            if (stare.arataPrimiiPasi()) {
                item(key = "primii-pasi") { CardPrimiiPasi(laPersoanaNoua) }
            }

            if (stare.restante.isNotEmpty()) {
                item(key = "banner-restante") {
                    Banner(
                        text = etichetaRestante(stare.restante.size),
                        detaliu = "Ora lor a trecut și nu sunt bifate.",
                        pictograma = Icons.Rounded.Warning,
                        actiuni = {
                            ButonSecundar(
                                text = "Marchează toate ca sărite",
                                laApasare = { ceremonieMarcare = stare.restante.map { it.doza.id } },
                                ton = Ton.AVERTIZARE,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                    )
                }
                items(stare.restante, key = { "r-" + it.doza.id }) { doza ->
                    RandDoza(
                        doza = doza,
                        acum = acum,
                        esteRestanta = true,
                        rapid = doza.doza.id in cuButonRapid,
                        laApasare = laApasareDoza,
                        laAmLuatRapid = bifeazaRapid,
                    )
                }
            }

            if (stare.persoane.size > 1) {
                item(key = "filtre") { RandFiltre(stare, laFiltrare) }
            }

            grupe.forEach { (ora, doze) ->
                item(key = "ora-$ora") {
                    AntetOra(
                        ora = ora,
                        trecuta = ora <= oraCurenta,
                        urmeaza = ora == oraUrmatoare,
                    )
                }
                items(doze, key = { it.doza.id }) { doza ->
                    RandDoza(
                        doza = doza,
                        acum = acum,
                        esteRestanta = false,
                        rapid = doza.doza.id in cuButonRapid,
                        laApasare = laApasareDoza,
                        laAmLuatRapid = bifeazaRapid,
                    )
                }
            }

            if (stare.laNevoie.isNotEmpty()) {
                item(key = "titlu-la-nevoie") { TitluSectiune("La nevoie") }
                items(stare.laNevoie, key = { it.tratament.id }) { intrare ->
                    CardLaNevoie(intrare) {
                        // Aceeasi garda ca „Am luat" rapid: a doua atingere, venita
                        // imediat dupa „Am luat" din panou, nu mai inregistreaza nimic.
                        dacaPermite { laAmLuatAcum(intrare.tratament.id) }
                    }
                }
            }

            // La o instalare noua cardul „Primii pasi" ia locul starii goale: ar
            // spune de doua ori acelasi lucru, iar „Nimic de luat" nu da niciun pas.
            if (grupe.isEmpty() && stare.restante.isEmpty() && stare.laNevoie.isEmpty() &&
                !stare.arataPrimiiPasi()
            ) {
                item(key = "gol") {
                    StareGoala(
                        titlu = "Nimic de luat azi.",
                        text = "Dozele tratamentelor apar aici, grupate pe ore. " +
                            "Un tratament nou se adaugă din fișa persoanei.",
                        pictograma = Pictograme.Azi,
                    )
                }
            }

            // Doar pentru cine nu a donat si nu e la „Primii pasi": un nou venit
            // vede numai primii pasi. Link mic, nu banner; duce in Setari la card.
            // `incarcat`: pana la prima citire din baza „Primii pasi" nu se stie
            // inca, iar linkul ar clipi la o instalare noua.
            if (aratSustinere && stare.incarcat && !stare.arataPrimiiPasi()) {
                item(key = "sustinere") {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = laSustinere) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Susține MedPlanner cu o donație",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Primul lucru pe care il vede cine instaleaza aplicatia: ce face ea si ce are
 * de facut el acum. Fara persoana nu exista tratament, deci nici doze.
 */
@Composable
private fun CardPrimiiPasi(laPersoanaNoua: () -> Unit) {
    CardMp {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Primii pași", style = MaterialTheme.typography.titleLarge)
            Text(
                "MedPlanner te ajută să nu uiți niciun medicament: sună alarma la ora dozei, " +
                    "iar tu bifezi ce ai luat.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Începe cu persoana care ia medicamentele, tu sau cineva apropiat. " +
                    "După ce o adaugi, îi pui tratamentele, iar dozele apar aici.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ButonPrincipal(
                text = "Adaugă o persoană",
                laApasare = laPersoanaNoua,
                mare = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Orele zilei, fara dozele care sunt deja sus, in restante.
 *
 * O doza de azi a carei ora a trecut vine si in restante, si in lista zilei.
 * Apare o singura data — sus, cu restantele — altfel ar avea doua carduri, unul
 * „Restantă", altul „În așteptare", si doua butoane „Am luat". O ora ramasa fara
 * nicio doza dispare cu totul.
 */
internal fun grupeFaraRestante(stare: StareAzi): List<Pair<LocalTime, List<DozaCuContext>>> {
    val idRestante = stare.restante.mapTo(HashSet()) { it.doza.id }
    return stare.aziDupaOra
        .map { (ora, doze) -> ora to doze.filterNot { it.doza.id in idRestante } }
        .filter { it.second.isNotEmpty() }
}

@Composable
private fun AntetOra(ora: LocalTime, trecuta: Boolean, urmeaza: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = oraScurta(ora),
            style = MaterialTheme.typography.titleMedium,
            color = if (urmeaza) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        when {
            trecuta -> Text(
                text = "  ·  trecut",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            urmeaza -> Text(
                text = "  ·  urmează",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun RandFiltre(stare: StareAzi, laFiltrare: (String?) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PastilaFiltru(
            text = "Toți",
            selectata = stare.persoanaFiltrata == null,
            laApasare = { laFiltrare(null) },
        )
        stare.persoane.forEach { persoana ->
            PastilaFiltru(
                text = persoana.nume,
                selectata = stare.persoanaFiltrata == persoana.id,
                laApasare = { laFiltrare(persoana.id) },
            )
        }
    }
}

/**
 * Un card de doza. Atingerea cardului deschide panoul cu toate variantele
 * (alta ora, amanare, sar peste). Doza care e acum de luat primeste in plus,
 * vizibil, „Am luat" si „Alte opțiuni" — ca nimeni sa nu trebuiasca sa ghiceasca
 * ca se poate atinge cardul.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RandDoza(
    doza: DozaCuContext,
    acum: LocalDateTime,
    esteRestanta: Boolean,
    rapid: Boolean,
    laApasare: (DozaCuContext) -> Unit,
    laAmLuatRapid: (DozaCuContext) -> Unit,
) {
    // Fara butoane vizibile, sageata spune ca atingerea cardului deschide
    // variantele (alta ora, amanare, sar peste) — nimeni nu trebuie sa ghiceasca.
    val areSageata = !rapid && doza.doza.stare == StareDoza.IN_ASTEPTARE
    // La font mare, doua butoane alaturate isi rup textul („Am / luat");
    // atunci stau unul sub altul.
    val fontMare = LocalDensity.current.fontScale > 1.3f

    CardMp(
        laApasare = { laApasare(doza) },
        // Conturul marcheaza doza de ACUM. Restantele au deja bannerul lor —
        // daca s-ar contura si ele, doza urmatoare nu s-ar mai deosebi.
        evidentiat = rapid && !esteRestanta,
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PastilaPersoana(doza.initiala, doza.culoare, doza.numePersoana, dimensiune = 40)

            // Starea sta SUB nume, nu langa: la scala de font dubla, o eticheta
            // asezata in dreapta ar strivi denumirea medicamentului.
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(doza.denumire, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = buildString {
                        append(doza.dozaText)
                        etichetaMasa(doza)?.let { append(" · ").append(it) }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // FlowRow, nu Row: la font mare, eticheta „Restantă de la 08:00"
                // ia tot randul, iar numele trece dedesubt in loc sa fie strivit
                // la o litera pe rand.
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Starea are pictograma SI text — niciodata doar culoare.
                    EtichetaStare(doza, esteRestanta, acum.toLocalDate())
                    Text(
                        text = doza.numePersoana,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
                // O restanta fara buton nu spune de ce: vezi ce are de facut.
                if (esteRestanta && !rapid && doza.doza.stare == StareDoza.IN_ASTEPTARE) {
                    Text(
                        text = "Atinge cardul ca să alegi ora la care ai luat-o.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }

            if (areSageata) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }

        if (rapid) {
            // Cu cititorul de ecran, zece butoane „Am luat" la rand nu spun
            // nimic; fiecare isi spune medicamentul si persoana.
            val despre = "${doza.denumire}, ${doza.numePersoana}"
            val amLuat = @Composable { modifier: Modifier ->
                ButonPrincipal(
                    text = "Am luat",
                    laApasare = { laAmLuatRapid(doza) },
                    pictograma = Icons.Rounded.Check,
                    modifier = modifier.semantics { contentDescription = "Am luat $despre" },
                )
            }
            val alteOptiuni = @Composable { modifier: Modifier ->
                ButonSecundar(
                    text = "Alte opțiuni",
                    laApasare = { laApasare(doza) },
                    modifier = modifier.semantics { contentDescription = "Alte opțiuni pentru $despre" },
                )
            }
            if (fontMare) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    amLuat(Modifier.fillMaxWidth())
                    alteOptiuni(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    amLuat(Modifier.weight(1f))
                    alteOptiuni(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun EtichetaStare(doza: DozaCuContext, esteRestanta: Boolean, dataCurenta: LocalDate) {
    val d = doza.doza
    when {
        d.stare == StareDoza.LUATA -> Eticheta(
            text = d.confirmatLa?.let { "Luată la ${oraDinMilis(it)}" } ?: "Luată",
            ton = Ton.SUCCES,
            pictograma = Icons.Rounded.Check,
        )
        d.stare == StareDoza.SARITA -> Eticheta(
            text = "Sărită",
            ton = Ton.NEUTRU,
            pictograma = Pictograme.Sarit,
        )
        esteRestanta -> Eticheta(
            text = textRestanta(doza, dataCurenta),
            ton = Ton.AVERTIZARE,
            pictograma = Pictograme.Ceas,
        )
        d.amanatPanaLa != null -> Eticheta(
            text = "Amânată",
            ton = Ton.AVERTIZARE,
            pictograma = Pictograme.Ceas,
        )
        else -> Eticheta(
            text = "În așteptare",
            ton = Ton.NEUTRU,
            pictograma = Pictograme.Ceas,
        )
    }
}

private fun oraDinMilis(milis: Long): String =
    oraScurta(Instant.ofEpochMilli(milis).atZone(ZoneId.systemDefault()).toLocalTime())

/** „Restantă de la 08:00", sau „Restantă de ieri, 20:00" cand vine din ziua trecuta. */
private fun textRestanta(doza: DozaCuContext, dataCurenta: LocalDate): String {
    val programat = doza.doza.programatLocal
    val ora = oraScurta(programat.toLocalTime())
    return when (programat.toLocalDate()) {
        dataCurenta -> "Restantă de la $ora"
        dataCurenta.minusDays(1) -> "Restantă de ieri, $ora"
        else -> "Restantă din ${programat.dayOfMonth}.${"%02d".format(programat.monthValue)}, $ora"
    }
}

private fun textProgres(progres: ProgresZi): String = buildString {
    append(progresZilei(progres.luate, progres.total))
    if (progres.sarite > 0) append(", ${cuNumar(progres.sarite, "sărită", "sărite")}")
}

private fun etichetaRestante(numar: Int): String = cuNumar(numar, "restanță", "restanțe")

private fun etichetaMasa(doza: DozaCuContext): String? =
    doza.relatieMasa.takeIf { it != RelatieMasa.INDIFERENT }?.let(::etichetaRelatieMasa)
