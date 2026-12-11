package com.medplanner.ui.azi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.medplanner.domain.dozare.RezultatGarda
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.oraScurta
import java.time.ZoneId

/**
 * Un tratament „la nevoie": nu are ore, deci nu are restante. Butonul e sub
 * text, pe toata latimea, ca sa incapa si la scala de font dubla.
 */
@Composable
fun CardLaNevoie(
    intrare: TratamentLaNevoie,
    laAmLuatAcum: () -> Unit,
) {
    val zona = ZoneId.systemDefault()

    CardMp {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(intrare.tratament.denumire, style = MaterialTheme.typography.titleMedium)
            Text(
                text = intrare.ultimaLuare
                    ?.let { "Ultima dată la ${oraScurta(it.atZone(zona).toLocalTime())}" }
                    ?: "Neluat astăzi",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ButonSecundar(
            text = "Am luat acum",
            laApasare = laAmLuatAcum,
            pictograma = Icons.Rounded.Add,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
        )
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
