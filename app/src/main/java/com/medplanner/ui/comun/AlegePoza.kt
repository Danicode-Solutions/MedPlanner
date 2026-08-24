package com.medplanner.ui.comun

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.medplanner.R
import com.medplanner.data.poze.StocarePoze
import java.io.File

/**
 * Alegerea pozei cutiei — camera sau galerie, fara nicio permisiune noua.
 *
 * `TakePicture` intoarce doar un `Boolean`: fisierul e cel pe care i l-am dat
 * prin `uriCaptura`, obtinut de la acelasi `FileProvider` care serveste si
 * trimiterea raportului (vezi `GenerarePdf`). `PickVisualMedia` e selectorul
 * de sistem pentru galerie — la fel, nicio permisiune de stocare.
 *
 * Poza noua NU se salveaza aici: `laPozaNoua` primeste doar URI-ul, iar
 * redimensionarea si scrierea in `photos/` se intampla in modelul ecranului,
 * prin `StocarePoze.salveaza`. Poza deja aleasa se deseneaza local, mai jos —
 * nu prin `MiniaturaPoza`, care e lucrul altui task, in paralel.
 */
@Composable
fun AlegePoza(
    pozaCale: String?,
    laPozaNoua: (Uri) -> Unit,
    laStergere: () -> Unit,
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.poza_titlu), style = MaterialTheme.typography.titleSmall)
        Text(
            text = stringResource(R.string.poza_explicatie),
            style = MaterialTheme.typography.bodySmall,
        )

        if (pozaCale != null) {
            PozaAleasa(context, pozaCale)
        }

        // URI-ul capturii se construieste la apasarea butonului, nu la compunere.
        // Altfel am crea folderul si am cere providerului un URI si pentru cine
        // deschide asistentul fara sa se atinga vreodata de camera.
        var uriCaptura by remember { mutableStateOf<Uri?>(null) }

        val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { reusit ->
            uriCaptura?.let { if (reusit) laPozaNoua(it) }
        }
        val galerie = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri -> uri?.let(laPozaNoua) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    // Fisierul temporar in care scrie camera, prin acelasi
                    // FileProvider ca trimiterea raportului. Sta in photos/ —
                    // calea "poze" din cai_fisiere.xml — nu in cache, fiindca
                    // acolo scrie direct aplicatia de camera, printr-un URI de
                    // continut. Ramane nereferit de niciun tratament, deci
                    // CuratatorPoze il strange la urmatoarea pornire.
                    val fisier = File(
                        File(context.filesDir, StocarePoze.SUBFOLDER).apply { mkdirs() },
                        StocarePoze.CAPTURA_TEMPORARA,
                    )
                    runCatching {
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fisiere",
                            fisier,
                        )
                    }.onSuccess {
                        uriCaptura = it
                        camera.launch(it)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.poza_fa)) }
            OutlinedButton(
                onClick = {
                    galerie.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.poza_alege)) }
        }

        // Butonul apare doar cand exista o poza de sters.
        if (pozaCale != null) {
            TextButton(onClick = laStergere, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.poza_sterge))
            }
        }
    }
}

/**
 * Poza aleasa, sau textul care spune ca lipseste.
 *
 * Calea poate veni prin sincronizare de pe alt telefon, fara fisier — cazul pe
 * care 3C il va aduce, sau poate fi un fisier sters intre timp din afara
 * aplicatiei. Un chenar gol ar arata a defect; textul spune exact ce s-a
 * intamplat, ca utilizatorul sa stie ca trebuie sa aleaga alta poza.
 */
@Composable
private fun PozaAleasa(context: Context, cale: String) {
    // Reconstruit din numele simplu, nu concatenat: calea vine din baza, care
    // vine din sincronizare — nu e input de incredere (aceeasi regula ca in
    // StocarePoze.fisier).
    val fisier = remember(cale) {
        File(File(context.filesDir, StocarePoze.SUBFOLDER), File(cale).name)
    }
    val bitmap = remember(cale) {
        if (fisier.exists()) BitmapFactory.decodeFile(fisier.path) else null
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 160.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
    } else {
        Text(stringResource(R.string.poza_lipsa), style = MaterialTheme.typography.bodyMedium)
    }
}
