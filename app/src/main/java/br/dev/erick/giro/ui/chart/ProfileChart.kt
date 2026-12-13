package br.dev.erick.giro.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * One series over a shared x (distance or time): 2px line over a 10% wash, hairline grid and a
 * scrub cursor that snaps to the nearest point. Two of these share the cursor index, never one
 * chart with two y-axes.
 */
@Composable
fun ProfileChart(
    xs: DoubleArray,
    ys: DoubleArray,
    color: Color,
    title: String,
    formatY: (Double) -> String,
    formatX: (Double) -> String,
    cursor: Int?,
    onCursor: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    yFloorZero: Boolean = true,
) {
    val colors = ChartColors.current
    val measurer = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val strong = MaterialTheme.colorScheme.onSurface
    val tickStyle = TextStyle(fontSize = 11.sp, color = ink, fontFeatureSettings = "tnum")
    val updateCursor by rememberUpdatedState(onCursor)
    val valid = xs.size >= 2 && xs.size == ys.size
    val scale = remember(xs, ys, yFloorZero) { if (valid) Scale.of(xs, ys, yFloorZero) else null }

    Column(modifier.fillMaxWidth()) {
        // Readout: the value leads, the label follows (the chart's own tooltip)
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(bottom = 4.dp)) {
            val i = cursor?.takeIf { valid && it in xs.indices }
            Text(
                if (i != null) formatY(ys[i]) else title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (i != null) FontWeight.Bold else FontWeight.SemiBold,
                color = strong,
            )
            if (i != null) {
                Text(
                    "  $title · ${formatX(xs[i])}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ink,
                )
            }
        }
        if (scale == null) {
            Text("Sem dados suficientes", style = MaterialTheme.typography.bodySmall, color = ink)
            return@Column
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Gráfico de $title. Toque e arraste para ver os valores." }
                .pointerInput(xs) {
                    detectTapGestures { offset -> updateCursor(nearest(xs, scale, offset.x, PLOT_LEFT.toPx(), size.width - PLOT_RIGHT.toPx())) }
                }
                .pointerInput(xs) {
                    detectHorizontalDragGestures(
                        onDragEnd = {},
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            updateCursor(nearest(xs, scale, change.position.x, PLOT_LEFT.toPx(), size.width - PLOT_RIGHT.toPx()))
                        },
                    )
                },
        ) {
            val plot = Plot(left = PLOT_LEFT.toPx(), top = 6.dp.toPx(), right = size.width - PLOT_RIGHT.toPx(), bottom = size.height - 20.dp.toPx())
            drawGrid(scale, plot, colors, measurer, tickStyle, formatX)
            drawSeries(xs, ys, scale, plot, color)
            cursor?.takeIf { it in xs.indices }?.let { i ->
                val x = plot.x(scale, xs[i])
                val y = plot.y(scale, ys[i])
                drawLine(ink, Offset(x, plot.top), Offset(x, plot.bottom), strokeWidth = 1.dp.toPx())
                drawCircle(colors.surface, radius = 6.dp.toPx(), center = Offset(x, y))
                drawCircle(color, radius = 4.dp.toPx(), center = Offset(x, y))
            }
        }
    }
}

internal class Scale(val minX: Double, val maxX: Double, val minY: Double, val maxY: Double, val yStep: Double) {
    companion object {
        fun of(xs: DoubleArray, ys: DoubleArray, floorZero: Boolean): Scale = of(xs.first(), xs.last(), ys.min(), ys.max(), floorZero)

        fun of(firstX: Double, lastX: Double, minY: Double, maxY: Double, floorZero: Boolean): Scale {
            val lo = if (floorZero) 0.0 else minY
            val hi = maxY
            val step = niceStep((hi - lo).coerceAtLeast(1.0) / 3)
            val minY = floor(lo / step) * step
            val maxY = ceil(hi / step) * step
            return Scale(firstX, lastX.coerceAtLeast(firstX + 1e-9), minY, maxY.coerceAtLeast(minY + step), step)
        }

        private fun niceStep(raw: Double): Double {
            val magnitude = 10.0.pow(floor(log10(raw)))
            val residual = raw / magnitude
            return magnitude * when {
                residual <= 1 -> 1.0
                residual <= 2 -> 2.0
                residual <= 5 -> 5.0
                else -> 10.0
            }
        }
    }
}

internal class Plot(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun x(s: Scale, v: Double) = left + ((v - s.minX) / (s.maxX - s.minX)).toFloat() * (right - left)
    fun y(s: Scale, v: Double) = bottom - ((v - s.minY) / (s.maxY - s.minY)).toFloat() * (bottom - top)
}

internal val PLOT_LEFT = 40.dp
internal val PLOT_RIGHT = 4.dp

internal fun nearest(xs: DoubleArray, scale: Scale, px: Float, left: Float, right: Float): Int {
    val fraction = ((px - left) / (right - left)).coerceIn(0f, 1f)
    val target = scale.minX + fraction * (scale.maxX - scale.minX)
    var lo = 0
    var hi = xs.size - 1
    while (lo < hi) {
        val mid = (lo + hi) / 2
        if (xs[mid] < target) lo = mid + 1 else hi = mid
    }
    return if (lo > 0 && abs(xs[lo - 1] - target) < abs(xs[lo] - target)) lo - 1 else lo
}

internal fun DrawScope.drawGrid(
    s: Scale,
    plot: Plot,
    colors: ChartColors,
    measurer: TextMeasurer,
    style: TextStyle,
    formatX: (Double) -> String,
) {
    drawYGrid(s, plot, colors, measurer, style)
    // Start, middle and end of x
    listOf(s.minX, (s.minX + s.maxX) / 2, s.maxX).forEachIndexed { i, x ->
        val label = measurer.measure(formatX(x), style)
        val px = plot.x(s, x)
        val left = when (i) {
            0 -> px
            2 -> px - label.size.width
            else -> px - label.size.width / 2f
        }
        drawText(label, topLeft = Offset(left, plot.bottom + 4.dp.toPx()))
    }
}

/** Hairline grid with the y ticks on the left; the baseline wears the axis color. */
internal fun DrawScope.drawYGrid(s: Scale, plot: Plot, colors: ChartColors, measurer: TextMeasurer, style: TextStyle) {
    val hair = 1.dp.toPx()
    var v = s.minY
    while (v <= s.maxY + 1e-9) {
        val y = plot.y(s, v)
        drawLine(if (v == s.minY) colors.axis else colors.grid, Offset(plot.left, y), Offset(plot.right, y), strokeWidth = hair)
        val label = measurer.measure(formatTick(v, s.yStep), style)
        drawText(label, topLeft = Offset(plot.left - label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
        v += s.yStep
    }
}

/** Enough decimals to tell the ticks apart: 5 / 5,5 / 6 rather than 5 / 6 / 6. */
internal fun formatTick(v: Double, step: Double): String {
    if (abs(v) >= 10_000) return "${(v / 1000).toInt()}k"
    val digits = when {
        step >= 1 -> 0
        step >= 0.1 -> 1
        else -> 2
    }
    return String.format(java.util.Locale.forLanguageTag("pt-BR"), "%,.${digits}f", v)
}

internal fun DrawScope.drawSeries(xs: DoubleArray, ys: DoubleArray, s: Scale, plot: Plot, color: Color, wash: Boolean = true) {
    val line = Path()
    val area = Path()
    for (i in xs.indices) {
        val x = plot.x(s, xs[i])
        val y = plot.y(s, ys[i])
        if (i == 0) {
            line.moveTo(x, y)
            area.moveTo(x, plot.bottom)
            area.lineTo(x, y)
        } else {
            line.lineTo(x, y)
            area.lineTo(x, y)
        }
    }
    area.lineTo(plot.x(s, xs.last()), plot.bottom)
    area.close()
    if (wash) drawPath(area, color.copy(alpha = 0.10f))
    drawPath(line, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}
