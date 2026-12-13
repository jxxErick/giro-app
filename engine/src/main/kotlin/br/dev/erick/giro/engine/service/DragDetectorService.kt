package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.AccelSample
import br.dev.erick.giro.engine.model.ConfidenceLimits
import br.dev.erick.giro.engine.model.DragLiveState
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.engine.model.DragPhase
import br.dev.erick.giro.engine.model.DragRun
import br.dev.erick.giro.engine.model.GpsSample
import br.dev.erick.giro.engine.model.kmhToMps
import br.dev.erick.giro.engine.model.mpsToKmh

/**
 * Live state machine of the drag mode (RF29, docs/02-design.md §6.3): arms when the bike stops,
 * runs on the launch and measures when it stops again. Not thread-safe: feed it from one thread.
 */
class DragDetectorService(
    private val metrics: List<DragMetric> = DragMetric.DEFAULTS,
    private val rolloutM: Double = 0.0,
    private val limits: ConfidenceLimits = ConfidenceLimits(),
    private val analysis: DragAnalysisService = DragAnalysisService(),
    private val stationaryMps: Double = 1.0.kmhToMps(),
    private val startMps: Double = 3.0.kmhToMps(),
    private val armAfterS: Double = 2.0,
    private val finishStillS: Double = 1.0,
    private val maxRunS: Double = 90.0,
    private val minPeakKmh: Double = 15.0,
    private val historyS: Double = 5.0,
) {
    private var phase = DragPhase.WAIT_STOP
    private var stillSinceS: Double? = null
    private val history = ArrayDeque<GpsSample>()
    private val run = mutableListOf<GpsSample>()
    private val accel = ArrayDeque<AccelSample>()
    private var runStartS = 0.0
    private var lastRun: DragRun? = null

    var state: DragLiveState = DragLiveState.INITIAL
        private set

    fun onAccel(sample: AccelSample) {
        accel.addLast(sample)
        val keepFrom = sample.timeS - (maxRunS + historyS + 2.0)
        while (accel.isNotEmpty() && accel.first().timeS < keepFrom) accel.removeFirst()
    }

    fun onSample(sample: GpsSample): DragLiveState {
        val speed = sample.speedMps ?: return state
        val still = speed < stationaryMps
        stillSinceS = if (still) stillSinceS ?: sample.timeS else null

        when (phase) {
            DragPhase.RUNNING -> {
                run += sample
                val stopped = stillSinceS?.let { sample.timeS - it >= finishStillS } == true
                if (stopped || sample.timeS - runStartS >= maxRunS) finish(sample, stopped)
            }
            else -> {
                remember(sample)
                when {
                    phase == DragPhase.ARMED && speed >= startMps -> {
                        phase = DragPhase.RUNNING
                        runStartS = sample.timeS
                        run.clear()
                        run.addAll(history)
                    }
                    still && sample.timeS - stillSinceS!! >= armAfterS -> phase = DragPhase.ARMED
                    !still && phase != DragPhase.ARMED -> phase = DragPhase.WAIT_STOP
                }
            }
        }

        state = DragLiveState(
            phase = phase,
            speedKmh = speed.mpsToKmh(),
            elapsedS = if (phase == DragPhase.RUNNING) sample.timeS - runStartS else 0.0,
            partialResults = if (phase == DragPhase.RUNNING) measure()?.results.orEmpty() else emptyList(),
            lastRun = lastRun,
        )
        return state
    }

    private fun remember(sample: GpsSample) {
        history.addLast(sample)
        while (history.isNotEmpty() && history.first().timeS < sample.timeS - historyS) history.removeFirst()
    }

    private fun finish(sample: GpsSample, stopped: Boolean) {
        val measured = measure()
        if (measured != null && measured.peakSpeedKmh >= minPeakKmh) lastRun = measured
        phase = if (stopped) DragPhase.FINISHED else DragPhase.WAIT_STOP
        history.clear()
        if (stopped) history.addAll(run.filter { it.timeS >= stillSinceS!! }) else history.addLast(sample)
        run.clear()
    }

    private fun measure(): DragRun? = analysis.analyze(run, accel.toList(), metrics, rolloutM, limits)
}
