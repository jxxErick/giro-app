package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.Confidence
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.engine.model.MetricSummary
import br.dev.erick.giro.engine.model.SessionAttempt
import kotlin.math.sqrt

/** Best, mean and spread of each metric in a drag session, reliable attempts only (RF35). */
class SessionSummaryService {

    fun summarize(attempts: List<SessionAttempt>, metrics: List<DragMetric>): List<MetricSummary> {
        val reliable = attempts.filter { it.confidence == Confidence.RELIABLE }
        return metrics.mapNotNull { metric ->
            val times = reliable.mapNotNull { it.timesS[metric] }
            if (times.isEmpty()) return@mapNotNull null
            val mean = times.average()
            val variance = times.sumOf { (it - mean) * (it - mean) } / times.size
            MetricSummary(metric, times.size, times.min(), mean, sqrt(variance))
        }
    }
}
