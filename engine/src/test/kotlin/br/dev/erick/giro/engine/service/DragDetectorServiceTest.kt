package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.AccelSample
import br.dev.erick.giro.engine.model.DragLiveState
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.engine.model.DragPhase
import br.dev.erick.giro.engine.model.GpsSample
import br.dev.erick.giro.engine.model.LaunchSource
import br.dev.erick.giro.engine.model.kmhToMps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DragDetectorServiceTest {

    private val launchAt = 10.3
    private val motion = Motion(launchS = launchAt, accel = 5.0, topMps = 40.0, cruiseS = 2.0, brake = 8.0)

    private fun feed(detector: DragDetectorService, fixes: List<GpsSample>): Map<Double, DragLiveState> =
        fixes.associate { it.timeS to detector.onSample(it) }

    @Test
    fun `arms when stopped, runs on launch, measures on the stop and re-arms`() {
        val detector = DragDetectorService()
        val states = feed(detector, motion.samples(0.0, 30.0))

        assertEquals(DragPhase.WAIT_STOP, states.getValue(1.0).phase)
        assertEquals(DragPhase.ARMED, states.getValue(2.0).phase)
        assertEquals(DragPhase.ARMED, states.getValue(10.0).phase)
        assertEquals(DragPhase.RUNNING, states.getValue(11.0).phase)
        assertEquals(DragPhase.RUNNING, states.getValue(25.0).phase)
        assertEquals(DragPhase.FINISHED, states.getValue(27.0).phase)
        assertEquals(DragPhase.ARMED, states.getValue(28.0).phase)

        val run = assertNotNull(states.getValue(27.0).lastRun)
        assertEquals(100.0.kmhToMps() / 5.0, run.result(DragMetric.SpeedRange(0, 100))!!.timeS, 1e-9)
        assertNotNull(run.result(DragMetric.Braking(100)))
        assertSame(run, states.getValue(30.0).lastRun)
    }

    @Test
    fun `partial results appear while running`() {
        val detector = DragDetectorService()
        val states = feed(detector, motion.samples(0.0, 30.0))
        val running = states.getValue(17.0)
        assertTrue(running.partialResults.any { it.metric == DragMetric.SpeedRange(0, 100) })
        assertTrue(running.elapsedS > 0)
        assertEquals(0.0, states.getValue(2.0).elapsedS, 1e-9)
        assertTrue(states.getValue(2.0).partialResults.isEmpty())
    }

    @Test
    fun `moving without stopping first never arms`() {
        val detector = DragDetectorService()
        val rolling = Motion(launchS = -10.0, accel = 1.0, topMps = 20.0).samples(0.0, 20.0)
        assertTrue(feed(detector, rolling).values.all { it.phase == DragPhase.WAIT_STOP })
    }

    @Test
    fun `creeping attempt below the minimum peak is discarded`() {
        val detector = DragDetectorService()
        val creep = Motion(launchS = launchAt, accel = 1.0, topMps = 3.0, brake = 1.0).samples(0.0, 25.0)
        val states = feed(detector, creep)
        assertTrue(states.values.any { it.phase == DragPhase.FINISHED })
        assertNull(detector.state.lastRun)
    }

    @Test
    fun `a run that never stops ends on the time limit`() {
        val detector = DragDetectorService(maxRunS = 20.0)
        val states = feed(detector, Motion(launchS = launchAt, accel = 3.0, topMps = 30.0).samples(0.0, 40.0))
        assertEquals(DragPhase.WAIT_STOP, states.getValue(32.0).phase)
        assertNotNull(states.getValue(32.0).lastRun)
    }

    @Test
    fun `accelerometer launch is used when fed`() {
        val detector = DragDetectorService()
        Tracks.accel(0.0, 30.0, launchS = launchAt, launchAccel = 5.0).forEach(detector::onAccel)
        feed(detector, motion.samples(0.0, 30.0))
        assertEquals(LaunchSource.ACCELEROMETER, detector.state.lastRun!!.launch.source)
    }

    @Test
    fun `fixes without speed are ignored`() {
        val detector = DragDetectorService()
        val before = detector.state
        assertSame(before, detector.onSample(Tracks.sample(0.0, 0.0, null)))
    }

    @Test
    fun `old accelerometer samples are dropped`() {
        val detector = DragDetectorService()
        Tracks.accel(0.0, 30.0, launchS = launchAt, launchAccel = 5.0).forEach(detector::onAccel)
        // A sample far ahead pushes everything near the launch out of the buffer
        detector.onAccel(AccelSample(200_000_000_000L, 0.1))
        feed(detector, motion.samples(0.0, 30.0))
        assertEquals(LaunchSource.GPS, detector.state.lastRun!!.launch.source)
    }
}
