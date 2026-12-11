package com.medplanner.ui.comun

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable

/**
 * Bara de sus a ecranelor de detaliu: antetul teal cu sageata de intoarcere.
 *
 * Gestul de sistem functioneaza si fara ea, dar un ecran deschis prin atingere
 * are nevoie de un drum inapoi vizibil — mai ales pentru cineva care nu
 * cunoaste gesturile Android. Sageata poarta contentDescription „Înapoi"
 * pentru cititorul de ecran.
 */
@Composable
fun BaraCuInapoi(
    titlu: String,
    subtitlu: String? = null,
    actiuni: @Composable RowScope.() -> Unit = {},
    laInapoi: () -> Unit,
) {
    AntetEcran(
        titlu = titlu,
        subtitlu = subtitlu,
        laInapoi = laInapoi,
        actiuni = actiuni,
    )
}
