package app.obtura.ui.theme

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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.obtura.R

// Old print style: newsprint paper, black ink, red and amber, like a 1950s film box or data sheet.
// Dark mode: black paper, cream ink, amber and red.
private val Paper = Color(0xFFF4EFE4)
private val Ink = Color(0xFF141210)
private val Red = Color(0xFFC4211A)
private val Amber = Color(0xFFFFB23E)

private val LightScheme = lightColorScheme(
    primary = Red,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF6D3C8),
    onPrimaryContainer = Color(0xFF410200),
    secondary = Color(0xFF5E574D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD58C),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF0A7D32),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC6EFC9),
    onTertiaryContainer = Color(0xFF00210A),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE8E0D0),
    onSurfaceVariant = Color(0xFF5E574D),
    surfaceContainerLowest = Color(0xFFFCFAF5),
    surfaceContainerLow = Color(0xFFF0EADD),
    surfaceContainer = Color(0xFFEBE4D6),
    surfaceContainerHigh = Color(0xFFE6DECE),
    surfaceContainerHighest = Color(0xFFE0D7C6),
    outline = Color(0xFF6B6358),
    outlineVariant = Color(0xFFC9BFAE),
    error = Color(0xFFB3141B),
)

private val DarkScheme = darkColorScheme(
    primary = Amber,
    onPrimary = Ink,
    primaryContainer = Color(0xFF5C3B00),
    onPrimaryContainer = Color(0xFFFFDDB0),
    secondary = Color(0xFFD9CFBE),
    onSecondary = Ink,
    secondaryContainer = Color(0xFF6A1712),
    onSecondaryContainer = Color(0xFFFFDAD3),
    tertiary = Color(0xFF9DFC8A),
    onTertiary = Color(0xFF00390A),
    tertiaryContainer = Color(0xFF1F4A1A),
    onTertiaryContainer = Color(0xFFC9FFBC),
    background = Ink,
    onBackground = Paper,
    surface = Ink,
    onSurface = Paper,
    surfaceVariant = Color(0xFF3A352F),
    onSurfaceVariant = Color(0xFFCFC5B4),
    surfaceContainerLowest = Color(0xFF1D1A17),
    surfaceContainerLow = Color(0xFF1F1C19),
    surfaceContainer = Color(0xFF26221E),
    surfaceContainerHigh = Color(0xFF302B26),
    surfaceContainerHighest = Color(0xFF3A342E),
    outline = Color(0xFF9A8F80),
    outlineVariant = Color(0xFF4A433B),
    error = Color(0xFFFF8A80),
)

/** Colours with a fixed meaning: exposure is right, a bit off, or wrong. Always shown with text too. */
@Immutable
data class Signal(val good: Color, val warn: Color, val bad: Color)

private val LightSignal = Signal(good = Color(0xFF0A7D32), warn = Color(0xFFA85400), bad = Color(0xFFC4191F))
private val DarkSignal = Signal(good = Color(0xFF9DFC8A), warn = Amber, bad = Color(0xFFFF8A80))

val LocalSignal = staticCompositionLocalOf { LightSignal }

/** Ink lines and the hard offset shadow of cards. */
@Immutable
data class Print(val ink: Color, val shadow: Color)

val LocalPrint = staticCompositionLocalOf { Print(Ink, Ink) }

/** Square corners with a small softening, like a printed box. */
val BoxShape = RoundedCornerShape(3.dp)

@OptIn(ExperimentalTextApi::class)
private fun oswald(weight: Int) = Font(
    R.font.oswald,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Condensed titles, like old newspaper headlines. Body text uses the phone's serif font. */
val Oswald = FontFamily(oswald(400), oswald(500), oswald(600), oswald(700))

/** Typewriter face for hints, notes and the dateline, like a reporter's notes. */
val Typewriter = FontFamily(
    Font(R.font.courier_prime, FontWeight.Normal),
    Font(R.font.courier_prime_bold, FontWeight.Bold),
)

private val base = Typography()

private fun TextStyle.head(weight: FontWeight, spacing: Double = 0.02) =
    copy(fontFamily = Oswald, fontWeight = weight, letterSpacing = spacing.em)

private fun TextStyle.body() = copy(fontFamily = FontFamily.Serif)

private val AppTypography = Typography(
    displayLarge = base.displayLarge.head(FontWeight.Bold, 0.0),
    displayMedium = base.displayMedium.head(FontWeight.Bold, 0.0),
    displaySmall = base.displaySmall.head(FontWeight.Bold, 0.0),
    headlineLarge = base.headlineLarge.head(FontWeight.Bold),
    headlineMedium = base.headlineMedium.head(FontWeight.Bold),
    headlineSmall = base.headlineSmall.head(FontWeight.Bold),
    titleLarge = base.titleLarge.head(FontWeight.Bold),
    titleMedium = base.titleMedium.head(FontWeight.SemiBold, 0.04),
    titleSmall = base.titleSmall.head(FontWeight.SemiBold, 0.04),
    bodyLarge = base.bodyLarge.body(),
    bodyMedium = base.bodyMedium.body(),
    bodySmall = base.bodySmall.copy(fontFamily = Typewriter, fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = 0.sp),
    labelLarge = base.labelLarge.head(FontWeight.Medium, 0.05),
    labelMedium = base.labelMedium.head(FontWeight.Medium, 0.06),
    labelSmall = base.labelSmall.head(FontWeight.Medium, 0.06),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = BoxShape,
    medium = BoxShape,
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(6.dp),
)

@Composable
fun ObturaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(
        LocalSignal provides if (dark) DarkSignal else LightSignal,
        LocalPrint provides if (dark) Print(Color(0xFFD9CFBE), Color(0xFFD7261E)) else Print(Ink, Ink),
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
