package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.Confidence
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.engine.model.SessionAttempt
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionAndTitleServiceTest {

    private val zeroToHundred = DragMetric.SpeedRange(0, 100)
    private val quarter = DragMetric.Distance(402)

    @Test
    fun `session summary uses only reliable attempts`() {
        val attempts = listOf(
            SessionAttempt(Confidence.RELIABLE, mapOf(zeroToHundred to 4.0, quarter to 12.0)),
            SessionAttempt(Confidence.RELIABLE, mapOf(zeroToHundred to 5.0)),
            SessionAttempt(Confidence.DOUBTFUL, mapOf(zeroToHundred to 3.0)),
        )
        val summary = SessionSummaryService().summarize(attempts, listOf(zeroToHundred, quarter, DragMetric.Braking(100)))
        assertEquals(2, summary.size)
        val first = summary[0]
        assertEquals(2, first.count)
        assertEquals(4.0, first.bestS, 1e-12)
        assertEquals(4.5, first.meanS, 1e-12)
        assertEquals(0.5, first.stdDevS, 1e-12)
        assertEquals(1, summary[1].count)
        assertEquals(0.0, summary[1].stdDevS, 1e-12)
    }

    @Test
    fun `spread of three attempts`() {
        val attempts = listOf(4.0, 5.0, 6.0).map { SessionAttempt(Confidence.RELIABLE, mapOf(zeroToHundred to it)) }
        val summary = SessionSummaryService().summarize(attempts, listOf(zeroToHundred)).single()
        assertEquals(sqrt(2.0 / 3.0), summary.stdDevS, 1e-12)
    }

    private val zone = ZoneId.of("America/Sao_Paulo")

    private fun at(year: Int, month: Int, day: Int, hour: Int) =
        LocalDateTime.of(year, month, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `title says the weekday and the period`() {
        val service = RideTitleService()
        assertEquals("Rolê de domingo à tarde", service.title(at(2026, 12, 13, 15), zone))
        assertEquals("Rolê de segunda de manhã", service.title(at(2026, 12, 14, 7), zone))
        assertEquals("Rolê de terça à noite", service.title(at(2026, 12, 15, 21), zone))
        assertEquals("Rolê de quarta de madrugada", service.title(at(2026, 12, 16, 3), zone))
        assertEquals("Rolê de quinta à tarde", service.title(at(2026, 12, 17, 12), zone))
        assertEquals("Rolê de sexta à noite", service.title(at(2026, 12, 18, 18), zone))
        assertEquals("Rolê de sábado de manhã", service.title(at(2026, 12, 19, 5), zone))
    }
}
