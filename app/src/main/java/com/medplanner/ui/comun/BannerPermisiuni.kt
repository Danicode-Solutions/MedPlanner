package com.medplanner.ui.comun

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.medplanner.R

/**
 * Avertismentul „permisiuni lipsa", cu drumul spre configurare.
 *
 * Aceeasi componenta in Setari si pe ecranul Azi: o permisiune lipsa inseamna
 * alarme care nu suna, iar cine deschide aplicatia o prima data trebuie sa afle
 * asta chiar pe primul ecran, nu cautand prin Setari.
 */
@Composable
fun BannerPermisiuni(laConfigurare: () -> Unit, modifier: Modifier = Modifier) {
    Banner(
        text = stringResource(R.string.setari_avertisment_permisiuni),
        pictograma = Icons.Rounded.Warning,
        modifier = modifier,
        actiuni = {
            ButonSecundar(
                text = stringResource(R.string.configurare_titlu),
                laApasare = laConfigurare,
                ton = Ton.AVERTIZARE,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}
