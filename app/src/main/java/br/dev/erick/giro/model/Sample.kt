package br.dev.erick.giro.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import br.dev.erick.giro.engine.model.GpsSample

/** One stored GNSS fix of a ride. */
@Entity(
    tableName = "sample",
    foreignKeys = [
        ForeignKey(entity = Ride::class, parentColumns = ["id"], childColumns = ["ride_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("ride_id")],
)
data class Sample(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "ride_id") val rideId: Long,
    val segment: Int,
    @ColumnInfo(name = "elapsed_nanos") val elapsedNanos: Long,
    @ColumnInfo(name = "epoch_ms") val epochMs: Long,
    val lat: Double,
    val lon: Double,
    @ColumnInfo(name = "altitude_m") val altitudeM: Double?,
    @ColumnInfo(name = "speed_mps") val speedMps: Double?,
    val bearing: Double?,
    @ColumnInfo(name = "horizontal_acc_m") val horizontalAccM: Double?,
    @ColumnInfo(name = "speed_acc_mps") val speedAccMps: Double?,
    val satellites: Int?,
) {
    fun toGps() = GpsSample(
        elapsedNanos = elapsedNanos,
        epochMs = epochMs,
        lat = lat,
        lon = lon,
        altitudeM = altitudeM,
        speedMps = speedMps,
        bearingDeg = bearing,
        horizontalAccM = horizontalAccM,
        speedAccMps = speedAccMps,
        satellites = satellites,
        segment = segment,
    )

    companion object {
        fun of(rideId: Long, gps: GpsSample) = Sample(
            rideId = rideId,
            segment = gps.segment,
            elapsedNanos = gps.elapsedNanos,
            epochMs = gps.epochMs,
            lat = gps.lat,
            lon = gps.lon,
            altitudeM = gps.altitudeM,
            speedMps = gps.speedMps,
            bearing = gps.bearingDeg,
            horizontalAccM = gps.horizontalAccM,
            speedAccMps = gps.speedAccMps,
            satellites = gps.satellites,
        )
    }
}
