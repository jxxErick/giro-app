package br.dev.erick.giro.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.dev.erick.giro.engine.model.LatLon
import br.dev.erick.giro.engine.model.RouteSegment
import br.dev.erick.giro.ui.chart.ChartColors
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Points worth a marker on the route (RF17). */
data class RouteMarkers(val start: LatLon?, val end: LatLon?, val maxSpeed: LatLon?)

/**
 * The ride on an OpenStreetMap base (OpenFreeMap styles, no key), colored by speed class.
 * [cursor] is the point picked on the charts (RF19).
 */
@Composable
fun RouteMap(
    route: List<RouteSegment>,
    markers: RouteMarkers,
    cursor: LatLon?,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val colors = if (dark) ChartColors.Dark else ChartColors.Light
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(dark) {
        mapView.getMapAsync { m ->
            map = m
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isTiltGesturesEnabled = false
            m.uiSettings.isCompassEnabled = false
            m.setStyle(Style.Builder().fromUri(if (dark) STYLE_DARK else STYLE_LIGHT)) { style = it }
        }
    }

    LaunchedEffect(style, route, markers) {
        val s = style ?: return@LaunchedEffect
        val m = map ?: return@LaunchedEffect
        drawRoute(s, route, markers, colors)
        val all = route.flatMap { it.points }
        if (all.size >= 2) {
            val bounds = LatLngBounds.Builder().includes(all.map { LatLng(it.lat, it.lon) }).build()
            m.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 64))
        } else {
            all.firstOrNull()?.let { m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(it.lat, it.lon), 15.0)) }
        }
    }

    LaunchedEffect(style, cursor) {
        val s = style ?: return@LaunchedEffect
        val source = s.getSourceAs<GeoJsonSource>(CURSOR_SOURCE) ?: return@LaunchedEffect
        source.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(cursor?.let { Feature.fromGeometry(it.point()) })))
    }

    Box(modifier.clip(RoundedCornerShape(16.dp))) {
        AndroidView(factory = { mapView })
        // Top corner: the bottom one holds the MapLibre and OpenStreetMap attribution
        SpeedLegend(colors, Modifier.align(Alignment.TopStart).padding(8.dp))
    }
}

/** Scale legend for the speed classes, so color is never the only key. */
@Composable
private fun SpeedLegend(colors: ChartColors, modifier: Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ChartColors.SPEED_CLASS_LABELS.forEachIndexed { i, label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(14.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.speedRamp[i]))
                Spacer(Modifier.width(3.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        Text("km/h", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun drawRoute(style: Style, route: List<RouteSegment>, markers: RouteMarkers, colors: ChartColors) {
    listOf(MARKER_LAYER, CURSOR_LAYER, ROUTE_LAYER, ROUTE_CASING).forEach { style.removeLayer(it) }
    listOf(ROUTE_SOURCE, MARKER_SOURCE, CURSOR_SOURCE).forEach { style.removeSource(it) }

    val lines = route.map { segment ->
        Feature.fromGeometry(LineString.fromLngLats(segment.points.map { it.point() })).apply {
            addNumberProperty("speed_class", ChartColors.speedClass(segment.band))
        }
    }
    style.addSource(GeoJsonSource(ROUTE_SOURCE, FeatureCollection.fromFeatures(lines)))

    val classColor = Expression.match(
        Expression.get("speed_class"),
        Expression.color(colors.speedRamp[0].toArgb()),
        *colors.speedRamp.mapIndexed { i, c -> Expression.stop(i, Expression.color(c.toArgb())) }.toTypedArray(),
    )
    // Surface casing keeps the route readable over busy streets
    style.addLayer(
        LineLayer(ROUTE_CASING, ROUTE_SOURCE).withProperties(
            PropertyFactory.lineColor(colors.surface.toArgb()),
            PropertyFactory.lineWidth(7f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        LineLayer(ROUTE_LAYER, ROUTE_SOURCE).withProperties(
            PropertyFactory.lineColor(classColor),
            PropertyFactory.lineWidth(4f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )

    val points = listOfNotNull(
        markers.start?.let { marker(it, "start") },
        markers.end?.let { marker(it, "end") },
        markers.maxSpeed?.let { marker(it, "max") },
    )
    style.addSource(GeoJsonSource(MARKER_SOURCE, FeatureCollection.fromFeatures(points)))
    style.addLayer(
        CircleLayer(MARKER_LAYER, MARKER_SOURCE).withProperties(
            PropertyFactory.circleRadius(6f),
            PropertyFactory.circleColor(
                Expression.match(
                    Expression.get("kind"),
                    Expression.color(colors.series1.toArgb()),
                    Expression.stop("start", Expression.color(START_COLOR)),
                    Expression.stop("end", Expression.color(colors.surface.toArgb())),
                    Expression.stop("max", Expression.color(colors.series2.toArgb())),
                ),
            ),
            // Finish is the start inverted: surface fill with a white ring
            PropertyFactory.circleStrokeColor(
                Expression.match(
                    Expression.get("kind"),
                    Expression.color(colors.surface.toArgb()),
                    Expression.stop("end", Expression.color(START_COLOR)),
                ),
            ),
            PropertyFactory.circleStrokeWidth(2.5f),
        ),
    )

    style.addSource(GeoJsonSource(CURSOR_SOURCE, FeatureCollection.fromFeatures(emptyList())))
    style.addLayer(
        CircleLayer(CURSOR_LAYER, CURSOR_SOURCE).withProperties(
            PropertyFactory.circleRadius(7f),
            PropertyFactory.circleColor(android.graphics.Color.WHITE),
            PropertyFactory.circleStrokeColor(colors.series1.toArgb()),
            PropertyFactory.circleStrokeWidth(3f),
        ),
    )
}

private fun marker(at: LatLon, kind: String) = Feature.fromGeometry(at.point()).apply { addStringProperty("kind", kind) }

private fun LatLon.point(): Point = Point.fromLngLat(lon, lat)

private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"
private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
private const val ROUTE_SOURCE = "giro-route"
private const val ROUTE_LAYER = "giro-route-line"
private const val ROUTE_CASING = "giro-route-casing"
private const val MARKER_SOURCE = "giro-markers"
private const val MARKER_LAYER = "giro-markers-circle"
private const val CURSOR_SOURCE = "giro-cursor"
private const val CURSOR_LAYER = "giro-cursor-circle"

private const val START_COLOR = 0xFFFFFFFF.toInt()
