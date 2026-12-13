package br.dev.erick.giro.ui.component

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.graphics.withSave
import br.dev.erick.giro.engine.model.LatLon
import br.dev.erick.giro.engine.model.RouteSegment
import br.dev.erick.giro.ui.chart.ChartColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.Style
import org.maplibre.android.snapshotter.MapSnapshotter
import kotlin.coroutines.resume
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/** What the ride card shows (RF45). Values come formatted, with their units apart. */
class RideCardData(
    val title: String,
    val date: String,
    val bikeName: String,
    val photoPath: String?,
    val stats: List<Triple<String, String, String>>,
    val route: List<RouteSegment>,
)

/** What the drag card shows (RF45). */
class DragCardData(
    val bikeName: String,
    val photoPath: String?,
    val date: String,
    val headlineLabel: String,
    val headlineValue: String,
    val others: List<Pair<String, String>>,
    val curveTimeS: DoubleArray,
    val curveSpeedKmh: DoubleArray,
    val badge: String,
    val badgeColor: Int,
)

private const val W = 1080
private const val H = 1920
private const val MARGIN = 72f
private const val MAP_H = 1000

// Map tiles are drawn at 2x, like a phone screen: at 1x the dark style streets fade out
private const val MAP_RATIO = 2f
private const val TAG = "ShareCards"
private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"
private val colors = ChartColors.Dark
private val BG = colors.surface.toArgb()
private const val WHITE = 0xFFF2F3F5.toInt()
private const val GRAY = 0xFFA0A4AB.toInt()

/** Story-sized image of a ride: map with the speed-colored route, the bike and four numbers. */
suspend fun renderRideCard(context: Context, data: RideCardData): Bitmap {
    val points = data.route.flatMap { it.points }
    val map = if (points.size >= 2) snapshot(context, points, W, MAP_H) else null
    val photo = data.photoPath?.let { loadPhoto(it, 192) }
    return withContext(Dispatchers.Default) {
        createBitmap(W, H).also { bitmap ->
            val canvas = Canvas(bitmap)
            canvas.drawColor(BG)
            if (map != null) {
                canvas.drawBitmap(map.bitmap, null, RectF(0f, 0f, W.toFloat(), MAP_H.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
            } else {
                drawGridBackdrop(canvas)
            }
            val project = map?.project ?: fitProjection(points, RectF(MARGIN, MARGIN * 2, W - MARGIN, MAP_H - MARGIN * 2))
            drawRoute(canvas, data.route, project)
            fade(canvas, MAP_H - 320f, MAP_H.toFloat())

            var y = MAP_H - 40f
            y = drawBike(canvas, photo, data.bikeName, y)
            y = drawText(canvas, data.title, y + 36, 76f, WHITE, bold = true, maxLines = 2)
            y = drawText(canvas, data.date, y + 16, 38f, GRAY)
            drawStats(canvas, data.stats, y + 56)
            drawFooter(canvas, if (map != null) "Mapa © OpenStreetMap · OpenFreeMap" else null)
        }
    }
}

/** Story-sized image of a drag attempt: the headline time, the other metrics and the speed curve. */
suspend fun renderDragCard(context: Context, data: DragCardData): Bitmap {
    val photo = data.photoPath?.let { loadPhoto(it, 192) }
    return withContext(Dispatchers.Default) {
        createBitmap(W, H).also { bitmap ->
            val canvas = Canvas(bitmap)
            canvas.drawColor(BG)
            var y = drawBike(canvas, photo, data.bikeName, MARGIN + 40)
            y = drawText(canvas, data.date, y + 12, 38f, GRAY)
            y = drawText(canvas, data.headlineLabel, y + 120, 56f, GRAY, bold = true)
            y = drawText(canvas, data.headlineValue, y, 240f, WHITE, bold = true)
            y = drawBadge(canvas, data.badge, data.badgeColor, y + 24)
            y += 56
            val label = paint(48f, GRAY)
            val value = paint(48f, WHITE, bold = true).apply { textAlign = Paint.Align.RIGHT }
            data.others.take(5).forEach { (name, time) ->
                y += 76
                canvas.drawText(name, MARGIN, y, label)
                canvas.drawText(time, W - MARGIN, y, value)
            }
            drawCurve(canvas, data.curveTimeS, data.curveSpeedKmh, RectF(MARGIN, max(y + 96, 1260f), W - MARGIN, H - 220f))
            drawFooter(canvas)
        }
    }
}

private class MapImage(val bitmap: Bitmap, val project: (LatLon) -> PointF)

/** A real map under the route; null offline or on any error, and the card falls back to a plain backdrop. */
private suspend fun snapshot(context: Context, points: List<LatLon>, width: Int, height: Int): MapImage? = withContext(Dispatchers.Main) {
    withTimeoutOrNull(15_000) {
        suspendCancellableCoroutine { cont ->
            runCatching {
                MapLibre.getInstance(context)
                val bounds = padded(points, 0.18)
                val options = MapSnapshotter.Options((width / MAP_RATIO).toInt(), (height / MAP_RATIO).toInt())
                    .withPixelRatio(MAP_RATIO)
                    .withRegion(bounds)
                    .withStyleBuilder(Style.Builder().fromUri(STYLE_DARK))
                val snapshotter = MapSnapshotter(context, options)
                cont.invokeOnCancellation { snapshotter.cancel() }
                snapshotter.start(
                    { snap ->
                        val scale = width.toFloat() / snap.bitmap.width
                        // Project every point now: the snapshot is only valid inside this callback
                        val cache = HashMap<LatLon, PointF>()
                        points.forEach { p -> cache[p] = snap.pixelForLatLng(LatLng(p.lat, p.lon)).let { PointF(it.x * scale, it.y * scale) } }
                        val image = snap.bitmap.copy(Bitmap.Config.ARGB_8888, false)
                        val result = if (isBlank(image)) {
                            Log.w(TAG, "Map snapshot came back blank, using the plain backdrop")
                            null
                        } else {
                            MapImage(image) { p -> cache[p] ?: PointF() }
                        }
                        if (cont.isActive) cont.resume(result)
                    },
                    { if (cont.isActive) cont.resume(null) },
                )
            }.onFailure { if (cont.isActive) cont.resume(null) }
        }
    }
}

/**
 * Some GPUs (the emulator's among them) render snapshots empty: only the logo, drawn by the SDK
 * on top, shows. Checks the upper part of the image, away from the logo, for any painted pixel.
 */
private fun isBlank(bitmap: Bitmap): Boolean {
    val stepX = (bitmap.width / 24).coerceAtLeast(1)
    val stepY = (bitmap.height / 24).coerceAtLeast(1)
    val first = bitmap[0, 0]
    for (y in 0 until bitmap.height * 3 / 4 step stepY) {
        for (x in 0 until bitmap.width step stepX) {
            if (bitmap[x, y] != first) return false
        }
    }
    return true
}

private fun padded(points: List<LatLon>, fraction: Double): LatLngBounds {
    val minLat = points.minOf { it.lat }
    val maxLat = points.maxOf { it.lat }
    val minLon = points.minOf { it.lon }
    val maxLon = points.maxOf { it.lon }
    val dLat = max(maxLat - minLat, 0.002) * fraction
    val dLon = max(maxLon - minLon, 0.002) * fraction
    return LatLngBounds.from(maxLat + dLat * 2, maxLon + dLon, minLat - dLat * 3, minLon - dLon)
}

/** Equirectangular fit of the route into [box], for the card without map tiles. */
private fun fitProjection(points: List<LatLon>, box: RectF): (LatLon) -> PointF {
    if (points.isEmpty()) return { PointF(box.centerX(), box.centerY()) }
    val k = cos(Math.toRadians(points.map { it.lat }.average()))
    val minX = points.minOf { it.lon * k }
    val maxX = points.maxOf { it.lon * k }
    val minY = points.minOf { it.lat }
    val maxY = points.maxOf { it.lat }
    val scale = min(box.width() / max(maxX - minX, 1e-9), box.height() / max(maxY - minY, 1e-9))
    val offX = box.left + (box.width() - (maxX - minX) * scale) / 2
    val offY = box.top + (box.height() - (maxY - minY) * scale) / 2
    return { p -> PointF((offX + (p.lon * k - minX) * scale).toFloat(), (offY + (maxY - p.lat) * scale).toFloat()) }
}

private fun drawGridBackdrop(canvas: Canvas) {
    val line = Paint().apply { color = colors.grid.toArgb(); strokeWidth = 2f }
    var x = 0f
    while (x < W) {
        canvas.drawLine(x, 0f, x, MAP_H.toFloat(), line)
        x += 120f
    }
    var y = 0f
    while (y < MAP_H) {
        canvas.drawLine(0f, y, W.toFloat(), y, line)
        y += 120f
    }
}

private fun drawRoute(canvas: Canvas, route: List<RouteSegment>, project: (LatLon) -> PointF) {
    val casing = stroke(18f, BG)
    route.forEach { canvas.drawPath(pathOf(it.points, project), casing) }
    route.forEach { segment ->
        canvas.drawPath(pathOf(segment.points, project), stroke(10f, colors.speedRamp[ChartColors.speedClass(segment.band)].toArgb()))
    }
    val first = route.firstOrNull()?.points?.firstOrNull()
    val last = route.lastOrNull()?.points?.lastOrNull()
    val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 6f }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    first?.let(project)?.let { p ->
        canvas.drawCircle(p.x, p.y, 16f, fill.apply { color = WHITE })
        canvas.drawCircle(p.x, p.y, 16f, ring.apply { color = BG })
    }
    last?.let(project)?.let { p ->
        canvas.drawCircle(p.x, p.y, 16f, fill.apply { color = BG })
        canvas.drawCircle(p.x, p.y, 16f, ring.apply { color = WHITE })
    }
}

private fun pathOf(points: List<LatLon>, project: (LatLon) -> PointF) = Path().apply {
    points.forEachIndexed { i, p ->
        val xy = project(p)
        if (i == 0) moveTo(xy.x, xy.y) else lineTo(xy.x, xy.y)
    }
}

private fun stroke(width: Float, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = width
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
    this.color = color
}

/** Blends the bottom of the map into the card background. */
private fun fade(canvas: Canvas, from: Float, to: Float) {
    val paint = Paint().apply { shader = LinearGradient(0f, from, 0f, to, BG and 0x00FFFFFF, BG, Shader.TileMode.CLAMP) }
    canvas.drawRect(0f, from, W.toFloat(), to, paint)
}

/** Round photo (or a plain dot) and the bike name; returns the y below it. */
private fun drawBike(canvas: Canvas, photo: Bitmap?, name: String, top: Float): Float {
    val size = 112f
    val cx = MARGIN + size / 2
    val cy = top + size / 2
    if (photo == null) {
        // No photo: the name alone, aligned with the text below
        canvas.drawText(TextUtils.ellipsize(name, paint(44f, WHITE, bold = true), W - MARGIN * 2, TextUtils.TruncateAt.END).toString(), MARGIN, cy + 16, paint(44f, WHITE, bold = true))
        return top + size
    }
    run {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                val s = size / min(photo.width, photo.height)
                setLocalMatrix(
                    Matrix().apply {
                        setScale(s, s)
                        postTranslate(cx - photo.width * s / 2, cy - photo.height * s / 2)
                    },
                )
            }
        }
        canvas.drawCircle(cx, cy, size / 2, paint)
    }
    val text = paint(44f, WHITE, bold = true)
    val shown = TextUtils.ellipsize(name, text, W - MARGIN * 2 - size - 32, TextUtils.TruncateAt.END).toString()
    canvas.drawText(shown, MARGIN + size + 32, cy + 16, text)
    return top + size
}

/** Draws wrapped text with its top at [top]; returns the y below it. */
private fun drawText(canvas: Canvas, text: String, top: Float, size: Float, color: Int, bold: Boolean = false, maxLines: Int = 1): Float {
    val width = (W - MARGIN * 2).toInt()
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint(size, color, bold), width)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(false)
        .build()
    canvas.withSave {
        translate(MARGIN, top)
        layout.draw(this)
    }
    return top + layout.height
}

/** Two columns of label over value-with-unit. */
private fun drawStats(canvas: Canvas, stats: List<Triple<String, String, String>>, top: Float) {
    val label = paint(34f, GRAY)
    val value = paint(92f, WHITE, bold = true)
    val unit = paint(40f, GRAY)
    val colW = (W - MARGIN * 2) / 2
    stats.take(4).forEachIndexed { i, (name, number, u) ->
        val x = MARGIN + (i % 2) * colW
        val y = top + (i / 2) * 190f
        canvas.drawText(name, x, y + 34, label)
        canvas.drawText(number, x, y + 136, value)
        if (u.isNotEmpty()) canvas.drawText(u, x + value.measureText(number) + 14, y + 136, unit)
    }
}

private fun drawBadge(canvas: Canvas, text: String, color: Int, top: Float): Float {
    val p = paint(40f, color, bold = true)
    val w = p.measureText(text) + 56
    val rect = RectF(MARGIN, top, MARGIN + w, top + 76)
    canvas.drawRoundRect(rect, 38f, 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = (color and 0x00FFFFFF) or 0x29000000 })
    canvas.drawText(text, MARGIN + 28, top + 52, p)
    return rect.bottom
}

/** Speed over time: one line, a light wash and the 0 / top ticks. */
private fun drawCurve(canvas: Canvas, xs: DoubleArray, ys: DoubleArray, box: RectF) {
    if (xs.size < 2 || box.height() < 200) return
    val maxX = xs.last().coerceAtLeast(1e-6)
    val maxY = (ys.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val px = { i: Int -> box.left + (xs[i] / maxX).toFloat() * box.width() }
    val py = { i: Int -> box.bottom - (ys[i] / maxY).toFloat() * box.height() }
    canvas.drawLine(box.left, box.bottom, box.right, box.bottom, Paint().apply { color = colors.axis.toArgb(); strokeWidth = 2f })
    val line = Path()
    val area = Path().apply { moveTo(px(0), box.bottom) }
    xs.indices.forEach { i ->
        if (i == 0) line.moveTo(px(i), py(i)) else line.lineTo(px(i), py(i))
        area.lineTo(px(i), py(i))
    }
    area.lineTo(px(xs.lastIndex), box.bottom)
    area.close()
    val blue = colors.series1.toArgb()
    canvas.drawPath(area, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (blue and 0x00FFFFFF) or 0x1A000000 })
    canvas.drawPath(line, stroke(6f, blue))
    val tick = paint(32f, GRAY)
    canvas.drawText("${maxY.toInt()} km/h", box.left, box.top - 16, tick)
    canvas.drawText(String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f s", maxX), box.right - tick.measureText("00,0 s"), box.bottom + 48, tick)
}

/** Wordmark and, under a real map, the tile attribution the OpenStreetMap license asks for. */
private fun drawFooter(canvas: Canvas, attribution: String? = null) {
    val p = paint(40f, GRAY, bold = true).apply { letterSpacing = 0.3f }
    canvas.drawText("GIRO", MARGIN, H - 96f, p)
    attribution?.let {
        val small = paint(26f, GRAY).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(it, W - MARGIN, H - 100f, small)
    }
}

private fun paint(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = size
    this.color = color
    typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
}

private suspend fun loadPhoto(path: String, maxPx: Int): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()
}
