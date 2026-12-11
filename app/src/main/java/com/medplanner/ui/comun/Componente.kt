package com.medplanner.ui.comun

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.medplanner.ui.TemaMp

/**
 * Piesele comune ale designului, dupa standardul din eGestiune3. Un ecran nou
 * se construieste din ele, nu din componentele Material brute: asa raman
 * colturile, conturul si culorile la fel peste tot.
 */

/** Ce inseamna o culoare. Starea nu se transmite NICIODATA doar prin ton — mereu si prin text. */
enum class Ton { PRINCIPAL, SUCCES, AVERTIZARE, NEUTRU, EROARE }

private data class PerecheCulori(val fundal: Color, val text: Color)

@Composable
private fun culoriPentru(ton: Ton): PerecheCulori {
    val c = TemaMp.culori
    return when (ton) {
        Ton.PRINCIPAL -> PerecheCulori(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Ton.SUCCES -> PerecheCulori(c.succesFundal, c.succesText)
        Ton.AVERTIZARE -> PerecheCulori(c.avertizareFundal, c.avertizareText)
        Ton.NEUTRU -> PerecheCulori(c.neutruFundal, c.neutruText)
        Ton.EROARE -> PerecheCulori(c.eroareFundal, c.eroareText)
    }
}

/**
 * Fundalul unei activitati fara Scaffold (alarma, configurare, sanatate).
 *
 * Cu telefonul culcat, bara de navigatie si decupajul camerei stau pe
 * laterale. Continutul se fereste de ele, ca niciun buton sa nu ajunga sub
 * ele, unde nu se mai poate apasa.
 */
@Composable
fun FundalEcran(continut: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
            ),
        ) {
            continut()
        }
    }
}

/**
 * Antetul teal al fiecarui ecran. Se intinde si sub bara de stare (aplicatia
 * deseneaza de la margine la margine), deci isi adauga singur spatiul de sus.
 *
 * Cu [laInapoi], are sageata de intoarcere, cu descriere pentru cititorul de
 * ecran. [continut] apare sub titlu, tot pe fundal teal — bara de progres de
 * pe ecranul Azi, de exemplu.
 */
@Composable
fun AntetEcran(
    titlu: String,
    modifier: Modifier = Modifier,
    subtitlu: String? = null,
    laInapoi: (() -> Unit)? = null,
    stilTitlu: TextStyle = MaterialTheme.typography.titleLarge,
    actiuni: @Composable RowScope.() -> Unit = {},
    continut: @Composable ColumnScope.() -> Unit = {},
) {
    val culori = TemaMp.culori
    Surface(
        color = culori.antet,
        contentColor = culori.peAntet,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(
                    start = if (laInapoi != null) 4.dp else 16.dp,
                    end = 8.dp,
                    top = 8.dp,
                    bottom = 12.dp,
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (laInapoi != null) {
                    IconButton(
                        onClick = laInapoi,
                        modifier = Modifier.semantics { contentDescription = "Înapoi" },
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    // Titlu pentru cititorul de ecran: navigarea pe titluri sare direct aici.
                    Text(
                        titlu,
                        style = stilTitlu,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (subtitlu != null) {
                        Text(
                            subtitlu,
                            style = MaterialTheme.typography.bodyMedium,
                            color = culori.peAntetSecundar,
                        )
                    }
                }
                actiuni()
            }
            // Gol, coloana nu ocupa nimic; fiecare piesa pusa aici isi aduce
            // singura spatiul de sus (vezi BaraProgresAntet).
            Column(
                modifier = Modifier.padding(
                    start = if (laInapoi != null) 12.dp else 0.dp,
                    end = 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                content = continut,
            )
        }
    }
}

/** Bara de progres de pe antet: alb pe teal. */
@Composable
fun BaraProgresAntet(fractie: Float, text: String, modifier: Modifier = Modifier) {
    val culori = TemaMp.culori
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LinearProgressIndicator(
            progress = { fractie.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 6.dp),
            color = culori.peAntet,
            trackColor = culori.peAntet.copy(alpha = 0.25f),
            strokeCap = StrokeCap.Round,
            // Bara plina, fara spatiu intre partea facuta si rest.
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = culori.peAntetSecundar)
    }
}

/**
 * Cardul alb cu contur fin. [evidentiat] coloreaza conturul — pentru doza care
 * urmeaza, de exemplu. Cu [laApasare], tot cardul e o tinta de atingere.
 */
@Composable
fun CardMp(
    modifier: Modifier = Modifier,
    laApasare: (() -> Unit)? = null,
    evidentiat: Boolean = false,
    umplutura: Boolean = true,
    continut: @Composable ColumnScope.() -> Unit,
) {
    val contur = BorderStroke(
        width = if (evidentiat) 1.5.dp else 1.dp,
        color = if (evidentiat) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
    )
    val interior: @Composable () -> Unit = {
        Column(
            modifier = if (umplutura) Modifier.padding(horizontal = 12.dp, vertical = 10.dp) else Modifier,
            content = continut,
        )
    }
    if (laApasare != null) {
        Surface(
            onClick = laApasare,
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = contur,
            content = interior,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = contur,
            content = interior,
        )
    }
}

/**
 * Eticheta mica de stare: „Luată 08:04", „Sărită", „Amânată". Pictograma e
 * decorativa; textul poarta informatia.
 */
@Composable
fun Eticheta(
    text: String,
    ton: Ton,
    modifier: Modifier = Modifier,
    pictograma: ImageVector? = null,
) {
    val culori = culoriPentru(ton)
    Surface(
        color = culori.fundal,
        contentColor = culori.text,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (pictograma != null) {
                Icon(pictograma, contentDescription = null, modifier = Modifier.size(14.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Caseta de atentionare, ca bannerul galben din eGestiune3. [actiuni] apar sub
 * text, pe toata latimea — la scala de font dubla, doua butoane alaturate nu
 * mai incap.
 */
@Composable
fun Banner(
    text: String,
    ton: Ton = Ton.AVERTIZARE,
    modifier: Modifier = Modifier,
    pictograma: ImageVector? = null,
    detaliu: String? = null,
    actiuni: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val culori = culoriPentru(ton)
    val contur = when (ton) {
        Ton.AVERTIZARE -> TemaMp.culori.avertizareContur
        Ton.EROARE -> MaterialTheme.colorScheme.error
        Ton.SUCCES -> TemaMp.culori.succesText.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        color = culori.fundal,
        contentColor = culori.text,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, contur),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pictograma != null) {
                    Icon(pictograma, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(text, style = MaterialTheme.typography.titleSmall)
                    if (detaliu != null) {
                        Text(detaliu, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (actiuni != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), content = actiuni)
            }
        }
    }
}

/** Titlul mic, gri, deasupra unui grup de carduri. */
@Composable
fun TitluSectiune(text: String, modifier: Modifier = Modifier, culoare: Color = Color.Unspecified) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = if (culoare == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else culoare,
        modifier = modifier.padding(top = 16.dp, bottom = 6.dp),
    )
}

/** Eticheta mica deasupra valorii, ca in fisele din eGestiune3. */
@Composable
fun RandValoare(eticheta: String, valoare: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            eticheta,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(valoare, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun culoriButonPlin(ton: Ton) = when (ton) {
    Ton.AVERTIZARE -> ButtonDefaults.buttonColors(
        containerColor = TemaMp.culori.avertizarePlin,
        contentColor = Color.White,
    )
    Ton.EROARE -> ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError,
    )
    else -> ButtonDefaults.buttonColors()
}

@Composable
private fun culoareContur(ton: Ton): Color = when (ton) {
    Ton.AVERTIZARE -> TemaMp.culori.avertizareText
    Ton.EROARE -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.primary
}

/**
 * Butonul plin — actiunea principala a ecranului. Unul singur pe ecran, cu
 * exceptia randurilor care asteapta fiecare un raspuns.
 * [mare] = 64dp, pentru actiunile apasate pe intuneric (alarma, confirmarea).
 */
@Composable
fun ButonPrincipal(
    text: String,
    laApasare: () -> Unit,
    modifier: Modifier = Modifier,
    pictograma: ImageVector? = null,
    ton: Ton = Ton.PRINCIPAL,
    mare: Boolean = false,
    activ: Boolean = true,
) {
    Button(
        onClick = laApasare,
        enabled = activ,
        shape = MaterialTheme.shapes.small,
        colors = culoriButonPlin(ton),
        modifier = modifier.heightIn(min = if (mare) 64.dp else 48.dp),
    ) {
        ContinutButon(text, pictograma, mare)
    }
}

/** Butonul alb cu contur colorat — actiunile secundare. */
@Composable
fun ButonSecundar(
    text: String,
    laApasare: () -> Unit,
    modifier: Modifier = Modifier,
    pictograma: ImageVector? = null,
    ton: Ton = Ton.PRINCIPAL,
    mare: Boolean = false,
    activ: Boolean = true,
) {
    val culoare = culoareContur(ton)
    OutlinedButton(
        onClick = laApasare,
        enabled = activ,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, if (activ) culoare else MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = culoare,
        ),
        modifier = modifier.heightIn(min = if (mare) 56.dp else 48.dp),
    ) {
        ContinutButon(text, pictograma, mare)
    }
}

/** Buton fara chenar — actiunile rare sau de renuntare. */
@Composable
fun ButonText(
    text: String,
    laApasare: () -> Unit,
    modifier: Modifier = Modifier,
    pictograma: ImageVector? = null,
    ton: Ton = Ton.PRINCIPAL,
) {
    TextButton(
        onClick = laApasare,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.textButtonColors(contentColor = culoareContur(ton)),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        ContinutButon(text, pictograma, mare = false)
    }
}

@Composable
private fun ContinutButon(text: String, pictograma: ImageVector?, mare: Boolean) {
    if (pictograma != null) {
        Icon(pictograma, contentDescription = null, modifier = Modifier.size(if (mare) 24.dp else 18.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(
        text = text,
        style = if (mare) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
    )
}

/**
 * Pastila de filtru: plina si cu bifa cand e aleasa, doar contur cand nu.
 * Bifa e pentru cine nu deosebeste culorile — alegerea nu se arata doar prin ton.
 */
@Composable
fun PastilaFiltru(
    text: String,
    selectata: Boolean,
    laApasare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val principal = MaterialTheme.colorScheme.primary
    FilterChip(
        selected = selectata,
        onClick = laApasare,
        label = { Text(text, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = if (selectata) {
            {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
        shape = RoundedCornerShape(24.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = principal,
            selectedContainerColor = principal,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selectata,
            borderColor = principal,
            selectedBorderColor = principal,
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp,
        ),
        modifier = modifier.heightIn(min = 48.dp),
    )
}

/**
 * Ecranul gol: spune ce e locul si, daca are rost, ce faci mai departe.
 * Nu o scuza, ci o invitatie.
 */
@Composable
fun StareGoala(
    titlu: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    pictograma: ImageVector? = null,
    actiune: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (pictograma != null) {
            Icon(
                pictograma,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
        }
        Text(titlu, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (text != null) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        actiune?.invoke()
    }
}
