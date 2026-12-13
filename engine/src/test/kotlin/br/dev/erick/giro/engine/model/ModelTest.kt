package br.dev.erick.giro.engine.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ModelTest {

    @Test
    fun `metric keys round trip`() {
        DragMetric.DEFAULTS.forEach { assertEquals(it, DragMetric.parse(it.key)) }
        assertEquals("speed:0-100", DragMetric.SpeedRange(0, 100).key)
        assertEquals("dist:402", DragMetric.Distance(402).key)
        assertEquals("brake:100-0", DragMetric.Braking(100).key)
    }

    @Test
    fun `unknown or invalid keys parse to null`() {
        assertNull(DragMetric.parse("lap:1"))
        assertNull(DragMetric.parse("speed:100-60"))
        assertNull(DragMetric.parse("dist:0"))
        assertNull(DragMetric.parse("brake:0-0"))
    }

    @Test
    fun `invalid metrics are rejected`() {
        assertFailsWith<IllegalArgumentException> { DragMetric.SpeedRange(100, 100) }
        assertFailsWith<IllegalArgumentException> { DragMetric.Distance(-1) }
        assertFailsWith<IllegalArgumentException> { DragMetric.Braking(0) }
    }

    @Test
    fun `speed bands cover every speed`() {
        assertEquals(SpeedBand.CRAWL, SpeedBand.of(-1.0))
        assertEquals(SpeedBand.CRAWL, SpeedBand.of(29.9))
        assertEquals(SpeedBand.CITY, SpeedBand.of(30.0))
        assertEquals(SpeedBand.ROAD, SpeedBand.of(89.0))
        assertEquals(SpeedBand.FAST, SpeedBand.of(119.0))
        assertEquals(SpeedBand.VERY_FAST, SpeedBand.of(149.0))
        assertEquals(SpeedBand.EXTREME, SpeedBand.of(300.0))
    }

    @Test
    fun `confidence report takes the worst issue`() {
        assertEquals(Confidence.RELIABLE, ConfidenceReport.of(emptyList()).confidence)
        val report = ConfidenceReport.of(
            listOf(
                ConfidenceIssue(ConfidenceReason.SAMPLE_RATE, Confidence.DOUBTFUL, 0.8),
                ConfidenceIssue(ConfidenceReason.SPEED_JUMP, Confidence.INVALID, 3.0),
            ),
        )
        assertEquals(Confidence.INVALID, report.confidence)
    }

    @Test
    fun `units and time conversions`() {
        assertEquals(100.0, 27.777777777777778.mpsToKmh(), 1e-9)
        assertEquals(27.777777777777778, 100.0.kmhToMps(), 1e-9)
        assertEquals(1.5, AccelSample(1_500_000_000L, 1.0).timeS, 1e-12)
    }
}
