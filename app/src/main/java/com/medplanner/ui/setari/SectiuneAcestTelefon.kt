package com.medplanner.ui.setari

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.TitluSectiune

data class StareAcestTelefon(
    val nume: String = "Acest telefon",
    val esteIngrijitor: Boolean = false,
    val alteDispozitive: List<String> = emptyList(),
)

@Composable
fun SectiuneAcestTelefon(
    stare: StareAcestTelefon,
    laNume: (String) -> Unit,
    laIngrijitor: (Boolean) -> Unit,
) {
    var nume by remember(stare.nume) { mutableStateOf(stare.nume) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TitluSectiune(stringResource(R.string.telefon_titlu))
        CardMp {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = nume,
            onValueChange = { nume = it },
            label = { Text(stringResource(R.string.telefon_nume)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                // Salvare la iesirea din camp, nu la fiecare tasta: fiecare
                // scriere stampileaza modificatLa si pleaca la sincronizare.
                .onFocusChanged { stareFocus ->
                    if (!stareFocus.isFocused && nume != stare.nume && nume.isNotBlank()) {
                        laNume(nume)
                    }
                },
        )

        // Randul intreg e clicabil, nu doar comutatorul: tinta trebuie sa
        // depaseasca 48dp pentru cineva cu degete tremurande.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { laIngrijitor(!stare.esteIngrijitor) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Switch(checked = stare.esteIngrijitor, onCheckedChange = { laIngrijitor(it) })
            Text(
                text = stringResource(R.string.telefon_ingrijitor),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
        }

        // Cineva care bifeaza trebuie sa stie ca nu-si pierde alarmele lui —
        // altfel comutatorul e o loterie.
        Text(
            text = stringResource(R.string.telefon_ingrijitor_explicatie),
            style = MaterialTheme.typography.bodyMedium,
        )

        Text(
            text = if (stare.alteDispozitive.isEmpty()) {
                stringResource(R.string.telefon_singur)
            } else {
                stringResource(R.string.telefon_altele, stare.alteDispozitive.joinToString(", "))
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        }
        }
    }
}
