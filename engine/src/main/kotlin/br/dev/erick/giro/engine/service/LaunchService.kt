package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.AccelSample
import br.dev.erick.giro.engine.model.GpsSample
import br.dev.erick.giro.engine.model.Launch
import br.dev.erick.giro.engine.model.LaunchSource
import br.dev.erick.giro.engine.model.kmhToMps
import kotlin.math.sqrt

/** Finds the instant the bike started moving (RF30–RF32, docs/02-design.md §6.3). */
class LaunchService(
    private val stationaryMps: Double = 1.0.kmhToMps(),
    private val accelThresholdMps2: Double = 1.0,
    private val accelHoldS: Double = 0.1,
    private val baselineWindowS: Double = 1.0,
    private val accelLookBackS: Double = 0.5,
) {

    /**
     * [stopIndex] is the last stopped fix before the bike moved. Returns null when no moving fix
     * follows it.
     */
    fun estimate(samples: List<GpsSample>, stopIndex: Int, accel: List<AccelSample>): Launch? {
        val stop = samples[stopIndex]
        val movingIndex = (stopIndex + 1 until samples.size)
            .firstOrNull { (samples[it].speedMps ?: 0.0) > stationaryMps } ?: return null
        val first = samples[movingIndex]
        val t0 = stop.timeS
        val t1 = first.timeS
        val v1 = first.speedMps ?: return null

        val second = samples.getOrNull(movingIndex + 1)
            ?.takeIf { (it.speedMps ?: 0.0) > v1 && it.timeS > t1 }
        val slope = if (second != null) {
            (second.speedMps!! - v1) / (second.timeS - t1)
        } else {
            v1 / (t1 - t0)
        }
        val gpsLaunch = (t1 - v1 / slope).coerceIn(t0, t1)

        val accelLaunch = fromAccelerometer(accel, t0, t1)
        val launch = accelLaunch ?: gpsLaunch
        val initialAccel = if (t1 > launch) v1 / (t1 - launch) else slope
        return Launch(
            timeS = launch,
            source = if (accelLaunch != null) LaunchSource.ACCELEROMETER else LaunchSource.GPS,
            initialAccelMps2 = initialAccel,
        )
    }

    /** Seconds the bike takes to cover the rollout distance at the initial acceleration. */
    fun rolloutTimeS(rolloutM: Double, initialAccelMps2: Double): Double =
        if (rolloutM > 0 && initialAccelMps2 > 0) sqrt(2 * rolloutM / initialAccelMps2) else 0.0

    /** First moment the acceleration stays above the resting baseline for [accelHoldS]. */
    private fun fromAccelerometer(accel: List<AccelSample>, t0: Double, t1: Double): Double? {
        val earliest = t0 - accelLookBackS
        val baseline = accel
            .filter { it.timeS >= earliest - baselineWindowS && it.timeS < earliest }
            .map { it.magnitudeMps2 }
            .median() ?: return null
        val candidates = accel.filter { it.timeS >= earliest && it.timeS <= t1 }
        for (candidate in candidates) {
            if (candidate.magnitudeMps2 - baseline <= accelThresholdMps2) continue
            val start = candidate.timeS
            val window = accel.filter { it.timeS >= start && it.timeS <= start + accelHoldS + 1e-9 }
            val span = window.last().timeS - start
            if (span >= accelHoldS * 0.8 && window.all { it.magnitudeMps2 - baseline > accelThresholdMps2 }) {
                return start
            }
        }
        return null
    }
}
