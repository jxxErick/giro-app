package br.dev.erick.giro.service

import br.dev.erick.giro.dto.BikeRecord
import br.dev.erick.giro.dto.RecordPoint
import br.dev.erick.giro.dto.RecordType
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.model.MetricRecord
import br.dev.erick.giro.model.Ride
import br.dev.erick.giro.repository.DragRepository
import br.dev.erick.giro.repository.RideRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Records of a bike (RF39–RF41). Drag records only come from reliable attempts (the queries filter them). */
class RecordService(private val rides: RideRepository, private val drag: DragRepository) {

    fun observe(bikeId: Long, metrics: List<DragMetric>): Flow<List<BikeRecord>> =
        combine(rides.observeFastest(bikeId), rides.observeLongest(bikeId), drag.observeRecords(bikeId)) { fastest, longest, records ->
            build(fastest, longest, records, metrics)
        }

    /** Every value of one record, oldest first; the screen draws the best so far. */
    fun history(bikeId: Long, key: String): Flow<List<RecordPoint>> = when (key) {
        BikeRecord.MAX_SPEED_KEY -> rides.observeAllOf(bikeId).map { list ->
            list.filter { it.maxSpeedKmh > 0 }.map { RecordPoint(it.startedAt, it.maxSpeedKmh, it.id) }
        }
        BikeRecord.LONGEST_RIDE_KEY -> rides.observeAllOf(bikeId).map { list ->
            list.filter { it.distanceM > 0 }.map { RecordPoint(it.startedAt, it.distanceM, it.id) }
        }
        else -> drag.observeHistory(bikeId, key).map { list -> list.map { RecordPoint(it.startedAt, it.timeS, it.attemptId) } }
    }

    companion object {
        /** RF39 order: top speed, longest ride, the default drag metrics, then the rider's own. */
        fun build(fastest: Ride?, longest: Ride?, records: List<MetricRecord>, metrics: List<DragMetric>): List<BikeRecord> {
            val byKey = records.associateBy { it.metricKey }
            val dragMetrics = (DragMetric.DEFAULTS + metrics + records.mapNotNull { DragMetric.parse(it.metricKey) }).distinct()
            return listOf(
                BikeRecord(RecordType.MAX_SPEED, value = fastest?.maxSpeedKmh?.takeIf { it > 0 }, at = fastest?.startedAt, rideId = fastest?.id),
                BikeRecord(RecordType.LONGEST_RIDE, value = longest?.distanceM?.takeIf { it > 0 }, at = longest?.startedAt, rideId = longest?.id),
            ) + dragMetrics.map { m ->
                val r = byKey[m.key]
                BikeRecord(RecordType.DRAG, metric = m, value = r?.bestS, at = r?.startedAt, attemptId = r?.attemptId)
            }
        }

        /** Turns the best-so-far values into a step line: flat until the next record, then a drop or a jump. */
        fun steps(xs: List<Double>, best: List<Double>): Pair<DoubleArray, DoubleArray> {
            val outX = mutableListOf<Double>()
            val outY = mutableListOf<Double>()
            xs.indices.forEach { i ->
                if (i > 0 && best[i] != best[i - 1]) {
                    outX += xs[i]
                    outY += best[i - 1]
                }
                outX += xs[i]
                outY += best[i]
            }
            return outX.toDoubleArray() to outY.toDoubleArray()
        }

        /** The best value up to each point: the line of the record evolution chart. */
        fun bestSoFar(points: List<RecordPoint>, lowerIsBetter: Boolean): List<Double> {
            var best: Double? = null
            return points.map { p ->
                val b = best
                (if (b == null || (lowerIsBetter && p.value < b) || (!lowerIsBetter && p.value > b)) p.value else b).also { best = it }
            }
        }
    }
}
