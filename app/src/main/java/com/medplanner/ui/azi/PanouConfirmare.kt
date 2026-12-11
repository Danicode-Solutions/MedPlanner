package com.medplanner.ui.azi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.ui.comun.Banner
import com.medplanner.ui.comun.ButonPrincipal
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.ButonText
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.comun.Pictograme
import com.medplanner.ui.comun.Ton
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

    ModalBottomSheet(
        onDismissRequest = laInchidere,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        // Panoul deruleaza: la font dublu, pe un telefon mic, butoanele nu mai
        // incap toate, iar „Sar peste" ar ramane taiat jos, de neatins.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PastilaPersoana(doza.initiala, doza.culoare, doza.numePersoana, dimensiune = 44)
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = doza.denumire, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${doza.numePersoana} · ${doza.dozaText} · " +
                            oraScurta(doza.doza.programatLocal.toLocalTime()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ButonPrincipal(
                text = stringResource(R.string.alarma_am_luat),
                laApasare = laAmLuat,
                pictograma = Icons.Rounded.Check,
                mare = true,
                modifier = Modifier.fillMaxWidth(),
            )

            ButonSecundar(
                text = stringResource(R.string.confirmare_alta_ora),
                laApasare = { alegeOra = true },
                pictograma = Pictograme.Ceas,
                mare = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // La font mare, doua butoane alaturate isi rup cuvintele („Amân/ă");
            // atunci stau unul sub altul, pe toata latimea.
            if (LocalDensity.current.fontScale > 1.3f) {
                amanari.forEach { minute ->
                    ButonSecundar(
                        text = stringResource(R.string.alarma_amana, minute),
                        laApasare = { laAmanare(minute) },
                        mare = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    amanari.forEach { minute ->
                        ButonSecundar(
                            text = stringResource(R.string.alarma_amana, minute),
                            laApasare = { laAmanare(minute) },
                            mare = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            ButonText(
                text = stringResource(R.string.alarma_sar_peste),
                laApasare = laSarPeste,
                pictograma = Pictograme.Sarit,
                ton = Ton.NEUTRU,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            )
        }
    }

    if (alegeOra) {
        val stareOra = rememberTimePickerState(
            initialHour = doza.doza.programatLocal.hour,
            initialMinute = doza.doza.programatLocal.minute,
            is24Hour = true,
        )
        val inchideDialogul = {
            alegeOra = false
            eroare = null
        }
        AlertDialog(
            onDismissRequest = inchideDialogul,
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
                TextButton(onClick = inchideDialogul) {
                    Text(stringResource(R.string.confirmare_renunta))
                }
            },
            text = {
                // Refuzul apare in dialog, deasupra ceasului: sub dialog, in
                // panou, ar fi acoperit si apasarea ar parea sa nu faca nimic.
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    eroare?.let {
                        Banner(text = it, ton = Ton.EROARE)
                    }
                    TimePicker(state = stareOra)
                }
            },
        )
    }
}
