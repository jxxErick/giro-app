package br.dev.erick.giro.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil

/**
 * One series of bars over time periods: rounded tops anchored to the baseline, a 2dp gap between
 * bars and a highlighted selection. Tap a bar to select it; the screen shows its numbers.
 */
@Composable
fun BarChart(
    values: List<Double>,
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    color: Color,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
) {
    val colors = ChartColors.current
    val measurer = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val strong = MaterialTheme.colorScheme.onSurface
    val tickStyle = TextStyle(fontSize = 11.sp, color = ink, fontFeatureSettings = "tnum")
    val selectedStyle = tickStyle.copy(color = strong, fontWeight = FontWeight.Bold)
    val select by rememberUpdatedState(onSelect)
    val scale = remember(values) { Scale.of(0.0, values.size.toDouble(), 0.0, (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0), floorZero = true) }
    // Label every n-th bar so the period names never collide
    val every = ceil(values.size / 6.0).toInt().coerceAtLeast(1)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
            .pointerInput(values.size) {
                detectTapGestures { o ->
                    val left = PLOT_LEFT.toPx()
                    val width = size.width - PLOT_RIGHT.toPx() - left
                    if (values.isNotEmpty() && o.x >= left) select(((o.x - left) / width * values.size).toInt().coerceIn(0, values.lastIndex))
                }
            },
    ) {
        if (values.isEmpty()) return@Canvas
        val plot = Plot(left = PLOT_LEFT.toPx(), top = 6.dp.toPx(), right = size.width - PLOT_RIGHT.toPx(), bottom = size.height - 20.dp.toPx())
        drawYGrid(scale, plot, colors, measurer, tickStyle)
        val slot = (plot.right - plot.left) / values.size
        val gap = 2.dp.toPx()
        val width = (slot - gap).coerceAtLeast(1f)
        val radius = minOf(4.dp.toPx(), width / 2)
        values.forEachIndexed { i, v ->
            val x = plot.left + i * slot + gap / 2
            val top = plot.y(scale, v)
            val barColor = if (selected < 0 || i == selected) color else color.copy(alpha = 0.45f)
            if (v > 0) {
                // Rounded at the data end only, square on the baseline
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = x, top = top, right = x + width, bottom = plot.bottom,
                            topLeftCornerRadius = CornerRadius(radius), topRightCornerRadius = CornerRadius(radius),
                        ),
                    )
                }
                drawPath(path, barColor)
            }
            if (i % every == 0 || i == selected) {
                val label = measurer.measure(labels.getOrElse(i) { "" }, if (i == selected) selectedStyle else tickStyle)
                val lx = (x + width / 2 - label.size.width / 2f).coerceIn(plot.left, plot.right - label.size.width)
                // Skip a regular label that would touch the selected one
                if (i == selected || selected < 0 || abs(i - selected) >= every) {
                    drawText(label, topLeft = Offset(lx, plot.bottom + 4.dp.toPx()))
                }
            }
        }
        if (selected in values.indices) {
            val x = plot.left + selected * slot + slot / 2
            drawLine(ink, Offset(x, plot.top), Offset(x, plot.y(scale, values[selected])), strokeWidth = 1.dp.toPx())
        }
    }
}
