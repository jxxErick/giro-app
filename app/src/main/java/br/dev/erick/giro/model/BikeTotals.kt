package br.dev.erick.giro.model

import androidx.room.ColumnInfo

/** Projection: what was recorded on each bike. */
data class BikeTotals(
    @ColumnInfo(name = "bike_id") val bikeId: Long,
    @ColumnInfo(name = "distance_m") val distanceM: Double,
    @ColumnInfo(name = "rides") val rides: Int,
)
