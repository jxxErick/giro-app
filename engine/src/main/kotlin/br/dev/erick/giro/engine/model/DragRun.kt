package br.dev.erick.giro.engine.model

enum class LaunchSource { ACCELEROMETER, GPS }

/** The instant the bike started moving and the acceleration right after it. */
data class Launch(val timeS: Double, val source: LaunchSource, val initialAccelMps2: Double)

/** A point of the speed curve, [timeS] counted from the timer start. */
data class CurvePoint(val timeS: Double, val speedKmh: Double)

data class DragRun(
    val launch: Launch,
    /** Launch plus the rollout time, when the rollout is on. */
    val startTimeS: Double,
    val startedAtEpochMs: Long,
    val results: List<DragResult>,
    val curve: List<CurvePoint>,
    val peakSpeedKmh: Double,
    val maxAccelG: Double,
    val slopePct: Double?,
    val confidence: ConfidenceReport,
) {
    fun result(metric: DragMetric): DragResult? = results.firstOrNull { it.metric == metric }
}

enum class DragPhase { WAIT_STOP, ARMED, RUNNING, FINISHED }

/** What the drag screen shows after each sample. [lastRun] survives until the next run ends. */
data class DragLiveState(
    val phase: DragPhase,
    val speedKmh: Double,
    val elapsedS: Double,
    val partialResults: List<DragResult>,
    val lastRun: DragRun?,
) {
    companion object {
        val INITIAL = DragLiveState(DragPhase.WAIT_STOP, 0.0, 0.0, emptyList(), null)
    }
}

/** Best, mean and spread of one metric across the reliable attempts of a session. */
data class MetricSummary(val metric: DragMetric, val count: Int, val bestS: Double, val meanS: Double, val stdDevS: Double)

/** Input of the session summary: one attempt with its metric times. */
data class SessionAttempt(val confidence: Confidence, val timesS: Map<DragMetric, Double>)
