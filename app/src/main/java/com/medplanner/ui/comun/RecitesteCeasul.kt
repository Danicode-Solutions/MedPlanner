package com.medplanner.ui.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/**
 * Cheama [reciteste] la fiecare revenire pe ecran si apoi la fiecare minut fix,
 * cat ecranul e in fata.
 *
 * Un model de ecran traieste cat intrarea din stiva de navigare — ore sau zile.
 * Fara asta, „acum"-ul lui ramane cel de la deschidere: o doza luata dupa aceea
 * sau trecerea miezului noptii nu s-ar vedea pana la inchiderea ecranului.
 */
@Composable
fun RecitesteCeasul(reciteste: () -> Unit) {
    val ciclu = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(ciclu) {
        ciclu.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                reciteste()
                delay(60_000L - System.currentTimeMillis() % 60_000L)
            }
        }
    }
}
