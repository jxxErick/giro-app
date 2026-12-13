package br.dev.erick.giro.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val GiroTypography = Typography()

/** Tabular digits so live numbers do not jitter while they change. */
val NumberStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum",
)

val HugeNumber = NumberStyle.copy(fontSize = 120.sp, lineHeight = 120.sp)
val BigNumber = NumberStyle.copy(fontSize = 40.sp, lineHeight = 44.sp)
val MidNumber = NumberStyle.copy(fontSize = 24.sp, lineHeight = 28.sp)
