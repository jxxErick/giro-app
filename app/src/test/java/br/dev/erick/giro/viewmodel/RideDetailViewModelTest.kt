package br.dev.erick.giro.viewmodel

import br.dev.erick.giro.engine.model.LatLon
import br.dev.erick.giro.engine.model.ProfilePoint
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RideDetailViewModelTest {

    private fun point(i: Int, speed: Double = 50.0, altitude: Double? = 1000.0 + i) =
        ProfilePoint(timeS = i.toDouble(), distanceM = i * 10.0, speedKmh = speed, altitudeM = altitude, position = LatLon(0.0, i * 1e-4))

    @Test
    fun `short profiles are kept whole`() {
        val profile = RideDetailViewModel.thin(List(10) { point(it) })
        assertEquals(10, profile.distanceKm.size)
        assertArrayEquals(DoubleArray(10) { it * 0.01 }, profile.distanceKm, 1e-9)
    }

    @Test
    fun `long profiles are thinned but keep the fastest and the last point`() {
        val points = List(5_000) { point(it, speed = if (it == 1_234) 180.0 else 50.0) }
        val profile = RideDetailViewModel.thin(points)
        assertTrue(profile.distanceKm.size <= 610)
        assertEquals(180.0, profile.speedKmh.max(), 0.0)
        assertEquals(49.99, profile.distanceKm.last(), 1e-9)
    }

    @Test
    fun `missing altitude gaps are filled and no altitude gives no chart`() {
        val gaps = RideDetailViewModel.thin(listOf(point(0), point(1, altitude = null), point(2)))
        assertArrayEquals(doubleArrayOf(1000.0, 1000.0, 1002.0), gaps.altitudeM, 0.0)
        assertNull(RideDetailViewModel.thin(List(5) { point(it, altitude = null) }).altitudeM)
    }
}
