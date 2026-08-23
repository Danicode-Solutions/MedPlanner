package com.medplanner.ui.comun

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Cerc colorat cu initiala scrisa in el.
 *
 * Culoarea singura nu identifica persoana — spec sectiunea 8.7. Initiala e
 * informatia care ramane cand culorile nu se disting.
 */
@Composable
fun PastilaPersoana(
    initiala: String,
    culoare: Int,
    nume: String,
    modifier: Modifier = Modifier,
    dimensiune: Int = 36,
) {
    val fundal = Color(culoare)
    val textPeFundal = if (fundal.luminance() > 0.5f) Color.Black else Color.White

    Box(
        modifier = modifier
            .size(dimensiune.dp)
            .clip(CircleShape)
            .background(fundal)
            .semantics { contentDescription = nume },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initiala,
            color = textPeFundal,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
