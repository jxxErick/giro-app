package br.dev.erick.giro.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One curve of a [CurveChart]: speed (y) over time (x). */
class CurveSeries(val name: String, val xs: DoubleArray, val ys: DoubleArray, val color: Color)

/**
 * Up to two speed curves on one shared y-axis (RF36). With two, a legend names them and the
 * readout lists both values at the cursor; the wash is dropped so the lines stay clear.
 */
@Composable
fun CurveChart(
    series: List<CurveSeries>,
    formatY: (Double) -> String,
    formatX: (Double) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
) {
    val usable = series.filter { it.xs.size >= 2 && it.xs.size == it.ys.size }
    val colors = ChartColors.current
    val measurer = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val tickStyle = TextStyle(fontSize = 11.sp, color = ink, fontFeatureSettings = "tnum")
    var cursorX by remember(usable) { mutableStateOf<Double?>(null) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (usable.isEmpty()) {
            Text("Sem curva para mostrar", style = MaterialTheme.typography.bodySmall, color = ink)
            return@Column
        }
        if (usable.size >= 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                usable.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(16.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(s.color))
                        Spacer(Modifier.width(6.dp))
                        Text(s.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        // Readout of every curve at the cursor
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
            val x = cursorX
            if (x == null) {
                Text("Toque na curva para ver os valores", style = MaterialTheme.typography.labelMedium, color = ink)
            } else {
                Text(formatX(x), style = MaterialTheme.typography.labelMedium, color = ink)
                usable.forEach { s ->
                    valueAt(s, x)?.let { v ->
                        Text(
                            formatY(v) + if (usable.size >= 2) " · ${s.name}" else "",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        val scale = remember(usable) {
            Scale.of(
                firstX = 0.0,
                lastX = usable.maxOf { it.xs.last() },
                minY = 0.0,
                maxY = usable.maxOf { it.ys.max() },
                floorZero = true,
            )
        }
        val allXs = remember(usable) { usable.flatMap { it.xs.asList() }.distinct().sorted().toDoubleArray() }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Curva de velocidade. Toque e arraste para ver os valores." }
                .pointerInput(usable) {
                    detectTapGestures { o -> cursorX = allXs[nearest(allXs, scale, o.x, PLOT_LEFT.toPx(), size.width - PLOT_RIGHT.toPx())] }
                }
                .pointerInput(usable) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        cursorX = allXs[nearest(allXs, scale, change.position.x, PLOT_LEFT.toPx(), size.width - PLOT_RIGHT.toPx())]
                    }
                },
        ) {
            val plot = Plot(left = PLOT_LEFT.toPx(), top = 6.dp.toPx(), right = size.width - PLOT_RIGHT.toPx(), bottom = size.height - 20.dp.toPx())
            drawGrid(scale, plot, colors, measurer, tickStyle, formatX)
            usable.forEach { s -> drawSeries(s.xs, s.ys, scale, plot, s.color, wash = usable.size == 1) }
            cursorX?.let { x ->
                val px = plot.x(scale, x)
                drawLine(ink, Offset(px, plot.top), Offset(px, plot.bottom), strokeWidth = 1.dp.toPx())
                usable.forEach { s ->
                    valueAt(s, x)?.let { v ->
                        val center = Offset(px, plot.y(scale, v))
                        drawCircle(colors.surface, radius = 6.dp.toPx(), center = center)
                        drawCircle(s.color, radius = 4.dp.toPx(), center = center)
                    }
                }
            }
        }
    }
}

/** Linear interpolation of the curve at [x]; null outside it. */
internal fun valueAt(s: CurveSeries, x: Double): Double? {
    if (x < s.xs.first() || x > s.xs.last()) return null
    val i = s.xs.indexOfFirst { it >= x }
    if (i <= 0) return s.ys[0]
    val f = (x - s.xs[i - 1]) / (s.xs[i] - s.xs[i - 1]).coerceAtLeast(1e-9)
    return s.ys[i - 1] + f * (s.ys[i] - s.ys[i - 1])
}
