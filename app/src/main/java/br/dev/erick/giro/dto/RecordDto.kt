package br.dev.erick.giro.dto

import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.model.Bike
import br.dev.erick.giro.model.Ride

enum class RecordType { MAX_SPEED, LONGEST_RIDE, DRAG }

/**
 * One record of a bike (RF39). [value] is km/h for the top speed, meters for the longest ride and
 * seconds for drag metrics; null while there is no reliable value yet.
 */
data class BikeRecord(
    val type: RecordType,
    val metric: DragMetric? = null,
    val value: Double? = null,
    val at: Long? = null,
    val rideId: Long? = null,
    val attemptId: Long? = null,
) {
    val key: String
        get() = when (type) {
            RecordType.MAX_SPEED -> MAX_SPEED_KEY
            RecordType.LONGEST_RIDE -> LONGEST_RIDE_KEY
            RecordType.DRAG -> requireNotNull(metric).key
        }

    /** Times get better going down, speed and distance going up. */
    val lowerIsBetter: Boolean get() = type == RecordType.DRAG

    companion object {
        const val MAX_SPEED_KEY = "max_speed"
        const val LONGEST_RIDE_KEY = "longest_ride"
    }
}

/** One value in the evolution of a record (RF41); [id] is the ride or the drag attempt it came from. */
data class RecordPoint(val at: Long, val value: Double, val id: Long)

data class RecordHistoryState(
    val loading: Boolean = true,
    val bikeName: String = "",
    val key: String = "",
    val points: List<RecordPoint> = emptyList(),
)

data class BikeDetailState(
    val loading: Boolean = true,
    val bike: Bike? = null,
    val recordedKm: Double = 0.0,
    val rides: Int = 0,
    val movingMs: Long = 0,
    val records: List<BikeRecord> = emptyList(),
    val recent: List<Ride> = emptyList(),
) {
    val odometerKm: Double get() = bike?.odometerKm(recordedKm) ?: 0.0
}

enum class StatsPeriod(val label: String) {
    WEEK("Semana"),
    MONTH("Mês"),
    YEAR("Ano"),
}

/** Totals of one week, month or year (RF42). */
data class StatsBucket(
    val start: Long,
    val label: String,
    val distanceM: Double = 0.0,
    val movingMs: Long = 0,
    val rides: Int = 0,
    val maxSpeedKmh: Double = 0.0,
) {
    val avgMovingKmh: Double get() = if (movingMs > 0) distanceM / 1000 / (movingMs / 3_600_000.0) else 0.0
}

/** One bike in the side-by-side comparison (RF43). */
data class BikeComparison(
    val bike: Bike,
    val distanceM: Double,
    val rides: Int,
    val movingMs: Long,
    val maxSpeedKmh: Double,
    val bests: Map<String, Double>,
) {
    val avgMovingKmh: Double get() = if (movingMs > 0) distanceM / 1000 / (movingMs / 3_600_000.0) else 0.0
}

data class StatsState(
    val loading: Boolean = true,
    val period: StatsPeriod = StatsPeriod.WEEK,
    val bikeId: Long? = null,
    val bikes: List<Bike> = emptyList(),
    val buckets: List<StatsBucket> = emptyList(),
    val selected: Int = -1,
    val comparison: List<BikeComparison> = emptyList(),
) {
    val current: StatsBucket? get() = buckets.getOrNull(selected)
}
