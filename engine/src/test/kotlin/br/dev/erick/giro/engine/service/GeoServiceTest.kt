package br.dev.erick.giro.engine.service

import kotlin.test.Test
import kotlin.test.assertEquals

class GeoServiceTest {

    @Test
    fun `one degree of longitude on the equator`() {
        val expected = GeoService.EARTH_RADIUS_M * Math.PI / 180
        assertEquals(expected, GeoService.distanceM(0.0, 0.0, 0.0, 1.0), 1e-6)
    }

    @Test
    fun `distance along a meridian matches the arc length`() {
        val d = GeoService.distanceM(Tracks.LAT0, Tracks.LON0, Tracks.latNorthOf(1234.5), Tracks.LON0)
        assertEquals(1234.5, d, 1e-6)
    }

    @Test
    fun `distance is symmetric and zero for the same point`() {
        val a = GeoService.distanceM(-23.0, -46.0, -22.5, -45.7)
        val b = GeoService.distanceM(-22.5, -45.7, -23.0, -46.0)
        assertEquals(a, b, 1e-9)
        assertEquals(0.0, GeoService.distanceM(-23.0, -46.0, -23.0, -46.0), 1e-9)
    }

    @Test
    fun `speed prefers the doppler value`() {
        val a = Tracks.sample(0.0, 0.0, 5.0)
        val b = Tracks.sample(1.0, 20.0, 7.5)
        assertEquals(7.5, GeoService.speedMps(a, b), 1e-9)
    }

    @Test
    fun `speed falls back to the positions without doppler`() {
        val a = Tracks.sample(0.0, 0.0, null)
        val b = Tracks.sample(2.0, 20.0, null)
        assertEquals(10.0, GeoService.speedMps(a, b), 1e-6)
        assertEquals(0.0, GeoService.speedMps(null, b), 1e-9)
        assertEquals(0.0, GeoService.speedMps(b, b), 1e-9)
    }
}
