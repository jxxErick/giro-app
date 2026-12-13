package br.dev.erick.giro.viewmodel

import br.dev.erick.giro.dto.MetricKind
import br.dev.erick.giro.engine.model.DragMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DragMetricsViewModelTest {

    @Test
    fun `builds each kind of metric`() {
        assertEquals(DragMetric.SpeedRange(80, 120), DragMetricsViewModel.build(MetricKind.SPEED, 80, 120).getOrThrow())
        assertEquals(DragMetric.Distance(100), DragMetricsViewModel.build(MetricKind.DISTANCE, null, 100).getOrThrow())
        assertEquals(DragMetric.Braking(60), DragMetricsViewModel.build(MetricKind.BRAKING, 60, null).getOrThrow())
    }

    @Test
    fun `rejects ranges that cannot be measured`() {
        val bad = listOf(
            DragMetricsViewModel.build(MetricKind.SPEED, 120, 80),
            DragMetricsViewModel.build(MetricKind.SPEED, 0, 400),
            DragMetricsViewModel.build(MetricKind.SPEED, null, 100),
            DragMetricsViewModel.build(MetricKind.DISTANCE, null, 5),
            DragMetricsViewModel.build(MetricKind.BRAKING, 10, null),
        )
        bad.forEach { assertTrue(it.isFailure) }
        assertEquals("A velocidade inicial tem que ser menor que a final", bad[0].exceptionOrNull()?.message)
    }

    @Test
    fun `defaults keep their order and custom ones follow`() {
        val keys = listOf("speed:80-120", "dist:402", "speed:0-60")
        assertEquals(listOf("speed:0-60", "dist:402", "speed:80-120"), DragMetricsViewModel.ordered(keys))
    }

    @Test
    fun `switched off defaults stay listed and custom ones are marked`() {
        val options = DragMetricsViewModel.options(listOf("speed:0-60", "brake:60-0"))
        assertEquals(DragMetric.DEFAULTS.size + 1, options.size)
        assertFalse(options.first { it.metric == DragMetric.SpeedRange(0, 100) }.enabled)
        assertTrue(options.last().custom)
        assertEquals(DragMetric.Braking(60), options.last().metric)
    }
}
