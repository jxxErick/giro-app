package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.RideStats
import br.dev.erick.giro.engine.model.STANDARD_GRAVITY
import br.dev.erick.giro.engine.model.SpeedBand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RideAnalysisServiceTest {

    private val service = RideAnalysisService()

    private fun cruise(fromS: Double, toS: Double, speed: Double, startM: Double = 0.0, segment: Int = 0) =
        Tracks.grid(fromS, toS).map { t -> Tracks.sample(t, startM + speed * (t - fromS), speed, segment = segment) }

    @Test
    fun `empty ride has empty stats`() {
        assertEquals(RideStats.EMPTY, service.analyze(emptyList()))
        assertEquals(emptyList(), service.route(emptyList()))
        assertEquals(emptyList(), service.profile(emptyList()))
    }

    @Test
    fun `constant speed ride has exact distance, times and one split`() {
        val stats = service.analyze(cruise(0.0, 100.0, 10.0))
        assertEquals(1000.0, stats.distanceM, 1e-3)
        assertEquals(100.0, stats.totalTimeS, 1e-9)
        assertEquals(100.0, stats.movingTimeS, 1e-9)
        assertEquals(10.0, stats.avgSpeedMps, 1e-5)
        assertEquals(10.0, stats.avgMovingSpeedMps, 1e-5)
        assertEquals(10.0, stats.maxSpeedMps, 1e-9)
        assertEquals(1.0, stats.sampleRateHz, 1e-9)
        assertEquals(0, stats.gapCount)
        assertEquals(1, stats.splits.size)
        assertEquals(100.0, stats.splits[0].timeS, 1e-3)
        assertEquals(10.0, stats.splits[0].avgSpeedMps, 1e-3)
    }

    @Test
    fun `stopped time adds neither distance nor moving time`() {
        val moving = cruise(0.0, 50.0, 10.0)
        val jitter = Tracks.grid(51.0, 110.0).mapIndexed { i, t ->
            Tracks.sample(t, 500.0 + if (i % 2 == 0) 2.0 else -2.0, 0.1)
        }
        val stats = service.analyze(moving + jitter)
        // The stop itself (500 m to the first jittered fix at 502 m, in 1 s) is real movement
        assertEquals(502.0, stats.distanceM, 1e-3)
        assertEquals(51.0, stats.movingTimeS, 1e-9)
        assertEquals(110.0, stats.totalTimeS, 1e-9)
    }

    @Test
    fun `segments after a manual pause are not joined`() {
        val first = cruise(0.0, 10.0, 10.0)
        val second = cruise(20.0, 30.0, 10.0, startM = 5000.0, segment = 1)
        val stats = service.analyze(first + second)
        assertEquals(200.0, stats.distanceM, 1e-3)
        assertEquals(2, service.route(first + second).size)
    }

    @Test
    fun `long signal gap is counted`() {
        val track = cruise(0.0, 10.0, 10.0) + cruise(18.0, 30.0, 10.0, startM = 180.0)
        val stats = service.analyze(track)
        assertEquals(1, stats.gapCount)
        assertEquals(300.0, stats.distanceM, 1e-3)
    }

    @Test
    fun `elevation gain ignores noise below the hysteresis`() {
        val track = Tracks.grid(0.0, 120.0).mapIndexed { i, t ->
            val climb = (t / 120.0) * 30.0
            val noise = if (i % 2 == 0) 1.0 else -1.0
            Tracks.sample(t, t * 10.0, 10.0, altitudeM = 700.0 + climb + noise)
        }
        val stats = service.analyze(track)
        assertEquals(30.0, stats.elevationGainM, 3.0)
        assertEquals(699.25, stats.minAltitudeM!!, 1e-9)
        assertEquals(731.0, stats.maxAltitudeM!!, 1e-9)
    }

    @Test
    fun `flat ride has no elevation gain and rides without altitude have none`() {
        assertEquals(0.0, service.analyze(cruise(0.0, 60.0, 10.0)).elevationGainM, 1e-9)
        val noAltitude = cruise(0.0, 10.0, 10.0).map { it.copy(altitudeM = null) }
        val stats = service.analyze(noAltitude)
        assertEquals(null, stats.minAltitudeM)
        assertEquals(0.0, stats.elevationGainM, 1e-9)
    }

    @Test
    fun `speed spike with poor accuracy is not the max`() {
        val track = cruise(0.0, 20.0, 20.0).toMutableList()
        track[10] = track[10].copy(speedMps = 35.0, speedAccMps = 3.0)
        assertEquals(20.0, service.analyze(track).maxSpeedMps, 1e-9)
    }

    @Test
    fun `lone point above two agreeing neighbors is a spike when accuracy is unknown`() {
        val track = cruise(0.0, 20.0, 20.0).map { it.copy(speedAccMps = null) }.toMutableList()
        track[10] = track[10].copy(speedMps = 26.0)
        assertEquals(20.0, service.analyze(track).maxSpeedMps, 1e-9)
    }

    @Test
    fun `physically impossible jump is not the max`() {
        val track = cruise(0.0, 20.0, 20.0).toMutableList()
        track[10] = track[10].copy(speedMps = 45.0, speedAccMps = 0.2)
        assertEquals(20.0, service.analyze(track).maxSpeedMps, 1e-9)
    }

    @Test
    fun `sharp real peak with trusted doppler counts`() {
        val track = cruise(0.0, 20.0, 20.0).toMutableList()
        track[10] = track[10].copy(speedMps = 26.0, speedAccMps = 0.2)
        assertEquals(26.0, service.analyze(track).maxSpeedMps, 1e-9)
        assertEquals(track[10].lat, service.analyze(track).maxSpeedPoint!!.lat, 1e-12)
    }

    @Test
    fun `acceleration and braking peaks in G`() {
        val motion = Motion(launchS = 5.0, accel = 3.0, topMps = 30.0, cruiseS = 10.0, brake = 6.0)
        val stats = service.analyze(motion.samples(0.0, 40.0))
        assertEquals(3.0 / STANDARD_GRAVITY, stats.maxAccelG, 1e-6)
        assertEquals(6.0 / STANDARD_GRAVITY, stats.maxBrakeG, 1e-6)
    }

    @Test
    fun `g ignores implausible values and fixes without doppler`() {
        val track = cruise(0.0, 10.0, 20.0).toMutableList()
        track[5] = track[5].copy(speedMps = 60.0)
        track[7] = track[7].copy(speedMps = null)
        val stats = service.analyze(track)
        assertEquals(0.0, stats.maxAccelG, 1e-9)
        assertEquals(0.0, stats.maxBrakeG, 1e-9)
    }

    @Test
    fun `route is split by speed band and stays continuous`() {
        val motion = Motion(launchS = 1.0, accel = 2.5, topMps = 45.0)
        val route = service.route(motion.samples(0.0, 30.0))
        assertEquals(SpeedBand.entries.toList(), route.map { it.band })
        route.zipWithNext().forEach { (a, b) -> assertEquals(a.points.last(), b.points.first()) }
    }

    @Test
    fun `profile follows the analyzed distance`() {
        val track = Motion(launchS = 2.0, accel = 2.0, topMps = 20.0).samples(0.0, 60.0)
        val profile = service.profile(track)
        assertEquals(track.size, profile.size)
        assertEquals(service.analyze(track).distanceM, profile.last().distanceM, 1e-6)
        assertEquals(0.0, profile.first().timeS, 1e-9)
        assertEquals(72.0, profile.last().speedKmh, 1e-9)
        assertTrue(profile.zipWithNext().all { (a, b) -> b.distanceM >= a.distanceM })
    }

    @Test
    fun `positional speed is used when the phone gives no doppler`() {
        val track = cruise(0.0, 30.0, 15.0).map { it.copy(speedMps = null, speedAccMps = null) }
        val stats = service.analyze(track)
        assertEquals(450.0, stats.distanceM, 1e-3)
        assertEquals(15.0, stats.maxSpeedMps, 1e-3)
    }
}
