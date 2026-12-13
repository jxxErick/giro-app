package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.Confidence
import br.dev.erick.giro.engine.model.ConfidenceIssue
import br.dev.erick.giro.engine.model.ConfidenceLimits
import br.dev.erick.giro.engine.model.ConfidenceReason
import br.dev.erick.giro.engine.model.ConfidenceReport
import br.dev.erick.giro.engine.model.GpsSample
import br.dev.erick.giro.engine.model.STANDARD_GRAVITY
import kotlin.math.abs

/** Decides whether a drag run can become a record (RF33, docs/02-design.md §6.4). */
class ConfidenceService {

    /** [slopePct] is negative downhill; it is only judged when the run covered [ConfidenceLimits.minSlopeDistanceM]. */
    fun evaluate(
        samples: List<GpsSample>,
        slopePct: Double?,
        limits: ConfidenceLimits = ConfidenceLimits(),
    ): ConfidenceReport {
        val issues = mutableListOf<ConfidenceIssue>()

        samples.mapNotNull { it.speedAccMps }.median()?.let { acc ->
            when {
                acc > limits.speedAccInvalidMps -> issues += issue(ConfidenceReason.SPEED_ACCURACY, Confidence.INVALID, acc)
                acc > limits.speedAccDoubtfulMps -> issues += issue(ConfidenceReason.SPEED_ACCURACY, Confidence.DOUBTFUL, acc)
            }
        }

        samples.mapNotNull { it.satellites }.minOrNull()?.let { sats ->
            when {
                sats < limits.satellitesInvalid -> issues += issue(ConfidenceReason.SATELLITES, Confidence.INVALID, sats.toDouble())
                sats < limits.satellitesDoubtful -> issues += issue(ConfidenceReason.SATELLITES, Confidence.DOUBTFUL, sats.toDouble())
            }
        }

        if (samples.size >= 2) {
            val gaps = samples.zipWithNext { a, b -> b.timeS - a.timeS }
            val maxGap = gaps.max()
            when {
                maxGap > limits.gapInvalidS -> issues += issue(ConfidenceReason.SAMPLE_GAP, Confidence.INVALID, maxGap)
                maxGap > limits.gapDoubtfulS -> issues += issue(ConfidenceReason.SAMPLE_GAP, Confidence.DOUBTFUL, maxGap)
            }
            val span = samples.last().timeS - samples.first().timeS
            val rate = if (span > 0) (samples.size - 1) / span else 0.0
            if (rate < limits.minRateHz) issues += issue(ConfidenceReason.SAMPLE_RATE, Confidence.DOUBTFUL, rate)

            val maxJump = samples.zipWithNext { a, b ->
                val va = a.speedMps
                val vb = b.speedMps
                val dt = b.timeS - a.timeS
                if (va == null || vb == null || dt <= 0) 0.0 else abs(vb - va) / dt / STANDARD_GRAVITY
            }.max()
            if (maxJump > limits.maxJumpG) issues += issue(ConfidenceReason.SPEED_JUMP, Confidence.INVALID, maxJump)
        }

        samples.mapNotNull { it.horizontalAccM }.median()?.let { acc ->
            if (acc > limits.horizontalAccDoubtfulM) {
                issues += issue(ConfidenceReason.HORIZONTAL_ACCURACY, Confidence.DOUBTFUL, acc)
            }
        }

        if (slopePct != null && -slopePct > limits.maxDownhillPct) {
            issues += issue(ConfidenceReason.DOWNHILL, Confidence.DOUBTFUL, -slopePct)
        }

        return ConfidenceReport.of(issues)
    }

    private fun issue(reason: ConfidenceReason, level: Confidence, value: Double) = ConfidenceIssue(reason, level, value)
}
