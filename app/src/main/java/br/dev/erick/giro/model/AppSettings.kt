package br.dev.erick.giro.model

import br.dev.erick.giro.engine.model.ConfidenceLimits
import br.dev.erick.giro.engine.model.DragMetric

enum class ThemeMode { DARK, LIGHT, SYSTEM }

/** Everything the rider can adjust (RF27, RF58). */
data class AppSettings(
    val onboardingDone: Boolean = false,
    val dragWarningAccepted: Boolean = false,
    val voiceEnabled: Boolean = true,
    /** 0 turns the periodic summary off. */
    val voiceEveryKm: Int = 5,
    val autoPause: Boolean = true,
    val rollout: Boolean = false,
    val keepScreenOn: Boolean = true,
    val theme: ThemeMode = ThemeMode.DARK,
    val dragMetricKeys: List<String> = DragMetric.DEFAULTS.map { it.key },
    val speedAccDoubtfulMps: Double = ConfidenceLimits().speedAccDoubtfulMps,
    val satellitesDoubtful: Int = ConfidenceLimits().satellitesDoubtful,
    val maxDownhillPct: Double = ConfidenceLimits().maxDownhillPct,
    /** Debug builds only: replay a recorded CSV instead of the GNSS (RNF09). */
    val replayFile: String? = null,
    /** How much faster than real time the replay plays. */
    val replaySpeedUp: Int = 1,
) {
    val dragMetrics: List<DragMetric> get() = dragMetricKeys.mapNotNull { DragMetric.parse(it) }

    val rolloutM: Double get() = if (rollout) ROLLOUT_M else 0.0

    val confidenceLimits: ConfidenceLimits
        get() = ConfidenceLimits().let { base ->
            base.copy(
                speedAccDoubtfulMps = speedAccDoubtfulMps,
                speedAccInvalidMps = maxOf(base.speedAccInvalidMps, speedAccDoubtfulMps * 2),
                satellitesDoubtful = satellitesDoubtful,
                satellitesInvalid = minOf(base.satellitesInvalid, satellitesDoubtful),
                maxDownhillPct = maxDownhillPct,
            )
        }

    companion object {
        /** One foot, the drag strip standard (RF32). */
        const val ROLLOUT_M = 0.3048
    }
}
