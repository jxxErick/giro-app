package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.LiveRideStats
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiveRideServiceTest {

    @Test
    fun `starts empty`() {
        assertEquals(LiveRideStats.EMPTY, LiveRideService().stats())
    }

    @Test
    fun `live totals match the final analysis on a clean ride`() {
        val track = Motion(launchS = 3.0, accel = 2.0, topMps = 22.0, cruiseS = 40.0, brake = 4.0).samples(0.0, 70.0)
        val live = LiveRideService()
        track.forEach { live.onSample(it) }
        val final = RideAnalysisService().analyze(track)
        val stats = live.stats()
        assertEquals(final.distanceM, stats.distanceM, 1e-6)
        assertEquals(final.movingTimeS, stats.movingTimeS, 1e-9)
        assertEquals(22.0, stats.maxSpeedMps, 1e-9)
        assertEquals(stats.distanceM / stats.movingTimeS, stats.avgMovingSpeedMps, 1e-9)
    }

    @Test
    fun `filtered fix is rejected and changes nothing`() {
        val live = LiveRideService()
        assertTrue(live.onSample(Tracks.sample(0.0, 0.0, 10.0)))
        assertFalse(live.onSample(Tracks.sample(1.0, 10.0, 10.0, horizontalAccM = 90.0)))
        assertEquals(0.0, live.stats().distanceM, 1e-9)
    }

    @Test
    fun `auto pause after five seconds stopped and resume on the move`() {
        val live = LiveRideService()
        Tracks.grid(0.0, 10.0).forEach { t -> live.onSample(Tracks.sample(t, t * 10, 10.0)) }
        assertFalse(live.stats().autoPaused)
        Tracks.grid(11.0, 15.0).forEach { t -> live.onSample(Tracks.sample(t, 100.0, 0.0)) }
        assertFalse(live.stats().autoPaused)
        live.onSample(Tracks.sample(16.0, 100.0, 0.0))
        assertTrue(live.stats().autoPaused)
        live.onSample(Tracks.sample(17.0, 105.0, 5.0))
        assertFalse(live.stats().autoPaused)
    }

    @Test
    fun `spike and inaccurate speed do not raise the live max`() {
        val live = LiveRideService()
        Tracks.grid(0.0, 5.0).forEach { t -> live.onSample(Tracks.sample(t, t * 20, 20.0)) }
        live.onSample(Tracks.sample(6.0, 120.0, 50.0))
        live.onSample(Tracks.sample(7.0, 140.0, 25.0, speedAccMps = 4.0))
        assertEquals(20.0, live.stats().maxSpeedMps, 1e-9)
    }

    @Test
    fun `restore rebuilds the same totals`() {
        val track = Motion(launchS = 1.0, accel = 3.0, topMps = 15.0).samples(0.0, 30.0)
        val live = LiveRideService()
        track.forEach { live.onSample(it) }
        val restored = LiveRideService().apply { restore(track) }
        assertEquals(live.stats(), restored.stats())
    }

    @Test
    fun `a new segment does not join the distance across the pause`() {
        val live = LiveRideService()
        Tracks.grid(0.0, 10.0).forEach { t -> live.onSample(Tracks.sample(t, t * 10, 10.0)) }
        Tracks.grid(20.0, 30.0).forEach { t -> live.onSample(Tracks.sample(t, 5000 + (t - 20) * 10, 10.0, segment = 1)) }
        assertEquals(200.0, live.stats().distanceM, 1e-3)
    }
}
