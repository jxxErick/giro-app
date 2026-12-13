package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.GpsSample
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object GeoService {
    /** Mean Earth radius (IUGG), in meters. */
    const val EARTH_RADIUS_M = 6_371_008.8

    /** Great-circle distance in meters (Haversine). */
    fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val h = sin(dLat / 2).let { it * it } +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(h)))
    }

    fun distanceM(a: GpsSample, b: GpsSample): Double = distanceM(a.lat, a.lon, b.lat, b.lon)

    /** Doppler speed when the fix has it, else the speed implied by the positions. */
    fun speedMps(previous: GpsSample?, current: GpsSample): Double {
        current.speedMps?.let { return it }
        if (previous == null) return 0.0
        val dt = current.timeS - previous.timeS
        return if (dt > 0) distanceM(previous, current) / dt else 0.0
    }
}
