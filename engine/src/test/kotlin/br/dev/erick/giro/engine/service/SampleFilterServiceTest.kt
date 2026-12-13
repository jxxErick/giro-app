package br.dev.erick.giro.engine.service

import kotlin.test.Test
import kotlin.test.assertEquals

class SampleFilterServiceTest {

    private val filter = SampleFilterService()

    @Test
    fun `clean track is kept whole`() {
        val track = Motion(launchS = 2.0, accel = 3.0, topMps = 25.0).samples(0.0, 30.0)
        assertEquals(track, filter.filter(track))
    }

    @Test
    fun `fix with poor horizontal accuracy is dropped`() {
        val track = listOf(
            Tracks.sample(0.0, 0.0, 10.0),
            Tracks.sample(1.0, 10.0, 10.0, horizontalAccM = 80.0),
            Tracks.sample(2.0, 20.0, 10.0),
        )
        assertEquals(listOf(track[0], track[2]), filter.filter(track))
    }

    @Test
    fun `fix with repeated or backwards time is dropped`() {
        val track = listOf(
            Tracks.sample(1.0, 0.0, 10.0),
            Tracks.sample(1.0, 10.0, 10.0),
            Tracks.sample(0.5, 5.0, 10.0),
            Tracks.sample(2.0, 10.0, 10.0),
        )
        assertEquals(listOf(track[0], track[3]), filter.filter(track))
    }

    @Test
    fun `position jump that the doppler speed cannot explain is dropped`() {
        val track = listOf(
            Tracks.sample(0.0, 0.0, 10.0),
            Tracks.sample(1.0, 500.0, 10.0),
            Tracks.sample(2.0, 20.0, 10.0),
        )
        assertEquals(listOf(track[0], track[2]), filter.filter(track))
    }

    @Test
    fun `without doppler only absurd speeds are dropped`() {
        val track = listOf(
            Tracks.sample(0.0, 0.0, null),
            Tracks.sample(1.0, 60.0, null),
            Tracks.sample(2.0, 400.0, null),
        )
        assertEquals(track.take(2), filter.filter(track))
    }

    @Test
    fun `long gaps and new segments are trusted`() {
        val track = listOf(
            Tracks.sample(0.0, 0.0, 10.0),
            Tracks.sample(30.0, 2000.0, 10.0),
            Tracks.sample(31.0, 4000.0, 10.0, segment = 1),
        )
        assertEquals(track, filter.filter(track))
    }

    @Test
    fun `coordinates out of range are dropped`() {
        val bad = Tracks.sample(0.0, 0.0, 1.0).copy(lat = 91.0)
        assertEquals(emptyList(), filter.filter(listOf(bad)))
    }
}
