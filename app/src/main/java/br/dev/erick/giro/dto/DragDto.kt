package br.dev.erick.giro.dto

import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.engine.model.MetricSummary
import br.dev.erick.giro.model.Bike
import br.dev.erick.giro.model.DragAttempt
import br.dev.erick.giro.model.DragAttemptResult

/** An attempt of the session with its results by metric key; [number] counts from 1. */
data class AttemptRow(val attempt: DragAttempt, val results: Map<String, DragAttemptResult>, val number: Int)

data class DragState(
    val loading: Boolean = true,
    val warningAccepted: Boolean = false,
    val bike: Bike? = null,
    val metrics: List<DragMetric> = emptyList(),
    val rollout: Boolean = false,
    val recording: RecordingState = RecordingState.IDLE,
    /** The session on screen: the running one, or the one that just ended. */
    val sessionId: Long? = null,
    val attempts: List<AttemptRow> = emptyList(),
    val summary: List<MetricSummary> = emptyList(),
    val replayFile: String? = null,
    val starting: Boolean = false,
    val message: String? = null,
) {
    val dragActive: Boolean get() = recording.active && recording.mode == RecordingMode.DRAG
    val rideActive: Boolean get() = recording.active && recording.mode == RecordingMode.RIDE
}

/** Another attempt the curve can be laid over (RF36). */
data class CompareOption(val attempt: DragAttempt, val bikeName: String)

data class DragRunState(
    val loading: Boolean = true,
    val attempt: DragAttempt? = null,
    val bikeName: String = "",
    val bikePhoto: String? = null,
    val results: List<DragAttemptResult> = emptyList(),
    val curve: CurveData? = null,
    val options: List<CompareOption> = emptyList(),
    val compareWith: CompareOption? = null,
    val compareCurve: CurveData? = null,
    val deleted: Boolean = false,
)

class CurveData(val timeS: DoubleArray, val speedKmh: DoubleArray)

/** A metric in the drag metrics editor; defaults can only be switched off, custom ones removed. */
data class MetricOption(val metric: DragMetric, val enabled: Boolean, val custom: Boolean)

enum class MetricKind(val label: String) {
    SPEED("Velocidade"),
    DISTANCE("Distância"),
    BRAKING("Frenagem"),
}

data class DragMetricsState(
    val options: List<MetricOption> = emptyList(),
    val kind: MetricKind = MetricKind.SPEED,
    val from: String = "",
    val to: String = "",
    val error: String? = null,
)
