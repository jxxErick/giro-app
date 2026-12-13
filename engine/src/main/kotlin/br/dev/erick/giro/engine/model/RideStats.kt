package br.dev.erick.giro.engine.model

data class RideStats(
    val distanceM: Double,
    val totalTimeS: Double,
    val movingTimeS: Double,
    val avgSpeedMps: Double,
    val avgMovingSpeedMps: Double,
    val maxSpeedMps: Double,
    val maxSpeedPoint: LatLon?,
    val minAltitudeM: Double?,
    val maxAltitudeM: Double?,
    val elevationGainM: Double,
    val maxAccelG: Double,
    val maxBrakeG: Double,
    val sampleRateHz: Double,
    val gapCount: Int,
    val splits: List<Split>,
) {
    companion object {
        val EMPTY = RideStats(
            distanceM = 0.0, totalTimeS = 0.0, movingTimeS = 0.0, avgSpeedMps = 0.0, avgMovingSpeedMps = 0.0,
            maxSpeedMps = 0.0, maxSpeedPoint = null, minAltitudeM = null, maxAltitudeM = null,
            elevationGainM = 0.0, maxAccelG = 0.0, maxBrakeG = 0.0, sampleRateHz = 0.0, gapCount = 0,
            splits = emptyList(),
        )
    }
}

/** One full kilometer of the ride (the last partial km is not a split). */
data class Split(val km: Int, val timeS: Double, val avgSpeedMps: Double)

/** Map color bands (docs/02-design.md §6.2). */
enum class SpeedBand(val minKmh: Double, val maxKmh: Double) {
    CRAWL(0.0, 30.0),
    CITY(30.0, 60.0),
    ROAD(60.0, 90.0),
    FAST(90.0, 120.0),
    VERY_FAST(120.0, 150.0),
    EXTREME(150.0, Double.POSITIVE_INFINITY),
    ;

    companion object {
        fun of(speedKmh: Double): SpeedBand = entries.last { speedKmh >= it.minKmh || it == CRAWL }
    }
}

/** A stretch of the route drawn with one color. */
data class RouteSegment(val band: SpeedBand, val points: List<LatLon>)

/** One filtered fix ready for the charts and the map cursor; time and distance from the start. */
data class ProfilePoint(
    val timeS: Double,
    val distanceM: Double,
    val speedKmh: Double,
    val altitudeM: Double?,
    val position: LatLon,
)

/** Numbers for the live screen. */
data class LiveRideStats(
    val distanceM: Double,
    val movingTimeS: Double,
    val speedMps: Double,
    val maxSpeedMps: Double,
    val avgMovingSpeedMps: Double,
    val autoPaused: Boolean,
) {
    companion object {
        val EMPTY = LiveRideStats(0.0, 0.0, 0.0, 0.0, 0.0, autoPaused = false)
    }
}
