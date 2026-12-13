package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.GpsSample
import br.dev.erick.giro.engine.model.LiveRideStats
import br.dev.erick.giro.engine.model.STANDARD_GRAVITY
import br.dev.erick.giro.engine.model.kmhToMps
import kotlin.math.abs

/**
 * Running totals for the live screen, one fix at a time (RF10, RF13). The final numbers come from
 * [RideAnalysisService] when the ride ends.
 */
class LiveRideService(
    private val filter: SampleFilterService = SampleFilterService(),
    private val minDistanceSpeedMps: Double = 0.5,
    private val movingSpeedMps: Double = 3.0.kmhToMps(),
    private val autoPauseAfterS: Double = 5.0,
    private val maxMovingGapS: Double = 10.0,
    private val maxSpeedAccMps: Double = 1.5,
    private val maxJumpG: Double = 1.5,
) {
    private var last: GpsSample? = null
    private var lastSpeed = 0.0
    private var distance = 0.0
    private var moving = 0.0
    private var maxSpeed = 0.0
    private var stillSinceS: Double? = null
    private var autoPaused = false

    /** Returns false when the fix was filtered out. */
    fun onSample(sample: GpsSample): Boolean {
        val previous = last
        if (!filter.accept(previous, sample)) return false
        val speed = GeoService.speedMps(previous?.takeIf { it.segment == sample.segment }, sample)

        if (previous != null && previous.segment == sample.segment) {
            val dt = sample.timeS - previous.timeS
            val avg = (speed + lastSpeed) / 2
            if (avg > minDistanceSpeedMps) distance += GeoService.distanceM(previous, sample)
            if (dt <= maxMovingGapS && avg >= movingSpeedMps) moving += dt
            val plausible = abs(speed - lastSpeed) / dt / STANDARD_GRAVITY <= maxJumpG
            val accurate = (sample.speedAccMps ?: 0.0) <= maxSpeedAccMps
            if (plausible && accurate && speed > maxSpeed) maxSpeed = speed
        } else if ((sample.speedAccMps ?: 0.0) <= maxSpeedAccMps && previous == null) {
            maxSpeed = maxOf(maxSpeed, speed)
        }

        if (speed < movingSpeedMps) {
            val since = stillSinceS ?: sample.timeS.also { stillSinceS = it }
            autoPaused = sample.timeS - since >= autoPauseAfterS
        } else {
            stillSinceS = null
            autoPaused = false
        }

        last = sample
        lastSpeed = speed
        return true
    }

    fun stats(): LiveRideStats = LiveRideStats(
        distanceM = distance,
        movingTimeS = moving,
        speedMps = lastSpeed,
        maxSpeedMps = maxSpeed,
        avgMovingSpeedMps = if (moving > 0) distance / moving else 0.0,
        autoPaused = autoPaused,
    )

    /** Rebuilds the totals after the process was restarted (RF09). */
    fun restore(samples: List<GpsSample>) {
        samples.forEach { onSample(it) }
    }
}
