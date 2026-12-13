package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.Confidence
import br.dev.erick.giro.engine.model.ConfidenceReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConfidenceServiceTest {

    private val service = ConfidenceService()
    private val clean = Motion(launchS = 2.0, accel = 4.0, topMps = 30.0).samples(0.0, 12.0)

    private fun reasons(report: br.dev.erick.giro.engine.model.ConfidenceReport) =
        report.issues.associate { it.reason to it.level }

    @Test
    fun `clean run is reliable`() {
        val report = service.evaluate(clean, slopePct = 0.2)
        assertEquals(Confidence.RELIABLE, report.confidence)
        assertTrue(report.issues.isEmpty())
    }

    @Test
    fun `speed accuracy grades the run`() {
        val doubtful = service.evaluate(clean.map { it.copy(speedAccMps = 1.5) }, null)
        val invalid = service.evaluate(clean.map { it.copy(speedAccMps = 2.5) }, null)
        assertEquals(Confidence.DOUBTFUL, reasons(doubtful)[ConfidenceReason.SPEED_ACCURACY])
        assertEquals(Confidence.INVALID, invalid.confidence)
    }

    @Test
    fun `few satellites grade the run`() {
        val doubtful = clean.toMutableList().apply { this[3] = this[3].copy(satellites = 5) }
        val invalid = clean.toMutableList().apply { this[3] = this[3].copy(satellites = 3) }
        assertEquals(Confidence.DOUBTFUL, service.evaluate(doubtful, null).confidence)
        assertEquals(Confidence.INVALID, service.evaluate(invalid, null).confidence)
    }

    @Test
    fun `gaps between fixes grade the run`() {
        val doubtful = clean.filterIndexed { i, _ -> i != 5 }
        val invalid = clean.filterIndexed { i, _ -> i !in 5..7 }
        assertEquals(Confidence.DOUBTFUL, reasons(service.evaluate(doubtful, null))[ConfidenceReason.SAMPLE_GAP])
        assertEquals(Confidence.INVALID, reasons(service.evaluate(invalid, null))[ConfidenceReason.SAMPLE_GAP])
    }

    @Test
    fun `slow fix rate is doubtful`() {
        val slow = clean.filterIndexed { i, _ -> i % 2 == 0 }
        val report = service.evaluate(slow, null, br.dev.erick.giro.engine.model.ConfidenceLimits(gapDoubtfulS = 5.0, gapInvalidS = 6.0))
        assertEquals(Confidence.DOUBTFUL, reasons(report)[ConfidenceReason.SAMPLE_RATE])
    }

    @Test
    fun `poor horizontal accuracy is doubtful`() {
        val report = service.evaluate(clean.map { it.copy(horizontalAccM = 20.0) }, null)
        assertEquals(Confidence.DOUBTFUL, reasons(report)[ConfidenceReason.HORIZONTAL_ACCURACY])
    }

    @Test
    fun `downhill helps, so it is doubtful, uphill is not`() {
        val downhill = service.evaluate(clean, slopePct = -1.5)
        assertEquals(Confidence.DOUBTFUL, downhill.confidence)
        assertEquals(1.5, downhill.issues.single().value, 1e-9)
        assertEquals(Confidence.RELIABLE, service.evaluate(clean, slopePct = 3.0).confidence)
    }

    @Test
    fun `impossible speed jump is invalid`() {
        val jump = clean.toMutableList().apply { this[6] = this[6].copy(speedMps = this[6].speedMps!! + 30.0) }
        assertEquals(Confidence.INVALID, reasons(service.evaluate(jump, null))[ConfidenceReason.SPEED_JUMP])
    }

    @Test
    fun `missing data does not count against the run`() {
        val bare = clean.map { it.copy(speedAccMps = null, satellites = null, horizontalAccM = null) }
        assertEquals(Confidence.RELIABLE, service.evaluate(bare, null).confidence)
        assertEquals(Confidence.RELIABLE, service.evaluate(clean.take(1), null).confidence)
    }
}
