package br.dev.erick.giro.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import br.dev.erick.giro.engine.model.Confidence
import br.dev.erick.giro.engine.model.ConfidenceIssue
import br.dev.erick.giro.engine.model.ConfidenceReason
import br.dev.erick.giro.engine.model.LaunchSource

/** A visit to the drag mode; groups the attempts made in a row (RF35). */
@Entity(
    tableName = "drag_session",
    foreignKeys = [ForeignKey(entity = Bike::class, parentColumns = ["id"], childColumns = ["bike_id"])],
    indices = [Index("bike_id")],
)
data class DragSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "bike_id") val bikeId: Long,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long? = null,
    val rollout: Boolean,
)

@Entity(
    tableName = "drag_attempt",
    foreignKeys = [
        ForeignKey(entity = DragSession::class, parentColumns = ["id"], childColumns = ["session_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Bike::class, parentColumns = ["id"], childColumns = ["bike_id"]),
    ],
    indices = [Index("session_id"), Index("bike_id")],
)
data class DragAttempt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "bike_id") val bikeId: Long,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    val confidence: Confidence,
    /** Encoded [ConfidenceIssue] list, see [issueList]. */
    val issues: String,
    @ColumnInfo(name = "slope_pct") val slopePct: Double?,
    @ColumnInfo(name = "launch_source") val launchSource: LaunchSource,
    @ColumnInfo(name = "max_accel_g") val maxAccelG: Double,
    @ColumnInfo(name = "peak_speed_kmh") val peakSpeedKmh: Double,
) {
    fun issueList(): List<ConfidenceIssue> = decodeIssues(issues)

    companion object {
        fun encodeIssues(issues: List<ConfidenceIssue>): String =
            issues.joinToString(";") { "${it.reason.name}:${it.level.name}:${it.value}" }

        fun decodeIssues(text: String): List<ConfidenceIssue> = text.split(';').filter { it.isNotBlank() }.mapNotNull { part ->
            val (reason, level, value) = part.split(':').takeIf { it.size == 3 } ?: return@mapNotNull null
            runCatching {
                ConfidenceIssue(ConfidenceReason.valueOf(reason), Confidence.valueOf(level), value.toDouble())
            }.getOrNull()
        }
    }
}

/** One measured metric of an attempt; [metricKey] is a [br.dev.erick.giro.engine.model.DragMetric] key. */
@Entity(
    tableName = "drag_result",
    foreignKeys = [
        ForeignKey(entity = DragAttempt::class, parentColumns = ["id"], childColumns = ["attempt_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("attempt_id"), Index("metric_key")],
)
data class DragAttemptResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "attempt_id") val attemptId: Long,
    @ColumnInfo(name = "metric_key") val metricKey: String,
    @ColumnInfo(name = "time_s") val timeS: Double,
    @ColumnInfo(name = "end_speed_kmh") val endSpeedKmh: Double?,
    @ColumnInfo(name = "distance_m") val distanceM: Double?,
)

/** A point of the speed curve of an attempt, for the chart and the overlay (RF36). */
@Entity(
    tableName = "drag_point",
    foreignKeys = [
        ForeignKey(entity = DragAttempt::class, parentColumns = ["id"], childColumns = ["attempt_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("attempt_id")],
)
data class DragPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "attempt_id") val attemptId: Long,
    @ColumnInfo(name = "t_s") val timeS: Double,
    @ColumnInfo(name = "speed_kmh") val speedKmh: Double,
)

/** Projection for records: best time of one metric. */
data class MetricBest(
    @ColumnInfo(name = "metric_key") val metricKey: String,
    @ColumnInfo(name = "best_s") val bestS: Double,
)

/** Projection for the record evolution chart (RF41). */
data class MetricHistoryPoint(
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "time_s") val timeS: Double,
    @ColumnInfo(name = "attempt_id") val attemptId: Long,
)

/** Projection for the records list: the best reliable time of a metric and where it came from. */
data class MetricRecord(
    @ColumnInfo(name = "metric_key") val metricKey: String,
    @ColumnInfo(name = "best_s") val bestS: Double,
    @ColumnInfo(name = "attempt_id") val attemptId: Long,
    @ColumnInfo(name = "started_at") val startedAt: Long,
)

/** Projection for comparing bikes (RF43): best reliable time of each metric of each bike. */
data class BikeMetricBest(
    @ColumnInfo(name = "bike_id") val bikeId: Long,
    @ColumnInfo(name = "metric_key") val metricKey: String,
    @ColumnInfo(name = "best_s") val bestS: Double,
)
