package br.dev.erick.giro.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import br.dev.erick.giro.engine.model.RideStats
import br.dev.erick.giro.engine.model.mpsToKmh
import kotlin.math.roundToLong

enum class RideStatus { RECORDING, PAUSED, FINISHED }

@Entity(
    tableName = "ride",
    foreignKeys = [ForeignKey(entity = Bike::class, parentColumns = ["id"], childColumns = ["bike_id"])],
    indices = [Index("bike_id"), Index("started_at")],
)
data class Ride(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "bike_id") val bikeId: Long,
    val status: RideStatus = RideStatus.RECORDING,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long? = null,
    val title: String,
    val note: String? = null,
    @ColumnInfo(name = "distance_m") val distanceM: Double = 0.0,
    @ColumnInfo(name = "total_time_ms") val totalTimeMs: Long = 0,
    @ColumnInfo(name = "moving_time_ms") val movingTimeMs: Long = 0,
    @ColumnInfo(name = "avg_speed_kmh") val avgSpeedKmh: Double = 0.0,
    @ColumnInfo(name = "avg_moving_speed_kmh") val avgMovingSpeedKmh: Double = 0.0,
    @ColumnInfo(name = "max_speed_kmh") val maxSpeedKmh: Double = 0.0,
    @ColumnInfo(name = "min_alt_m") val minAltM: Double? = null,
    @ColumnInfo(name = "max_alt_m") val maxAltM: Double? = null,
    @ColumnInfo(name = "elevation_gain_m") val elevationGainM: Double = 0.0,
    @ColumnInfo(name = "max_accel_g") val maxAccelG: Double = 0.0,
    @ColumnInfo(name = "max_brake_g") val maxBrakeG: Double = 0.0,
    @ColumnInfo(name = "sample_rate_hz") val sampleRateHz: Double = 0.0,
    @ColumnInfo(name = "gap_count") val gapCount: Int = 0,
    val recovered: Boolean = false,
) {
    /** Stores the final numbers computed by the engine. */
    fun withStats(stats: RideStats): Ride = copy(
        distanceM = stats.distanceM,
        totalTimeMs = (stats.totalTimeS * 1000).roundToLong(),
        movingTimeMs = (stats.movingTimeS * 1000).roundToLong(),
        avgSpeedKmh = stats.avgSpeedMps.mpsToKmh(),
        avgMovingSpeedKmh = stats.avgMovingSpeedMps.mpsToKmh(),
        maxSpeedKmh = stats.maxSpeedMps.mpsToKmh(),
        minAltM = stats.minAltitudeM,
        maxAltM = stats.maxAltitudeM,
        elevationGainM = stats.elevationGainM,
        maxAccelG = stats.maxAccelG,
        maxBrakeG = stats.maxBrakeG,
        sampleRateHz = stats.sampleRateHz,
        gapCount = stats.gapCount,
    )
}
