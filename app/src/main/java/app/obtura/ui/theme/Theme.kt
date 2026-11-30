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
import app.obtura.R

// Palette: paper and brass in light mode, black leatherette and brass in dark mode.
private val LightScheme = lightColorScheme(
    primary = Color(0xFF8A5300),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDB0),
    onPrimaryContainer = Color(0xFF2C1700),
    secondary = Color(0xFF6B5D4F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF2E0CC),
    onSecondaryContainer = Color(0xFF241A0F),
    tertiary = Color(0xFF3D6656),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC0ECD8),
    onTertiaryContainer = Color(0xFF002116),
    background = Color(0xFFF7F4EE),
    onBackground = Color(0xFF1E1B18),
    surface = Color(0xFFF7F4EE),
    onSurface = Color(0xFF1E1B18),
    surfaceVariant = Color(0xFFEDE3D6),
    onSurfaceVariant = Color(0xFF51473C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3EEE6),
    surfaceContainer = Color(0xFFEEE8DF),
    surfaceContainerHigh = Color(0xFFE8E1D7),
    surfaceContainerHighest = Color(0xFFE2DBD0),
    outline = Color(0xFF847768),
    outlineVariant = Color(0xFFD6CABB),
    error = Color(0xFFBA1A1A),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFE8B04B),
    onPrimary = Color(0xFF452B00),
    primaryContainer = Color(0xFF633F00),
    onPrimaryContainer = Color(0xFFFFDDB0),
    secondary = Color(0xFFD6C4AF),
    onSecondary = Color(0xFF3A2F23),
    secondaryContainer = Color(0xFF524538),
    onSecondaryContainer = Color(0xFFF2E0CC),
    tertiary = Color(0xFFA4D0BC),
    onTertiary = Color(0xFF0B3729),
    tertiaryContainer = Color(0xFF254E3F),
    onTertiaryContainer = Color(0xFFC0ECD8),
    background = Color(0xFF161412),
    onBackground = Color(0xFFEAE1D7),
    surface = Color(0xFF161412),
    onSurface = Color(0xFFEAE1D7),
    surfaceVariant = Color(0xFF3B342C),
    onSurfaceVariant = Color(0xFFD3C5B5),
    surfaceContainerLowest = Color(0xFF100E0C),
    surfaceContainerLow = Color(0xFF1E1B18),
    surfaceContainer = Color(0xFF221F1B),
    surfaceContainerHigh = Color(0xFF2D2925),
    surfaceContainerHighest = Color(0xFF38332F),
    outline = Color(0xFF9C8F80),
    outlineVariant = Color(0xFF4F463C),
)

/** Colours with a fixed meaning: exposure is right, a bit off, or wrong. Always shown with text too. */
@Immutable
data class Signal(val good: Color, val warn: Color, val bad: Color)

private val LightSignal = Signal(good = Color(0xFF2E7D57), warn = Color(0xFFB26B00), bad = Color(0xFFBA1A1A))
private val DarkSignal = Signal(good = Color(0xFF7FD3A6), warn = Color(0xFFF2B84B), bad = Color(0xFFFFB4AB))

val LocalSignal = staticCompositionLocalOf { LightSignal }

@OptIn(ExperimentalTextApi::class)
private fun nunito(weight: Int) = Font(
    R.font.nunito,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Nunito = FontFamily(nunito(400), nunito(500), nunito(600), nunito(700), nunito(800))

private val base = Typography()

private fun TextStyle.n(weight: FontWeight? = null) = copy(fontFamily = Nunito, fontWeight = weight ?: fontWeight)

private val AppTypography = Typography(
    displayLarge = base.displayLarge.n(FontWeight.ExtraBold),
    displayMedium = base.displayMedium.n(FontWeight.ExtraBold),
    displaySmall = base.displaySmall.n(FontWeight.ExtraBold),
    headlineLarge = base.headlineLarge.n(FontWeight.Bold),
    headlineMedium = base.headlineMedium.n(FontWeight.Bold),
    headlineSmall = base.headlineSmall.n(FontWeight.Bold),
    titleLarge = base.titleLarge.n(FontWeight.Bold),
    titleMedium = base.titleMedium.n(FontWeight.Bold),
    titleSmall = base.titleSmall.n(FontWeight.Bold),
    bodyLarge = base.bodyLarge.n(),
    bodyMedium = base.bodyMedium.n(),
    bodySmall = base.bodySmall.n(),
    labelLarge = base.labelLarge.n(FontWeight.Bold),
    labelMedium = base.labelMedium.n(FontWeight.SemiBold),
    labelSmall = base.labelSmall.n(FontWeight.SemiBold),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun ObturaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalSignal provides if (dark) DarkSignal else LightSignal) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
