package br.dev.erick.giro.engine.model

/** Ordered from best to worst, so the worst issue wins with [maxOf]. */
enum class Confidence { RELIABLE, DOUBTFUL, INVALID }

enum class ConfidenceReason {
    SPEED_ACCURACY,
    SATELLITES,
    SAMPLE_GAP,
    SAMPLE_RATE,
    HORIZONTAL_ACCURACY,
    DOWNHILL,
    SPEED_JUMP,
}

/** [value] is the measured number that broke the limit (m/s, count, s, Hz, m, %, G). */
data class ConfidenceIssue(val reason: ConfidenceReason, val level: Confidence, val value: Double)

data class ConfidenceReport(val confidence: Confidence, val issues: List<ConfidenceIssue>) {
    companion object {
        fun of(issues: List<ConfidenceIssue>) =
            ConfidenceReport(issues.maxOfOrNull { it.level } ?: Confidence.RELIABLE, issues)
    }
}

/** Limits of the confidence badge (docs/02-design.md §6.4). Adjustable in the settings. */
data class ConfidenceLimits(
    val speedAccDoubtfulMps: Double = 1.0,
    val speedAccInvalidMps: Double = 2.0,
    val satellitesDoubtful: Int = 6,
    val satellitesInvalid: Int = 4,
    val gapDoubtfulS: Double = 1.5,
    val gapInvalidS: Double = 3.0,
    val minRateHz: Double = 0.9,
    val horizontalAccDoubtfulM: Double = 15.0,
    val maxDownhillPct: Double = 1.0,
    val minSlopeDistanceM: Double = 100.0,
    val maxJumpG: Double = 2.0,
)
