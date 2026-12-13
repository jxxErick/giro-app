package br.dev.erick.giro.engine.model

/**
 * One GNSS fix in SI units. [elapsedNanos] is the monotonic clock shared with the motion sensors;
 * [epochMs] is only for display and export.
 */
data class GpsSample(
    val elapsedNanos: Long,
    val epochMs: Long,
    val lat: Double,
    val lon: Double,
    val altitudeM: Double? = null,
    val speedMps: Double? = null,
    val bearingDeg: Double? = null,
    val horizontalAccM: Double? = null,
    val speedAccMps: Double? = null,
    val satellites: Int? = null,
    /** Goes up after every manual pause, so distance never joins points across a pause. */
    val segment: Int = 0,
) {
    val timeS: Double get() = elapsedNanos / 1e9
}

/** Linear acceleration magnitude (gravity removed), from the motion sensors. */
data class AccelSample(val elapsedNanos: Long, val magnitudeMps2: Double) {
    val timeS: Double get() = elapsedNanos / 1e9
}

data class LatLon(val lat: Double, val lon: Double)
