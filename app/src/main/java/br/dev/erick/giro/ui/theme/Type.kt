package br.dev.erick.giro.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import br.dev.erick.giro.R

/** Barlow: a grotesk drawn after the lettering of highway signs (SIL OFL, license in assets/licenses). */
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)

/** The narrow cut for titles and numbers, like the names and distances on a road sign. */
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold),
    Font(R.font.barlow_condensed_extrabold, FontWeight.Black),
)

private val base = Typography()

// Barlow is already open, so running text drops Material's extra tracking

val GiroTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold),
    displayMedium = base.displayMedium.copy(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold),
    displaySmall = base.displaySmall.copy(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold),
    headlineLarge = base.headlineLarge.copy(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleMedium = base.titleMedium.copy(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleSmall = base.titleSmall.copy(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    bodyLarge = base.bodyLarge.copy(fontFamily = Barlow, letterSpacing = 0.sp),
    bodyMedium = base.bodyMedium.copy(fontFamily = Barlow, letterSpacing = 0.sp),
    bodySmall = base.bodySmall.copy(fontFamily = Barlow, letterSpacing = 0.sp),
    labelLarge = base.labelLarge.copy(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    labelMedium = base.labelMedium.copy(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    labelSmall = base.labelSmall.copy(fontFamily = Barlow, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
)

/** Tabular digits so live numbers do not jitter while they change. */
val NumberStyle = TextStyle(
    fontFamily = BarlowCondensed,
    fontWeight = FontWeight.ExtraBold,
    fontFeatureSettings = "tnum",
)

val HugeNumber = NumberStyle.copy(fontSize = 120.sp, lineHeight = 120.sp)
val BigNumber = NumberStyle.copy(fontSize = 40.sp, lineHeight = 44.sp)
val MidNumber = NumberStyle.copy(fontSize = 24.sp, lineHeight = 28.sp)
