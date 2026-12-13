package br.dev.erick.giro.ui.chart

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import br.dev.erick.giro.engine.model.SpeedBand

/**
 * Data colors, checked with the dataviz validator (CVD separation, contrast and ordinal steps)
 * against the app's light and dark surfaces. Chrome stays in the theme; only marks use these.
 */
data class ChartColors(
    val series1: Color,
    val series2: Color,
    val grid: Color,
    val axis: Color,
    val surface: Color,
    /** Speed classes from slow to fast: 0–30, 30–60, 60–90, 90–120, 120+. */
    val speedRamp: List<Color>,
) {
    fun speed(band: SpeedBand): Color = speedRamp[speedClass(band)]

    companion object {
        /** VERY_FAST and EXTREME share the last class: five steps is what both modes can tell apart. */
        fun speedClass(band: SpeedBand): Int = band.ordinal.coerceAtMost(4)

        val SPEED_CLASS_LABELS = listOf("0–30", "30–60", "60–90", "90–120", "120+")

        val Dark = ChartColors(
            series1 = Color(0xFF338CED),
            series2 = Color(0xFFE76624),
            grid = Color(0xFF303030),
            axis = Color(0xFF474747),
            surface = Color(0xFF16181B),
            // On a dark map the slow end recedes into the surface
            speedRamp = listOf(0xFF1757AC, 0xFF2370CD, 0xFF338CED, 0xFF6AABF1, 0xFF9DC8F7).map(::Color),
        )

        val Light = ChartColors(
            series1 = Color(0xFF257DE0),
            series2 = Color(0xFFF47230),
            grid = Color(0xFFE7E7E7),
            axis = Color(0xFFC2C2C2),
            surface = Color(0xFFFFFFFF),
            speedRamp = listOf(0xFF84B9F3, 0xFF519CED, 0xFF257DE0, 0xFF1B64BE, 0xFF0F4A96).map(::Color),
        )

        val current: ChartColors
            @Composable
            @ReadOnlyComposable
            get() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Dark else Light
    }
}
