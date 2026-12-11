package com.medplanner.ui.istoric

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.prezentare.caProcent
import com.medplanner.domain.prezentare.dozeLuateDin
import com.medplanner.ui.comun.AntetEcran
import com.medplanner.ui.comun.Banner
import com.medplanner.ui.comun.ButonPrincipal
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.Eticheta
import com.medplanner.ui.comun.PastilaFiltru
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.comun.Pictograme
import com.medplanner.ui.comun.StareGoala
import com.medplanner.ui.comun.TitluSectiune
import com.medplanner.ui.comun.Ton
import com.medplanner.ui.comun.oraScurta
import com.medplanner.ui.comun.ziRelativa
import java.time.LocalDate

/**
 * Sub acest prag, o abatere nu se numeste intarziere. Zece minute intr-un
 * istoric sanatos, scrise ca „intarziere", fac ecranul sa para plin de abateri
 * si il invata pe utilizator sa nu se mai uite la el.
 */
private const val PRAG_INTARZIERE_MINUTE = 15L

/**
 * Starea are text si pictograma, nu doar culoare — regula din spec, sectiunea
 * 8.7. Textul de aici e cel din eticheta; pictograma o alege [pictograStare].
 */
internal fun textStare(rand: RandIstoric): String {
    val ora = rand.confirmatLaOra
    val intarziere = rand.intarziereMinute ?: 0L

    return when {
        rand.stare == StareDoza.LUATA && ora != null && intarziere >= PRAG_INTARZIERE_MINUTE ->
            "Luat la ${oraScurta(ora)}, cu $intarziere min întârziere"
        rand.stare == StareDoza.LUATA && ora != null -> "Luat la ${oraScurta(ora)}"
        rand.stare == StareDoza.LUATA -> "Luat"
        rand.stare == StareDoza.SARITA -> "Sărit"
        rand.trecuta -> "Restanță"
        else -> "În așteptare"
    }
}

/** Tonul etichetei de stare: verde pentru luat, galben pentru sarit, rosu pentru restanta. */
private fun tonStare(rand: RandIstoric): Ton = when {
    rand.stare == StareDoza.LUATA -> Ton.SUCCES
    rand.stare == StareDoza.SARITA -> Ton.AVERTIZARE
    rand.trecuta -> Ton.EROARE
    else -> Ton.NEUTRU
}

private fun pictograStare(rand: RandIstoric): ImageVector = when {
    rand.stare == StareDoza.LUATA -> Icons.Rounded.Check
    rand.stare == StareDoza.SARITA -> Icons.Rounded.Close
    rand.trecuta -> Icons.Rounded.Warning
    else -> Pictograme.Ceas
}

/**
 * Propozitii, nu un tabel de cifre. Cea de-a treia e singura actionabila: un
 * medicament ratat sistematic arata o ora prost aleasa, nu lipsa de disciplina.
 */
internal fun textStatistici(statistici: StatisticiIstoric): List<String> {
    // „Nu există doze" ar contrazice lista de dedesubt, care poate avea doze de
    // azi neajunse încă la rând. Statisticile privesc doar ce a trecut.
    if (statistici.trecute == 0) return listOf("Încă nu există doze trecute în intervalul ales.")

    val linii = mutableListOf<String>()

    statistici.aderenta?.let {
        linii += "Aderență: ${caProcent(it)}% — ${dozeLuateDin(statistici.luate, statistici.trecute)}"
    }
    statistici.intarziereMedieMinute?.let { linii += "Întârziere medie: $it min" }
    statistici.celMaiRatat?.let { linii += "Cel mai des ratat: $it" }

    return linii
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcranIstoric(
    stare: StareIstoric,
    azi: LocalDate,
    laPersoana: (String?) -> Unit,
    laInterval: (Int) -> Unit,
    laInapoi: (() -> Unit)? = null,
    laRaport: (() -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Cu sageata, cand ecranul e deschis dintr-o fisa; fara, cand e fila din
        // bara de jos si nu exista un „inapoi".
        AntetEcran(titlu = stringResource(R.string.nav_istoric), laInapoi = laInapoi)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (stare.persoane.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PastilaFiltru(
                        text = stringResource(R.string.istoric_toate_persoanele),
                        selectata = stare.persoanaFiltrata == null,
                        laApasare = { laPersoana(null) },
                    )
                    stare.persoane.forEach { persoana ->
                        PastilaFiltru(
                            text = persoana.nume,
                            selectata = stare.persoanaFiltrata == persoana.id,
                            laApasare = { laPersoana(persoana.id) },
                        )
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                INTERVALE.forEach { zile ->
                    PastilaFiltru(
                        text = stringResource(R.string.istoric_interval, zile),
                        selectata = stare.zileInapoi == zile,
                        laApasare = { laInterval(zile) },
                    )
                }
            }

            CardMp {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    textStatistici(stare.statistici).forEach {
                        Text(it, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            if (laRaport != null) {
                // `persoanaPentruRaport`, nu `persoanaFiltrata`: cu o singura
                // persoana in gospodarie filtrul nici nu se deseneaza, deci
                // nimeni n-ar putea alege, iar mesajul de mai jos ar cere ceva
                // imposibil.
                if (stare.persoanaPentruRaport != null) {
                    ButonPrincipal(
                        text = stringResource(R.string.raport_buton),
                        laApasare = laRaport,
                        pictograma = Icons.Rounded.Share,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    // Un raport „pentru toata lumea" n-are sens la medic — fiecare
                    // pacient are propria hartie. De-asta lipsa persoanei nu ascunde
                    // butonul in tacere, ci spune ce lipseste.
                    Banner(
                        text = stringResource(R.string.raport_alege_persoana),
                        ton = Ton.NEUTRU,
                        pictograma = Icons.Rounded.Info,
                    )
                }
            }

            if (stare.zile.isEmpty()) {
                StareGoala(titlu = stringResource(R.string.istoric_gol))
            }

            stare.zile.forEach { (zi, randuri) ->
                TitluSectiune(ziRelativa(zi, azi))
                CardMp {
                    randuri.forEachIndexed { index, rand ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Rand(rand)
                    }
                }
            }
        }
    }
}

@Composable
private fun Rand(rand: RandIstoric) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PastilaPersoana(rand.initiala, rand.culoare, rand.numePersoana)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(rand.denumire, style = MaterialTheme.typography.bodyLarge)
            Text(
                rand.dozaText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Eticheta(
                text = textStare(rand),
                ton = tonStare(rand),
                pictograma = pictograStare(rand),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(oraScurta(rand.ora), style = MaterialTheme.typography.titleMedium)
    }
}
