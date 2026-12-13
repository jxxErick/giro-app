package br.dev.erick.giro.service

import br.dev.erick.giro.dto.RecordPoint
import br.dev.erick.giro.dto.RecordType
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.model.MetricRecord
import br.dev.erick.giro.model.Ride
import br.dev.erick.giro.model.RideStatus
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordServiceTest {

    @Test
    fun `lists top speed, longest ride, defaults and custom metrics`() {
        val fastest = Ride(id = 7, bikeId = 1, status = RideStatus.FINISHED, startedAt = 100, title = "a", maxSpeedKmh = 140.0)
        val records = listOf(MetricRecord("speed:0-100", 5.2, 9, 200), MetricRecord("speed:80-120", 3.1, 9, 200))
        val list = RecordService.build(fastest, null, records, listOf(DragMetric.SpeedRange(0, 60)))

        assertEquals(RecordType.MAX_SPEED, list[0].type)
        assertEquals(140.0, list[0].value!!, 0.0)
        assertEquals(7L, list[0].rideId)
        assertNull(list[1].value)
        assertEquals(DragMetric.DEFAULTS.map { it.key } + "speed:80-120", list.drop(2).map { it.key })
        assertEquals(9L, list.first { it.key == "speed:0-100" }.attemptId)
        assertNull(list.first { it.key == "dist:402" }.value)
    }

    @Test
    fun `best so far follows the direction of the record`() {
        val points = listOf(5.6, 5.9, 5.3, 5.4).mapIndexed { i, v -> RecordPoint(i.toLong(), v, 0) }
        assertEquals(listOf(5.6, 5.6, 5.3, 5.3), RecordService.bestSoFar(points, lowerIsBetter = true))
        assertEquals(listOf(5.6, 5.9, 5.9, 5.9), RecordService.bestSoFar(points, lowerIsBetter = false))
    }

    @Test
    fun `steps hold the old record until the new one`() {
        val (xs, ys) = RecordService.steps(listOf(0.0, 1.0, 2.0), listOf(6.0, 6.0, 5.0))
        assertArrayEquals(doubleArrayOf(0.0, 1.0, 2.0, 2.0), xs, 0.0)
        assertArrayEquals(doubleArrayOf(6.0, 6.0, 6.0, 5.0), ys, 0.0)
    }
}
