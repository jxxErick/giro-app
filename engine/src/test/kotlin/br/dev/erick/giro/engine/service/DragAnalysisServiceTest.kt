package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.Confidence
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.engine.model.LaunchSource
import br.dev.erick.giro.engine.model.STANDARD_GRAVITY
import br.dev.erick.giro.engine.model.kmhToMps
import br.dev.erick.giro.engine.model.mpsToKmh
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DragAnalysisServiceTest {

    private val service = DragAnalysisService()

    // 5 m/s² from 10.3 s (between two 1 Hz fixes), up to 50 m/s, 2 s at the top, then 8 m/s² to a stop.
    private val motion = Motion(launchS = 10.3, accel = 5.0, topMps = 50.0, cruiseS = 2.0, brake = 8.0)
    private val fixes = motion.samples(5.0, 40.0)

    private fun run(rolloutM: Double = 0.0, metrics: List<DragMetric> = DragMetric.DEFAULTS) =
        service.analyze(fixes, emptyList(), metrics, rolloutM)!!

    @Test
    fun `speed metrics are exact under constant acceleration`() {
        val run = run()
        assertEquals(60.0.kmhToMps() / 5.0, run.result(DragMetric.SpeedRange(0, 60))!!.timeS, 1e-9)
        assertEquals(100.0.kmhToMps() / 5.0, run.result(DragMetric.SpeedRange(0, 100))!!.timeS, 1e-9)
        assertEquals(40.0.kmhToMps() / 5.0, run.result(DragMetric.SpeedRange(60, 100))!!.timeS, 1e-9)
        assertEquals(LaunchSource.GPS, run.launch.source)
        assertEquals(10.3, run.launch.timeS, 1e-9)
    }

    @Test
    fun `distance metrics are exact and carry the speed at the line`() {
        val result = run().result(DragMetric.Distance(201))!!
        val expectedTime = sqrt(2 * 201 / 5.0)
        assertEquals(expectedTime, result.timeS, 1e-9)
        assertEquals((5.0 * expectedTime).mpsToKmh(), result.endSpeedKmh!!, 1e-6)
    }

    @Test
    fun `distance reached while cruising is solved on the flat part`() {
        // 402 m comes after the 250 m it takes to reach 50 m/s. The kink between two fixes
        // (end of the acceleration) costs the trapezoid half a meter, about 10 ms here.
        val long = Motion(launchS = 10.3, accel = 5.0, topMps = 50.0, cruiseS = 10.0).samples(5.0, 30.0)
        val result = service.analyze(long, emptyList(), DragMetric.DEFAULTS)!!.result(DragMetric.Distance(402))!!
        assertEquals(10.0 + (402 - 250) / 50.0, result.timeS, 0.02)
        assertEquals(180.0, result.endSpeedKmh!!, 1e-6)
    }

    @Test
    fun `braking time and distance are exact`() {
        val result = run().result(DragMetric.Braking(100))!!
        val from = 100.0.kmhToMps()
        assertEquals(from / 8.0, result.timeS, 1e-9)
        assertEquals(from * from / (2 * 8.0), result.distanceM!!, 1e-6)
    }

    @Test
    fun `rollout starts the timer after the first 30 cm`() {
        val plain = run().result(DragMetric.SpeedRange(0, 100))!!.timeS
        val withRollout = run(rolloutM = 0.3)
        assertEquals(plain - sqrt(2 * 0.3 / 5.0), withRollout.result(DragMetric.SpeedRange(0, 100))!!.timeS, 1e-9)
        assertEquals(withRollout.launch.timeS + sqrt(2 * 0.3 / 5.0), withRollout.startTimeS, 1e-9)
    }

    @Test
    fun `unreached metrics are left out`() {
        val result = run(metrics = listOf(DragMetric.SpeedRange(0, 250), DragMetric.Distance(5000), DragMetric.SpeedRange(200, 220)))
        assertTrue(result.results.isEmpty())
    }

    @Test
    fun `run summary has peak, g, curve, start time and confidence`() {
        val run = run()
        assertEquals(180.0, run.peakSpeedKmh, 1e-9)
        assertEquals(5.0 / STANDARD_GRAVITY, run.maxAccelG, 1e-9)
        assertEquals(Confidence.RELIABLE, run.confidence.confidence)
        assertEquals(Tracks.EPOCH0 + 10_300, run.startedAtEpochMs)
        assertEquals(0.0, run.curve.first().timeS, 1e-9)
        assertEquals(0.0, run.curve.first().speedKmh, 1e-9)
        assertEquals(0.0, run.slopePct!!, 1e-9)
    }

    @Test
    fun `downhill start makes the run doubtful`() {
        val downhill = motion.samples(5.0, 40.0) { t -> 700.0 - motion.distance(t) * 0.02 }
        val run = service.analyze(downhill, emptyList(), DragMetric.DEFAULTS)!!
        assertEquals(-2.0, run.slopePct!!, 0.01)
        assertEquals(Confidence.DOUBTFUL, run.confidence.confidence)
    }

    @Test
    fun `short runs have no slope`() {
        val short = Motion(launchS = 10.3, accel = 3.0, topMps = 10.0, brake = 5.0).samples(5.0, 20.0)
        assertNull(service.analyze(short, emptyList(), DragMetric.DEFAULTS)!!.slopePct)
    }

    @Test
    fun `no stop before the move means no run`() {
        val rolling = Motion(launchS = -5.0, accel = 2.0, topMps = 30.0).samples(0.0, 20.0)
        assertNull(service.analyze(rolling, emptyList(), DragMetric.DEFAULTS))
        assertNull(service.analyze(emptyList(), emptyList(), DragMetric.DEFAULTS))
    }

    @Test
    fun `braking needs a stop at the end`() {
        val noStop = Motion(launchS = 10.3, accel = 5.0, topMps = 40.0).samples(5.0, 30.0)
        val run = service.analyze(noStop, emptyList(), DragMetric.DEFAULTS)
        assertNotNull(run)
        assertNull(run.result(DragMetric.Braking(100)))
    }

    @Test
    fun `braking that stops between two fixes uses that interval`() {
        val hard = Motion(launchS = 10.0, accel = 5.0, topMps = 30.0, cruiseS = 2.0, brake = 40.0).samples(5.0, 30.0)
        val result = service.analyze(hard, emptyList(), listOf(DragMetric.Braking(100)))!!.results.single()
        assertTrue(result.timeS > 0 && result.timeS <= 1.0)
    }
}
