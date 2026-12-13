package br.dev.erick.giro.viewmodel

import br.dev.erick.giro.engine.model.Confidence
import br.dev.erick.giro.engine.model.LaunchSource
import br.dev.erick.giro.model.DragAttempt
import br.dev.erick.giro.model.DragAttemptResult
import org.junit.Assert.assertEquals
import org.junit.Test

class DragViewModelTest {

    private fun attempt(id: Long) = DragAttempt(
        id = id, sessionId = 1, bikeId = 1, startedAt = id * 1000, confidence = Confidence.RELIABLE, issues = "",
        slopePct = null, launchSource = LaunchSource.GPS, maxAccelG = 0.8, peakSpeedKmh = 120.0,
    )

    @Test
    fun `numbers attempts from the oldest and groups results by attempt`() {
        val attempts = listOf(attempt(3), attempt(2), attempt(1))
        val results = listOf(
            DragAttemptResult(1, 3, "speed:0-100", 5.2, null, null),
            DragAttemptResult(2, 1, "speed:0-100", 5.6, null, null),
            DragAttemptResult(3, 1, "dist:201", 8.9, 130.0, null),
        )
        val rows = DragViewModel.rows(attempts, results)
        assertEquals(listOf(3, 2, 1), rows.map { it.number })
        assertEquals(setOf("speed:0-100"), rows[0].results.keys)
        assertEquals(emptyMap<String, DragAttemptResult>(), rows[1].results)
        assertEquals(8.9, rows[2].results.getValue("dist:201").timeS, 0.0)
    }
}
