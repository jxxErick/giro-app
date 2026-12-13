package br.dev.erick.giro.service

import br.dev.erick.giro.dto.StatsPeriod
import br.dev.erick.giro.model.Bike
import br.dev.erick.giro.model.BikeMetricBest
import br.dev.erick.giro.model.Ride
import br.dev.erick.giro.model.RideStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class StatsServiceTest {

    private val zone = ZoneId.of("America/Sao_Paulo")
    private val service = StatsService { zone }

    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun ride(start: String, km: Double, movingMin: Long, max: Double, bikeId: Long = 1) = Ride(
        bikeId = bikeId, status = RideStatus.FINISHED, startedAt = at(start), title = "r",
        distanceM = km * 1000, movingTimeMs = movingMin * 60_000, maxSpeedKmh = max,
    )

    // Sunday, 13 Dec 2026
    private val now = at("2026-12-13T20:00")

    @Test
    fun `weeks start on monday and empty weeks are kept`() {
        val rides = listOf(
            ride("2026-12-07T08:00", 10.0, 15, 90.0),
            ride("2026-12-13T19:00", 20.0, 15, 120.0),
            ride("2026-11-30T09:00", 5.0, 10, 60.0),
        )
        val buckets = service.buckets(rides, StatsPeriod.WEEK, now, count = 4)
        assertEquals(listOf("23 nov", "30 nov", "7 dez"), buckets.drop(1).map { it.label })
        assertEquals(4, buckets.size)
        val last = buckets.last()
        assertEquals(30_000.0, last.distanceM, 0.0)
        assertEquals(2, last.rides)
        assertEquals(120.0, last.maxSpeedKmh, 0.0)
        assertEquals(60.0, last.avgMovingKmh, 1e-9)
        assertEquals(0, buckets.first().rides)
    }

    @Test
    fun `months group by calendar month`() {
        val rides = listOf(ride("2026-11-01T00:30", 7.0, 10, 50.0), ride("2026-12-01T10:00", 3.0, 5, 40.0))
        val buckets = service.buckets(rides, StatsPeriod.MONTH, now, count = 3)
        assertEquals(listOf("out 26", "nov 26", "dez 26"), buckets.map { it.label })
        assertEquals(listOf(0.0, 7_000.0, 3_000.0), buckets.map { it.distanceM })
    }

    @Test
    fun `years run from the first ride to now`() {
        val rides = listOf(ride("2024-05-01T10:00", 1.0, 1, 10.0), ride("2026-01-01T10:00", 2.0, 1, 20.0))
        val buckets = service.buckets(rides, StatsPeriod.YEAR, now)
        assertEquals(listOf("2024", "2025", "2026"), buckets.map { it.label })
        assertEquals(0, buckets[1].rides)
    }

    @Test
    fun `compares bikes with their totals and bests`() {
        val a = Bike(id = 1, brand = "Honda", model = "CB 500F", createdAt = 0)
        val b = Bike(id = 2, brand = "Yamaha", model = "MT-03", createdAt = 0)
        val rides = listOf(ride("2026-12-01T10:00", 10.0, 10, 100.0, bikeId = 1), ride("2026-12-02T10:00", 30.0, 20, 140.0, bikeId = 1))
        val result = service.compare(listOf(a, b), rides, listOf(BikeMetricBest(2, "speed:0-100", 6.1)))
        assertEquals(40_000.0, result[0].distanceM, 0.0)
        assertEquals(80.0, result[0].avgMovingKmh, 1e-9)
        assertEquals(0, result[1].rides)
        assertEquals(mapOf("speed:0-100" to 6.1), result[1].bests)
    }
}
