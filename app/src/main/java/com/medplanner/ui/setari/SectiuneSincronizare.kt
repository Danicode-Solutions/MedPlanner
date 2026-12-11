package com.medplanner.ui.setari

import androidx.compose.foundation.layout.Arrangement
import com.medplanner.domain.prezentare.cuNumar
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.ui.comun.Banner
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.TitluSectiune
import com.medplanner.ui.comun.Ton

data class StareEcranSincronizare(
    val ultimaRunda: Long? = null,
    val deTrimis: Int = 0,
    val esec: String? = null,
    val inLucru: Boolean = false,
)

/**
 * „Acum trei ore" spune ceva; „1787509620891" nu spune nimic.
 *
 * Pragurile sunt grosiere deliberat: nimeni n-are nevoie de secunde, iar
 * intrebarea reala e „e proaspat sau nu".
 */
internal fun textUltimaSincronizare(ultimaRunda: Long?, acum: Long): String {
    if (ultimaRunda == null) return "Nu s-a sincronizat încă niciodată."

    val minute = (acum - ultimaRunda) / 60_000L
    return when {
        minute < 1L -> "Sincronizat acum câteva secunde."
        minute < 60L -> "Sincronizat acum $minute min."
        minute < 60L * 24L -> "Sincronizat acum ${minute / 60L} h."
        else -> "Sincronizat acum ${cuNumar((minute / (60L * 24L)).toInt(), "zi", "zile")}."
    }
}

/**
 * Sincronizarea care merge e invizibila. Cea care nu merge trebuie sa fie
 * vizibila, altfel cineva se bazeaza pe un al doilea telefon care nu s-a
 * actualizat de trei zile.
 */
@Composable
fun SectiuneSincronizare(
    stare: StareEcranSincronizare,
    laSincronizareAcum: () -> Unit,
    acum: Long = System.currentTimeMillis(),
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TitluSectiune(stringResource(R.string.sincronizare_titlu))
        CardMp {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sincronizare_explicatie),
                    style = MaterialTheme.typography.bodyMedium,
                )

                Text(
                    text = textUltimaSincronizare(stare.ultimaRunda, acum),
                    style = MaterialTheme.typography.bodyLarge,
                )

                if (stare.deTrimis > 0) {
                    Text(
                        text = stringResource(
                            R.string.sincronizare_de_trimis,
                            cuNumar(stare.deTrimis, "modificare", "modificări"),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                if (stare.inLucru) {
                    Text(
                        stringResource(R.string.backup_in_lucru),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                ButonSecundar(
                    text = stringResource(R.string.sincronizare_acum),
                    laApasare = laSincronizareAcum,
                    pictograma = Icons.Rounded.Refresh,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        stare.esec?.let {
            // Pictograma si tonul insotesc textul, nu il inlocuiesc — regula din
            // spec, sectiunea 8.7.
            Banner(
                text = "Ultima încercare a eșuat: $it",
                ton = Ton.EROARE,
                pictograma = Icons.Rounded.Warning,
            )
        }
    }
}
