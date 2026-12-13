package br.dev.erick.giro.dto

import br.dev.erick.giro.engine.model.DragLiveState
import br.dev.erick.giro.engine.model.LiveRideStats

enum class RecordingMode { RIDE, DRAG }

/** How good the last fix was, for the GPS badge on the live screens (RF12). */
data class GpsQuality(
    val hasFix: Boolean = false,
    val horizontalAccM: Double? = null,
    val speedAccMps: Double? = null,
    val satellites: Int? = null,
    val fixAgeMs: Long = 0,
) {
    val level: GpsLevel
        get() = when {
            !hasFix || fixAgeMs > 5_000 -> GpsLevel.NONE
            (horizontalAccM ?: 99.0) <= 8 && (satellites ?: 0) >= 8 -> GpsLevel.GOOD
            (horizontalAccM ?: 99.0) <= 20 -> GpsLevel.FAIR
            else -> GpsLevel.POOR
        }
}

enum class GpsLevel { NONE, POOR, FAIR, GOOD }

/**
 * A drag attempt that was just saved: the metrics that beat the bike's record and the records
 * as they were before it, for the "+0,32 s do seu melhor" line (RF34).
 */
data class SavedAttempt(val attemptId: Long, val newRecords: Set<String>, val previousBests: Map<String, Double> = emptyMap())

/** Everything the live screens and the notification show while recording. */
data class RecordingState(
    val active: Boolean = false,
    val mode: RecordingMode = RecordingMode.RIDE,
    val bikeId: Long = 0,
    val bikeName: String = "",
    val rideId: Long? = null,
    val dragSessionId: Long? = null,
    val startedAt: Long = 0,
    val paused: Boolean = false,
    val elapsedMs: Long = 0,
    val stats: LiveRideStats = LiveRideStats.EMPTY,
    val gps: GpsQuality = GpsQuality(),
    val drag: DragLiveState = DragLiveState.INITIAL,
    val lastAttempt: SavedAttempt? = null,
    val attempts: Int = 0,
    val replay: Boolean = false,
    val error: String? = null,
) {
    companion object {
        val IDLE = RecordingState()
    }
}
