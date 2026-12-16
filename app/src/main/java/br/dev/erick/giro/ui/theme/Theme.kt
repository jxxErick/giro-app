package br.dev.erick.giro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Light only: a paper road atlas, easy to read in the sun on the handlebar. */
private val AtlasColors = lightColorScheme(
    primary = Route,
    onPrimary = Color.White,
    primaryContainer = RouteTint,
    onPrimaryContainer = Color(0xFF3A1100),
    secondary = Contour,
    onSecondary = Color.White,
    secondaryContainer = Sand,
    onSecondaryContainer = Color(0xFF2A1F0E),
    tertiary = Water,
    onTertiary = Color.White,
    tertiaryContainer = WaterTint,
    onTertiaryContainer = Color(0xFF0A2639),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = InkMid,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PaperRaised,
    surfaceContainer = PaperRaised,
    surfaceContainerHigh = Color(0xFFFDFCF9),
    surfaceContainerHighest = Color.White,
    inverseSurface = Ink,
    inverseOnSurface = Paper,
    outline = Graphite,
    outlineVariant = Rule,
    error = Bad,
)

@Composable
fun GiroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AtlasColors,
        typography = GiroTypography,
        content = content,
    )
}
