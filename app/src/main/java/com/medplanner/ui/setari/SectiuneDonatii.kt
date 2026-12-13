package com.medplanner.ui.setari

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.medplanner.donatii.Disponibilitate
import com.medplanner.donatii.MesajDonatie
import com.medplanner.donatii.StareDonatii
import com.medplanner.ui.comun.ButonSecundar
import com.medplanner.ui.comun.ButonText
import com.medplanner.ui.comun.CardMp
import com.medplanner.ui.comun.TitluSectiune

/**
 * Cardul optional de sustinere. Preturile apar doar cand Google Play e disponibil;
 * cat timp se verifica nu desenam butoane, ca sa nu apara si sa dispara.
 * Mesajul "in asteptare" nu are buton de inchidere: dispare singur cand plata
 * nu mai e in asteptare.
 */
@Composable
fun SectiuneDonatii(
    stare: StareDonatii,
    laDonatie: (String) -> Unit,
    laInchidereMesaj: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TitluSectiune("Susține MedPlanner")
        CardMp {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "MedPlanner e gratuit și fără reclame. Dacă îți e de folos, poți " +
                        "susține dezvoltarea cu o donație prin Google Play. Donația nu deblochează nimic.",
                    style = MaterialTheme.typography.bodyMedium,
                )

                if (stare.aSustinut) {
                    Text(
                        text = "Ai susținut MedPlanner. Mulțumim!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                when (stare.disponibilitate) {
                    Disponibilitate.SE_VERIFICA -> Text(
                        text = "Se verifică Google Play…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Disponibilitate.INDISPONIBIL -> Text(
                        text = "Donațiile merg doar prin Google Play, care nu e disponibil acum pe acest telefon.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Disponibilitate.DISPONIBIL -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        stare.produse.forEach { produs ->
                            ButonSecundar(
                                text = "Donează ${produs.pret}",
                                laApasare = { laDonatie(produs.id) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // TalkBack anunta mesajul cand apare, fara sa-l caute omul. Zona
                // anuntata exista mereu (goala fara mesaj): un nod care abia apare
                // nu e anuntat, doar schimbarile dintr-o zona deja existenta.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    stare.mesaj?.let { mesaj ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when (mesaj) {
                                    MesajDonatie.MULTUMIM -> "Mulțumim pentru susținere!"
                                    MesajDonatie.IN_ASTEPTARE ->
                                        "Plata e în așteptare. Când se confirmă, îți mulțumim aici."
                                    MesajDonatie.EROARE -> "Plata nu s-a făcut. Poți încerca din nou."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            if (mesaj != MesajDonatie.IN_ASTEPTARE) {
                                ButonText(text = "Închide", laApasare = laInchidereMesaj)
                            }
                        }
                    }
                }
            }
        }
    }
}
