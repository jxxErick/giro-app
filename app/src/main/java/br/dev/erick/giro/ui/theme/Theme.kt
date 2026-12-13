package br.dev.erick.giro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Brand,
    onPrimary = Ink,
    primaryContainer = BrandDim,
    onPrimaryContainer = TextHigh,
    secondary = TextMid,
    onSecondary = Ink,
    background = Ink,
    onBackground = TextHigh,
    surface = Ink,
    onSurface = TextHigh,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextMid,
    surfaceContainerLowest = Ink,
    surfaceContainerLow = Surface1,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface2,
    surfaceContainerHighest = Surface2,
    outline = Outline,
    outlineVariant = Surface2,
    error = Bad,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFD65A00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC7),
    onPrimaryContainer = Color(0xFF331200),
    background = Color(0xFFFAFAFA),
    surface = Color(0xFFFAFAFA),
    error = Color(0xFFC62828),
)

@Composable
fun GiroTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = GiroTypography,
        content = content,
    )
}
