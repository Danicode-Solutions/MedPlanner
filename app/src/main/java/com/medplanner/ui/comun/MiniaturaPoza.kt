package com.medplanner.ui.comun

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.medplanner.data.poze.StocarePoze
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Acelasi tipar ca PunctDeIntrarePaza din LucratorPaza: un EntryPoint pentru
 * un compozabil care nu are ViewModel si deci nu poate primi StocarePoze prin
 * @Inject direct.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PunctDeIntrarePoze {
    fun stocarePoze(): StocarePoze
}

/**
 * Miniatura pozei cutiei, folosita in cardul de tratament din fisa persoanei.
 *
 * O poza lipsa nu strica ecranul. Fisierul poate lipsi din trei motive reale:
 * a venit prin sincronizare fara continut (sincronizarea pozelor abia in faza
 * 3C), a fost sters de utilizator din afara aplicatiei, sau s-a pierdut la o
 * restaurare partiala. In oricare caz, compozabilul nu deseneaza nimic — nici
 * chenar gol, nici pictograma de eroare. Un chenar gol ar arata a defect;
 * absenta arata a lipsa, ceea ce e.
 */
@Composable
fun MiniaturaPoza(cale: String?, descriere: String, dimensiune: Int = 48) {
    val context = LocalContext.current
    val stocare = remember {
        EntryPointAccessors
            .fromApplication(context.applicationContext, PunctDeIntrarePoze::class.java)
            .stocarePoze()
    }

    // runCatching: decodarea unui fisier corupt sau scris pe jumatate nu are
    // voie sa darame ecranul — o poza stricata e tot o poza lipsa, din
    // punctul de vedere al utilizatorului.
    val bitmap = remember(cale) {
        cale
            ?.takeIf { stocare.exista(it) }
            ?.let { runCatching { BitmapFactory.decodeFile(stocare.fisier(it).path) }.getOrNull() }
    }

    bitmap?.let { decodata ->
        Image(
            bitmap = decodata.asImageBitmap(),
            contentDescription = descriere,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(dimensiune.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
    }
}
