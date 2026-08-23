package com.medplanner.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import com.medplanner.ui.azi.EcranAzi
import com.medplanner.ui.azi.ModelAzi
import java.time.LocalTime
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ActivitatePrincipala : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TemaMedPlanner {
                val navController = rememberNavController()
                Scaffold(
                    bottomBar = { BaraDeJos(navController) },
                ) { padding ->
                    NavHost(
                        navController = navController,
                        startDestination = Destinatie.AZI.ruta,
                        modifier = Modifier.padding(padding),
                    ) {
                        composable(Destinatie.AZI.ruta) {
                            val model: ModelAzi = hiltViewModel()
                            val stare by model.stare.collectAsState()
                            EcranAzi(
                                stare = stare,
                                oraCurenta = LocalTime.now(),
                                laApasareDoza = { /* panoul de confirmare, Task 4 */ },
                                laFiltrare = model::filtreazaPersoana,
                            )
                        }
                        // Restul ecranelor se completeaza in task-urile urmatoare.
                        composable(Destinatie.PERSOANE.ruta) { Substituent("Persoane") }
                        composable(Destinatie.SETARI.ruta) { Substituent("Setări") }
                        composable(Rute.FISA_PERSOANA) { Substituent("Fișa persoanei") }
                        composable(Rute.ASISTENT_NOU) { Substituent("Tratament nou") }
                        composable(Rute.ASISTENT_EDITARE) { Substituent("Editare tratament") }
                    }
                }
            }
        }
    }
}

@Composable
private fun BaraDeJos(navController: NavHostController) {
    val intrare by navController.currentBackStackEntryAsState()
    val rutaCurenta = intrare?.destination?.route

    NavigationBar {
        Destinatie.entries.forEach { destinatie ->
            val eticheta = stringResource(destinatie.eticheta)
            NavigationBarItem(
                selected = rutaCurenta == destinatie.ruta,
                onClick = {
                    navController.navigate(destinatie.ruta) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = {
                    Text(
                        text = destinatie.simbol,
                        modifier = Modifier.semantics { contentDescription = eticheta },
                    )
                },
                label = { Text(eticheta) },
                alwaysShowLabel = true,
            )
        }
    }
}

@Composable
private fun Substituent(nume: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(nume)
    }
}
