package com.medplanner.ui.alarma

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.alarm.ContinutAlarma
import com.medplanner.data.poze.StocarePoze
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(continut.titlu, style = MaterialTheme.typography.headlineLarge)

        continut.randuri.forEachIndexed { index, rand ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Mare, nu miniatura. Cineva pe jumatate treaz, la 3
                    // dimineata, cu patru cutii albe pe noptiera, trebuie sa vada
                    // CARE. O miniatura de 48dp n-ar ajuta cu nimic acolo.
                    PozaMare(cale = rand.pozaCale, descriere = rand.text)

                    Row(
                        modifier = Modifier.heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = rand.text,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (continut.dozaIds.size > 1) {
                            TextButton(
                                onClick = { laConfirmareIndividuala(continut.dozaIds[index]) },
                                modifier = Modifier.heightIn(min = 56.dp),
                            ) {
                                Text(stringResource(R.string.alarma_am_luat))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.heightIn(min = 24.dp))

        Button(
            onClick = laAmLuatTot,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp),
        ) {
            Text(
                text = stringResource(
                    if (continut.dozaIds.size > 1) R.string.alarma_am_luat_tot else R.string.alarma_am_luat
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            amanari.forEach { minute ->
                OutlinedButton(
                    onClick = { laAmanare(minute) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.alarma_amana, minute))
                }
            }
        }

        TextButton(
            onClick = laSarPeste,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.alarma_sar_peste))
        }
    }
}

/**
 * Poza cutiei, mare — nu miniatura — deasupra textului randului.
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
