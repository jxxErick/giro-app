package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.AccelSample
import br.dev.erick.giro.engine.model.GpsSample
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Synthetic tracks with exact answers: the bike rides north along one meridian. */
object Tracks {
    const val LAT0 = -23.55
    const val LON0 = -46.63
    const val EPOCH0 = 1_765_000_000_000L

    fun latNorthOf(distanceM: Double) = LAT0 + Math.toDegrees(distanceM / GeoService.EARTH_RADIUS_M)

    fun sample(
        timeS: Double,
        distanceM: Double,
        speedMps: Double?,
        altitudeM: Double? = 700.0,
        horizontalAccM: Double? = 3.0,
        speedAccMps: Double? = 0.3,
        satellites: Int? = 12,
        segment: Int = 0,
    ) = GpsSample(
        elapsedNanos = (timeS * 1e9).roundToLong(),
        epochMs = EPOCH0 + (timeS * 1000).roundToLong(),
        lat = latNorthOf(distanceM),
        lon = LON0,
        altitudeM = altitudeM,
        speedMps = speedMps,
        horizontalAccM = horizontalAccM,
        speedAccMps = speedAccMps,
        satellites = satellites,
        segment = segment,
    )

    fun grid(fromS: Double, toS: Double, rateHz: Double = 1.0): List<Double> {
        val n = ((toS - fromS) * rateHz).roundToInt()
        return (0..n).map { fromS + it / rateHz }
    }

    /** Accelerometer at 50 Hz: [baseline] while stopped, [launchAccel] from [launchS] on. */
    fun accel(fromS: Double, toS: Double, launchS: Double, launchAccel: Double, baseline: Double = 0.15) =
        grid(fromS, toS, 50.0).map { t ->
            AccelSample((t * 1e9).roundToLong(), if (t >= launchS) launchAccel else baseline)
        }
}

/**
 * Stopped until [launchS], constant [accel] up to [topMps], [cruiseS] seconds at the top speed,
 * then constant [brake] down to a stop (no braking when [brake] is 0).
 */
class Motion(
    private val launchS: Double,
    private val accel: Double,
    private val topMps: Double,
    private val cruiseS: Double = 0.0,
    private val brake: Double = 0.0,
) {
    private val tTop = launchS + topMps / accel
    private val tBrake = tTop + cruiseS
    private val tStop = if (brake > 0) tBrake + topMps / brake else Double.POSITIVE_INFINITY
    private val dTop = 0.5 * accel * (tTop - launchS) * (tTop - launchS)
    private val dBrake = dTop + topMps * cruiseS

    fun speed(t: Double): Double = when {
        t <= launchS -> 0.0
        t <= tTop -> accel * (t - launchS)
        t <= tBrake || brake == 0.0 -> topMps
        t <= tStop -> topMps - brake * (t - tBrake)
        else -> 0.0
    }

    fun distance(t: Double): Double = when {
        t <= launchS -> 0.0
        t <= tTop -> 0.5 * accel * (t - launchS) * (t - launchS)
        t <= tBrake || brake == 0.0 -> dTop + topMps * (t - tTop)
        t <= tStop -> (t - tBrake).let { tau -> dBrake + topMps * tau - 0.5 * brake * tau * tau }
        else -> dBrake + topMps * topMps / (2 * brake)
    }

    fun samples(
        fromS: Double,
        toS: Double,
        rateHz: Double = 1.0,
        altitude: (Double) -> Double? = { 700.0 },
    ): List<GpsSample> = Tracks.grid(fromS, toS, rateHz).map { t ->
        Tracks.sample(t, distance(t), speed(t), altitude(t))
    }
}
