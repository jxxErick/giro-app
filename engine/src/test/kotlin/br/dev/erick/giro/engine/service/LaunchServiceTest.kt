package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.AccelSample
import br.dev.erick.giro.engine.model.LaunchSource
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LaunchServiceTest {

    private val service = LaunchService()
    private val motion = Motion(launchS = 10.3, accel = 5.0, topMps = 40.0)
    private val fixes = motion.samples(5.0, 20.0)
    private val stopIndex = fixes.indexOfLast { it.speedMps == 0.0 }

    @Test
    fun `gps launch is extrapolated back from the first two moving fixes`() {
        val launch = service.estimate(fixes, stopIndex, emptyList())!!
        assertEquals(10.3, launch.timeS, 1e-9)
        assertEquals(LaunchSource.GPS, launch.source)
        assertEquals(5.0, launch.initialAccelMps2, 1e-9)
    }

    @Test
    fun `accelerometer pins the launch when it sees it`() {
        val accel = Tracks.accel(5.0, 20.0, launchS = 10.3, launchAccel = 5.0)
        val launch = service.estimate(fixes, stopIndex, accel)!!
        assertEquals(LaunchSource.ACCELEROMETER, launch.source)
        assertEquals(10.3, launch.timeS, 0.021)
    }

    @Test
    fun `short accelerometer bump is ignored`() {
        val accel = Tracks.accel(5.0, 20.0, launchS = 99.0, launchAccel = 5.0).map {
            if (it.timeS in 10.0..10.03) AccelSample(it.elapsedNanos, 6.0) else it
        }
        val launch = service.estimate(fixes, stopIndex, accel)!!
        assertEquals(LaunchSource.GPS, launch.source)
    }

    @Test
    fun `without a resting baseline the gps decides`() {
        val accel = Tracks.accel(9.9, 20.0, launchS = 10.3, launchAccel = 5.0)
        assertEquals(LaunchSource.GPS, service.estimate(fixes, stopIndex, accel)!!.source)
    }

    @Test
    fun `single moving fix falls back to the stop time`() {
        val short = fixes.filter { it.timeS <= 11.0 }
        val launch = service.estimate(short, stopIndex, emptyList())!!
        assertEquals(10.0, launch.timeS, 1e-9)
    }

    @Test
    fun `no moving fix means no launch`() {
        val stopped = fixes.filter { it.timeS <= 10.0 }
        assertNull(service.estimate(stopped, stopped.lastIndex, emptyList()))
    }

    @Test
    fun `rollout time follows the initial acceleration`() {
        assertEquals(sqrt(2 * 0.3 / 5.0), service.rolloutTimeS(0.3, 5.0), 1e-12)
        assertEquals(0.0, service.rolloutTimeS(0.0, 5.0), 1e-12)
        assertEquals(0.0, service.rolloutTimeS(0.3, 0.0), 1e-12)
    }
}
