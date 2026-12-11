package com.medplanner.ui.alarma

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.alarm.ContinutAlarma
import com.medplanner.data.poze.StocarePoze
import com.medplanner.ui.comun.AntetEcran
import com.medplanner.ui.comun.ButonPrincipal
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.ButonText
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.Pictograme
import com.medplanner.ui.comun.Ton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Ecranul care apare peste ecranul blocat.
 *
 * Butoanele au minim 56dp, peste minimul de accesibilitate de 48dp: se apasa pe
 * intuneric, de cineva pe jumatate treaz. Textul foloseste stiluri mari si
 * lasa continutul sa curga vertical, ca sa nu se rupa la scala de font 200%.
 */
@Composable
fun EcranAlarma(
    continut: ContinutAlarma,
    amanari: List<Int>,
    laAmLuatTot: () -> Unit,
    laAmanare: (Int) -> Unit,
    laSarPeste: () -> Unit,
    laConfirmareIndividuala: (String) -> Unit,
) {
    // Pe un ecran scund — telefon culcat — zona fixa de jos ar lua tot locul,
    // iar butoanele ei ar iesi taiate din ecran, fara derulare. Atunci totul
    // deruleaza impreuna, ca nimic sa nu ramana de neatins.
    // Inaltimea se socoteste cu scala de font: la 200%, un ecran de 600dp are loc
    // cat unul de 300dp la text normal, iar zona fixa ar manca tot locul.
    val configuratie = LocalConfiguration.current
    val actiuniFixe = configuratie.screenHeightDp / configuratie.fontScale >= INALTIME_MINIMA_ACTIUNI_FIXE_DP
    val derulareComuna = if (actiuniFixe) Modifier else Modifier.verticalScroll(rememberScrollState())

    Column(modifier = Modifier.fillMaxSize().then(derulareComuna)) {
        // Pe un ecran obisnuit, antetul ramane fix sus si deruleaza doar
        // continutul de sub el.
        // Titlu mare: ecranul se citeste noaptea, de cineva pe jumatate treaz.
        AntetEcran(titlu = continut.titlu, stilTitlu = MaterialTheme.typography.headlineLarge)

        Column(
            modifier = Modifier
                .then(
                    if (actiuniFixe) {
                        Modifier.weight(1f).verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    }
                )
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            continut.randuri.forEachIndexed { index, rand ->
                CardMp {
                    // Textul (persoana, medicament, doza) primul: la font mare pe
                    // un ecran scund, poza ar putea impinge numele din vedere.
                    Text(
                        text = rand.text,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    )

                    // Mare, nu miniatura. Cineva pe jumatate treaz, la 3
                    // dimineata, cu patru cutii albe pe noptiera, trebuie sa vada
                    // CARE. O miniatura de 48dp n-ar ajuta cu nimic acolo.
                    PozaMare(cale = rand.pozaCale, descriere = rand.text)

                    if (continut.dozaIds.size > 1) {
                        val amLuatDespre = stringResource(R.string.alarma_am_luat) + " " + rand.text
                        ButonSecundar(
                            text = stringResource(R.string.alarma_am_luat),
                            laApasare = { laConfirmareIndividuala(continut.dozaIds[index]) },
                            pictograma = Icons.Rounded.Check,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = amLuatDespre },
                        )
                    }
                }
            }
        }

        // Pe un ecran obisnuit, actiunile stau fixe jos, in afara zonei care
        // deruleaza: la font dublu sau cu multe doze, pozele si textul pot
        // depasi ecranul, dar „Am luat", „Amână" si „Sar peste" raman sub
        // deget. Cine e pe jumatate treaz nu deruleaza ca sa le caute. Doar pe
        // un ecran scund (sub pragul de mai sus) deruleaza si ele.
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ButonPrincipal(
                text = stringResource(
                    if (continut.dozaIds.size > 1) R.string.alarma_am_luat_tot else R.string.alarma_am_luat
                ),
                laApasare = laAmLuatTot,
                pictograma = Icons.Rounded.Check,
                mare = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Alaturate, nu una sub alta: zona fixa de jos trebuie sa ramana
            // scunda, ca poza cutiei sa aiba loc deasupra. Un text rupt pe doua
            // randuri intr-un buton de 56dp se citeste la fel de bine.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                amanari.forEach { minute ->
                    ButonSecundar(
                        text = stringResource(R.string.alarma_amana, minute),
                        laApasare = { laAmanare(minute) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                    )
                }
            }

            ButonText(
                text = stringResource(R.string.alarma_sar_peste),
                laApasare = laSarPeste,
                pictograma = Pictograme.Sarit,
                ton = Ton.NEUTRU,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            )
        }
    }
}

/** Sub atata inaltime de ecran, actiunile nu mai stau fixe jos, ci deruleaza cu restul. */
private const val INALTIME_MINIMA_ACTIUNI_FIXE_DP = 520

/**
 * Poza cutiei, mare — nu miniatura — sub textul randului.
 *
 * Fara fisier, nu deseneaza nimic: nici chenar, nici pictograma de eroare.
 * Motivul e concret: `pozaCale` se sincronizeaza deja ca orice camp de
 * tratament, dar fisierul nu — al doilea telefon poate primi o cale catre un
 * fisier pe care nu-l are (asteapta 3C). Absenta arata a lipsa, nu a defect.
 *
 * Decodarea se face pe `Dispatchers.IO`, ca sa nu blocheze afisarea alarmei:
 * primul cadru se deseneaza fara poza, iar imaginea apare cand e gata.
 */
@Composable
private fun PozaMare(cale: String?, descriere: String) {
    if (cale == null) return

    val context = LocalContext.current
    val stocare = remember(context) { StocarePoze(context.applicationContext) }
    var bitmap by remember(cale) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(cale, stocare) {
        bitmap = withContext(Dispatchers.IO) {
            if (!stocare.exista(cale)) return@withContext null
            runCatching { BitmapFactory.decodeFile(stocare.fisier(cale).path) }.getOrNull()
        }
    }

    bitmap?.let { poza ->
        Spacer(Modifier.heightIn(min = 8.dp))
        Image(
            bitmap = poza.asImageBitmap(),
            contentDescription = descriere,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.heightIn(min = 12.dp))
    }
}
