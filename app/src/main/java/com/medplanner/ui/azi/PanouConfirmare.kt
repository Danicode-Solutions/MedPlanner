package com.medplanner.ui.azi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.ui.comun.oraScurta
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanouConfirmare(
    doza: DozaCuContext,
    amanari: List<Int>,
    laInchidere: () -> Unit,
    laAmLuat: () -> Unit,
    laAmLuatLaOra: (LocalTime) -> RezultatConfirmare,
    laAmanare: (Int) -> Unit,
    laSarPeste: () -> Unit,
) {
    var alegeOra by remember { mutableStateOf(false) }
    var eroare by remember { mutableStateOf<String?>(null) }
    val mesajOraInViitor = stringResource(R.string.confirmare_ora_in_viitor)

    ModalBottomSheet(onDismissRequest = laInchidere) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "${doza.numePersoana} — ${doza.denumire}",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "${doza.dozaText} · ${oraScurta(doza.doza.programatLocal.toLocalTime())}",
                style = MaterialTheme.typography.bodyLarge,
            )

            eroare?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = laAmLuat,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp),
            ) {
                Text(stringResource(R.string.alarma_am_luat), style = MaterialTheme.typography.titleLarge)
            }

            OutlinedButton(
                onClick = { alegeOra = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.confirmare_alta_ora))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                amanari.forEach { minute ->
                    OutlinedButton(
                        onClick = { laAmanare(minute) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                    ) {
                        Text(stringResource(R.string.alarma_amana, minute))
                    }
                }
            }

            TextButton(
                onClick = laSarPeste,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.alarma_sar_peste))
            }
        }
    }

    if (alegeOra) {
        val stareOra = rememberTimePickerState(
            initialHour = doza.doza.programatLocal.hour,
            initialMinute = doza.doza.programatLocal.minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { alegeOra = false },
            confirmButton = {
                TextButton(onClick = {
                    val aleasa = LocalTime.of(stareOra.hour, stareOra.minute)
                    when (laAmLuatLaOra(aleasa)) {
                        RezultatConfirmare.Reusit -> {
                            alegeOra = false
                            eroare = null
                        }
                        // Refuzul se spune, nu se ascunde prin dezactivarea butonului.
                        RezultatConfirmare.OraInViitor -> eroare = mesajOraInViitor
                    }
                }) {
                    Text(stringResource(R.string.confirmare_alege))
                }
            },
            dismissButton = {
                TextButton(onClick = { alegeOra = false }) {
                    Text(stringResource(R.string.confirmare_renunta))
                }
            },
            text = { TimePicker(state = stareOra) },
        )
    }
}
