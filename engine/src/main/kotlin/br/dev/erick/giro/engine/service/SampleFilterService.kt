package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.GpsSample

/** Drops fixes that would poison distance and max speed (RF12, docs/02-design.md §6.1). */
class SampleFilterService(
    private val maxHorizontalAccM: Double = 50.0,
    private val jumpToleranceMps: Double = 30.0,
    private val maxSpeedWithoutDopplerMps: Double = 100.0,
    /** After a long signal gap (tunnel) the straight line between fixes is trusted. */
    private val gapResetS: Double = 10.0,
) {

    fun filter(samples: List<GpsSample>): List<GpsSample> {
        val kept = ArrayList<GpsSample>(samples.size)
        for (sample in samples) {
            if (accept(kept.lastOrNull(), sample)) kept += sample
        }
        return kept
    }

    /** Same rule for one fix at a time, used while recording. */
    fun accept(previous: GpsSample?, sample: GpsSample): Boolean {
        if (sample.lat !in -90.0..90.0 || sample.lon !in -180.0..180.0) return false
        if ((sample.horizontalAccM ?: 0.0) > maxHorizontalAccM) return false
        if (previous == null) return true
        val dt = sample.timeS - previous.timeS
        if (dt <= 0) return false
        if (dt > gapResetS || sample.segment != previous.segment) return true
        val positionalSpeed = GeoService.distanceM(previous, sample) / dt
        val reported = listOfNotNull(previous.speedMps, sample.speedMps).maxOrNull()
        return if (reported != null) {
            positionalSpeed <= reported + jumpToleranceMps
        } else {
            positionalSpeed <= maxSpeedWithoutDopplerMps
        }
    }
}
