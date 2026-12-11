package com.medplanner.ui.setari

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.ui.comun.Banner
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.ButonText
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.TitluSectiune
import com.medplanner.ui.comun.Ton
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
        TitluSectiune(stringResource(R.string.backup_titlu))
        CardMp {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.backup_explicatie),
                    style = MaterialTheme.typography.bodyMedium,
                )

                ButonSecundar(
                    text = stringResource(R.string.backup_salveaza),
                    laApasare = { alegeUndeSalvez.launch(numeFisier) },
                    modifier = Modifier.fillMaxWidth(),
                )

                // Restaurarea inlocuieste tot ce e in aplicatie, deci are tonul
                // actiunilor periculoase.
                ButonSecundar(
                    text = stringResource(R.string.backup_restaureaza),
                    laApasare = { confirmaRestaurarea = true },
                    ton = Ton.EROARE,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (stare is StareBackup.InLucru) {
                    Text(
                        text = stringResource(R.string.backup_in_lucru),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        when (stare) {
            is StareBackup.Gata -> Mesaj(stare.mesaj, Ton.SUCCES, Icons.Rounded.Check, laInchidereMesaj)
            // Pictograma si tonul insotesc textul, nu il inlocuiesc — regula din
            // spec, sectiunea 8.7.
            is StareBackup.Esuat -> Mesaj(stare.mesaj, Ton.EROARE, Icons.Rounded.Warning, laInchidereMesaj)
            is StareBackup.InLucru, StareBackup.Inactiv -> Unit
        }
    }

    if (confirmaRestaurarea) {
        AlertDialog(
            onDismissRequest = { confirmaRestaurarea = false },
            title = { Text(stringResource(R.string.backup_avertisment_titlu)) },
            text = { Text(stringResource(R.string.backup_avertisment)) },
            confirmButton = {
                ButonText(
                    text = stringResource(R.string.backup_confirma),
                    laApasare = {
                        confirmaRestaurarea = false
                        alegeCeRestaurez.launch(arrayOf("application/zip"))
                    },
                    ton = Ton.EROARE,
                )
            },
            dismissButton = {
                ButonText(
                    text = stringResource(R.string.confirmare_renunta),
                    laApasare = { confirmaRestaurarea = false },
                )
            },
        )
    }
}

@Composable
private fun Mesaj(text: String, ton: Ton, pictograma: ImageVector, laInchidere: () -> Unit) {
    Banner(
        text = text,
        ton = ton,
        pictograma = pictograma,
        actiuni = {
            ButonText(
                text = stringResource(R.string.backup_am_inteles),
                laApasare = laInchidere,
                ton = if (ton == Ton.EROARE) Ton.EROARE else Ton.PRINCIPAL,
            )
        },
    )
}
