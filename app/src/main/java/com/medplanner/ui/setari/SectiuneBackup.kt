package com.medplanner.ui.setari

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import java.time.LocalDate

/**
 * ISO, spre deosebire de datele de pe ecrane: fisierele se aseaza in ordine
 * cronologica in orice manager de fisiere.
 */
internal fun numeArhiva(zi: LocalDate): String = "medplanner-$zi.zip"

@Composable
fun SectiuneBackup(
    stare: StareBackup,
    numeFisier: String,
    laExport: (Uri) -> Unit,
    laRestaurare: (Uri) -> Unit,
    laInchidereMesaj: () -> Unit,
) {
    var confirmaRestaurarea by remember { mutableStateOf(false) }

    // Storage Access Framework: utilizatorul alege locul, in dialogul de sistem.
    // Nicio permisiune de stocare.
    val alegeUndeSalvez = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(laExport) }

    val alegeCeRestaurez = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(laRestaurare) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.backup_titlu), style = MaterialTheme.typography.titleLarge)
        Text(
            text = stringResource(R.string.backup_explicatie),
            style = MaterialTheme.typography.bodyMedium,
        )

        OutlinedButton(
            onClick = { alegeUndeSalvez.launch(numeFisier) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.backup_salveaza)) }

        OutlinedButton(
            onClick = { confirmaRestaurarea = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.backup_restaureaza)) }

        when (stare) {
            is StareBackup.InLucru -> Text(
                text = stringResource(R.string.backup_in_lucru),
                style = MaterialTheme.typography.bodyMedium,
            )
            is StareBackup.Gata -> Mesaj(stare.mesaj, laInchidereMesaj)
            // Semn text, nu doar culoare — regula din spec, sectiunea 8.7.
            is StareBackup.Esuat -> Mesaj("! " + stare.mesaj, laInchidereMesaj)
            StareBackup.Inactiv -> Unit
        }
    }

    if (confirmaRestaurarea) {
        AlertDialog(
            onDismissRequest = { confirmaRestaurarea = false },
            title = { Text(stringResource(R.string.backup_avertisment_titlu)) },
            text = { Text(stringResource(R.string.backup_avertisment)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmaRestaurarea = false
                    alegeCeRestaurez.launch(arrayOf("application/zip"))
                }) { Text(stringResource(R.string.backup_confirma)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmaRestaurarea = false }) {
                    Text(stringResource(R.string.confirmare_renunta))
                }
            },
        )
    }
}

@Composable
private fun Mesaj(text: String, laInchidere: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = laInchidere, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.backup_am_inteles))
        }
    }
}
