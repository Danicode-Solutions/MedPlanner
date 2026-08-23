package com.medplanner.ui.tratament

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController

@Composable
fun RutaAsistent(
    navController: NavHostController,
    model: ModelAsistent = hiltViewModel(),
) {
    val stare by model.stare.collectAsState()
    val persoane by model.persoane.collectAsState()
    val probleme by model.probleme.collectAsState()
    val areIstoric by model.areIstoric.collectAsState()

    EcranAsistent(
        stare = stare,
        persoane = persoane,
        probleme = probleme,
        areIstoric = areIstoric,
        previzualizare = model::previzualizare,
        laActualizare = model::actualizeaza,
        laPas = model::mergiLa,
        laInainte = model::inainte,
        laInapoi = model::inapoi,
        laSalvare = { model.salveaza { navController.popBackStack() } },
        laInchidere = { navController.popBackStack() },
    )
}
