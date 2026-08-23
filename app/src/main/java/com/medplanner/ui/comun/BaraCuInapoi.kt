package com.medplanner.ui.comun

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Bara de sus a ecranelor de detaliu.
 *
 * Gestul de sistem functioneaza si fara ea, dar un ecran deschis prin atingere
 * are nevoie de un drum inapoi vizibil — mai ales pentru cineva care nu
 * cunoaste gesturile Android.
 *
 * Sageata e text, ca restul simbolurilor din aplicatie, si poarta
 * contentDescription pentru cititorul de ecran.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BaraCuInapoi(
    titlu: String,
    laInapoi: () -> Unit,
) {
    TopAppBar(
        title = { Text(titlu, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            IconButton(
                onClick = laInapoi,
                modifier = Modifier
                    .semantics { contentDescription = "Înapoi" },
            ) {
                Text("←", style = MaterialTheme.typography.headlineSmall)
            }
        },
    )
}
