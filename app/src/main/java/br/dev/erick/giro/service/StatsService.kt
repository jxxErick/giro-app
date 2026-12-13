package br.dev.erick.giro.service

import br.dev.erick.giro.dto.BikeComparison
import br.dev.erick.giro.dto.StatsBucket
import br.dev.erick.giro.dto.StatsPeriod
import br.dev.erick.giro.model.Bike
import br.dev.erick.giro.model.BikeMetricBest
import br.dev.erick.giro.model.Ride
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Totals by week, month and year (RF42) and the bike comparison (RF43). Pure: no I/O. */
class StatsService(private val zone: () -> ZoneId = ZoneId::systemDefault) {

    /**
     * The last [count] periods up to the one holding [now], oldest first, empty ones included so the
     * bars keep a steady time axis. Years start at the first ride.
     */
    fun buckets(rides: List<Ride>, period: StatsPeriod, now: Long, count: Int = DEFAULT_COUNT): List<StatsBucket> {
        val z = zone()
        val today = Instant.ofEpochMilli(now).atZone(z).toLocalDate()
        val current = startOf(today, period)
        val first = when (period) {
            StatsPeriod.YEAR -> {
                val oldest = rides.minOfOrNull { it.startedAt }?.let { startOf(day(it, z), period) } ?: current
                maxOf(oldest, current.minusYears(MAX_YEARS - 1L))
            }
            else -> step(current, period, -(count - 1L))
        }
        val starts = generateSequence(first) { step(it, period, 1) }.takeWhile { !it.isAfter(current) }.toList()
        val grouped = rides.groupBy { startOf(day(it.startedAt, z), period) }
        return starts.map { start ->
            val list = grouped[start].orEmpty()
            StatsBucket(
                start = start.atStartOfDay(z).toInstant().toEpochMilli(),
                label = label(start, period),
                distanceM = list.sumOf { it.distanceM },
                movingMs = list.sumOf { it.movingTimeMs },
                rides = list.size,
                maxSpeedKmh = list.maxOfOrNull { it.maxSpeedKmh } ?: 0.0,
            )
        }
    }

    fun compare(bikes: List<Bike>, rides: List<Ride>, bests: List<BikeMetricBest>): List<BikeComparison> {
        val ridesByBike = rides.groupBy { it.bikeId }
        val bestsByBike = bests.groupBy { it.bikeId }
        return bikes.map { bike ->
            val list = ridesByBike[bike.id].orEmpty()
            BikeComparison(
                bike = bike,
                distanceM = list.sumOf { it.distanceM },
                rides = list.size,
                movingMs = list.sumOf { it.movingTimeMs },
                maxSpeedKmh = list.maxOfOrNull { it.maxSpeedKmh } ?: 0.0,
                bests = bestsByBike[bike.id].orEmpty().associate { it.metricKey to it.bestS },
            )
        }
    }

    private fun day(epochMs: Long, z: ZoneId): LocalDate = Instant.ofEpochMilli(epochMs).atZone(z).toLocalDate()

    companion object {
        const val DEFAULT_COUNT = 12
        private const val MAX_YEARS = 10
        private val locale = Locale.forLanguageTag("pt-BR")
        private val weekLabel = DateTimeFormatter.ofPattern("d MMM", locale)
        private val monthLabel = DateTimeFormatter.ofPattern("MMM yy", locale)

        /** Weeks start on Monday. */
        fun startOf(day: LocalDate, period: StatsPeriod): LocalDate = when (period) {
            StatsPeriod.WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            StatsPeriod.MONTH -> day.withDayOfMonth(1)
            StatsPeriod.YEAR -> day.withDayOfYear(1)
        }

        private fun step(start: LocalDate, period: StatsPeriod, n: Long): LocalDate = when (period) {
            StatsPeriod.WEEK -> start.plusWeeks(n)
            StatsPeriod.MONTH -> start.plusMonths(n)
            StatsPeriod.YEAR -> start.plusYears(n)
        }

        fun label(start: LocalDate, period: StatsPeriod): String = when (period) {
            StatsPeriod.WEEK -> weekLabel.format(start).replace(".", "")
            StatsPeriod.MONTH -> monthLabel.format(start).replace(".", "")
            StatsPeriod.YEAR -> start.year.toString()
        }
    }
}
