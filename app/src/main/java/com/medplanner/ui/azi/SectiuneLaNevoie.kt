package com.medplanner.ui.azi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.medplanner.domain.dozare.RezultatGarda
import com.medplanner.ui.comun.oraScurta
import java.time.ZoneId

@Composable
fun CardLaNevoie(
    intrare: TratamentLaNevoie,
    laAmLuatAcum: () -> Unit,
) {
    val zona = ZoneId.systemDefault()

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(intrare.tratament.denumire, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = intrare.ultimaLuare
                        ?.let { "Ultima dată la ${oraScurta(it.atZone(zona).toLocalTime())}" }
                        ?: "Neluat astăzi",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            FilledTonalButton(
                onClick = laAmLuatAcum,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Am luat acum")
            }
        }
    }
}

/**
 * Textul avertismentului. Formulat ca informare, nu ca refuz — doza s-a
 * inregistrat deja.
 */
fun textAvertisment(rezultat: RezultatGarda): String = when (rezultat) {
    is RezultatGarda.Permis -> ""
    is RezultatGarda.PreaDevreme -> {
        val ore = rezultat.minuteRamase / 60
        val minute = rezultat.minuteRamase % 60
        val cat = if (ore > 0) "$ore h $minute min" else "$minute min"
        "Am notat doza. Intervalul minim recomandat mai avea $cat."
    }
    is RezultatGarda.MaximAtins ->
        "Am notat doza. Ai depășit maximul recomandat de ${rezultat.maxim} pe zi."
}
