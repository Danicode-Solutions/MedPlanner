package com.medplanner.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Tema aplicatiei, dupa standardul vizual din eGestiune3 (ecranul „Situatie
 * clienti"): fundal gri deschis, antet teal, carduri albe cu contur fin,
 * etichete de stare pe fundal pal.
 *
 * Teal-ul e cu o treapta mai inchis decat `#11998e` din eGestiune3: textul alb
 * pe `#11998e` are contrast 3,5:1, sub pragul de 4,5:1 pentru text mic.
 * `#0E7C73` trece de 5:1 si arata aproape identic. Utilizatorul poate avea 75
 * de ani — contrastul nu e o preferinta.
 *
 * Varianta intunecata exista pentru alarmele de noapte: un ecran alb aprins la
 * 3 dimineata e exact ce nu vrea cineva pe jumatate treaz.
 */
object PaletaMp {
    val Teal = Color(0xFF0E7C73)
    val TealDeschis = Color(0xFF4FD1C1)
    val FundalLuminos = Color(0xFFF2F3F7)
    val TextPrincipal = Color(0xFF1E1E2E)
    // Cu o treapta mai inchis decat #6B7280 din eGestiune3: acela are doar
    // 4,3:1 pe fundalul gri, sub pragul de 4,5:1. Acesta are 5,5:1.
    val TextSecundar = Color(0xFF5B6270)
    val Contur = Color(0xFFE0E0E0)
}

/** Culorile care nu au loc in `ColorScheme`-ul Material: starile si antetul. */
@Immutable
data class CuloriMp(
    val antet: Color,
    val peAntet: Color,
    val peAntetSecundar: Color,
    val succesFundal: Color,
    val succesText: Color,
    val avertizareFundal: Color,
    val avertizareText: Color,
    val avertizareContur: Color,
    val avertizarePlin: Color,
    val neutruFundal: Color,
    val neutruText: Color,
    val eroareFundal: Color,
    val eroareText: Color,
)

private val CuloriLuminoase = CuloriMp(
    antet = PaletaMp.Teal,
    peAntet = Color.White,
    // 4,7:1 pe teal; #D5F2EE, mai colorat, ramanea la 4,3:1.
    peAntetSecundar = Color(0xFFEEFAF8),
    succesFundal = Color(0xFFD1FAE5),
    succesText = Color(0xFF065F46),
    avertizareFundal = Color(0xFFFEF3C7),
    avertizareText = Color(0xFF92400E),
    avertizareContur = Color(0xFFF59E0B),
    avertizarePlin = Color(0xFFB45309),
    neutruFundal = Color(0xFFF3F4F6),
    neutruText = Color(0xFF4B5563),
    eroareFundal = Color(0xFFFEE2E2),
    eroareText = Color(0xFFB91C1C),
)

private val CuloriIntunecate = CuloriMp(
    antet = Color(0xFF123B37),
    peAntet = Color(0xFFE6F7F4),
    peAntetSecundar = Color(0xFFA8D8D1),
    succesFundal = Color(0xFF0F3B2E),
    succesText = Color(0xFF6EE7B7),
    avertizareFundal = Color(0xFF3A2E0E),
    avertizareText = Color(0xFFFCD34D),
    avertizareContur = Color(0xFFB45309),
    // Acelasi ca in tema luminoasa: textul alb pe #D97706 avea doar 3,1:1.
    avertizarePlin = Color(0xFFB45309),
    neutruFundal = Color(0xFF2A2F36),
    neutruText = Color(0xFFC2C8D0),
    eroareFundal = Color(0xFF3B1414),
    eroareText = Color(0xFFFCA5A5),
)

private val SchemaLuminoasa = lightColorScheme(
    primary = PaletaMp.Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F2EE),
    onPrimaryContainer = Color(0xFF0B4D47),
    secondary = PaletaMp.Teal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F2EE),
    onSecondaryContainer = Color(0xFF0B4D47),
    background = PaletaMp.FundalLuminos,
    onBackground = PaletaMp.TextPrincipal,
    surface = Color.White,
    onSurface = PaletaMp.TextPrincipal,
    surfaceVariant = Color(0xFFF3F4F6),
    onSurfaceVariant = PaletaMp.TextSecundar,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF3F4F6),
    outline = Color(0xFFC4C8CF),
    outlineVariant = PaletaMp.Contur,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val SchemaIntunecata = darkColorScheme(
    primary = PaletaMp.TealDeschis,
    onPrimary = Color(0xFF00332E),
    primaryContainer = Color(0xFF0B4D47),
    onPrimaryContainer = Color(0xFFB4F0E8),
    secondary = PaletaMp.TealDeschis,
    onSecondary = Color(0xFF00332E),
    secondaryContainer = Color(0xFF0B4D47),
    onSecondaryContainer = Color(0xFFB4F0E8),
    background = Color(0xFF121417),
    onBackground = Color(0xFFE6E8EB),
    surface = Color(0xFF1C1F24),
    onSurface = Color(0xFFE6E8EB),
    surfaceVariant = Color(0xFF262A30),
    onSurfaceVariant = Color(0xFFA0A7B1),
    surfaceContainerLowest = Color(0xFF16181C),
    surfaceContainerLow = Color(0xFF1C1F24),
    surfaceContainer = Color(0xFF1C1F24),
    surfaceContainerHigh = Color(0xFF22262B),
    surfaceContainerHighest = Color(0xFF262A30),
    outline = Color(0xFF4B525C),
    outlineVariant = Color(0xFF343A42),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3B1414),
    onErrorContainer = Color(0xFFFCA5A5),
)

/**
 * Colturile din eGestiune3: 8-10dp pe butoane si carduri, mai mari doar pe
 * panourile care urca de jos.
 */
private val FormeMp = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val TipografieMp = Typography().let { baza ->
    baza.copy(
        headlineSmall = baza.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = baza.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = baza.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = baza.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = baza.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val LocalCuloriMp = staticCompositionLocalOf { CuloriLuminoase }

/** Acces la culorile suplimentare: `TemaMp.culori.succesFundal`. */
object TemaMp {
    val culori: CuloriMp
        @Composable
        @ReadOnlyComposable
        get() = LocalCuloriMp.current
}

@Composable
fun TemaMedPlanner(
    intunecat: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalCuloriMp provides if (intunecat) CuloriIntunecate else CuloriLuminoase,
    ) {
        MaterialTheme(
            colorScheme = if (intunecat) SchemaIntunecata else SchemaLuminoasa,
            shapes = FormeMp,
            typography = TipografieMp,
            content = content,
        )
    }
}
