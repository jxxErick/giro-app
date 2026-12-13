package br.dev.erick.giro.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import br.dev.erick.giro.model.AppSettings
import br.dev.erick.giro.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** The rider's preferences, kept in DataStore. */
class SettingsRepository(private val store: DataStore<Preferences>) {

    private object Keys {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val dragWarningAccepted = booleanPreferencesKey("drag_warning_accepted")
        val voiceEnabled = booleanPreferencesKey("voice_enabled")
        val voiceEveryKm = intPreferencesKey("voice_every_km")
        val autoPause = booleanPreferencesKey("auto_pause")
        val rollout = booleanPreferencesKey("rollout")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val theme = stringPreferencesKey("theme")
        val dragMetrics = stringPreferencesKey("drag_metrics")
        val speedAccDoubtful = doublePreferencesKey("speed_acc_doubtful")
        val satellitesDoubtful = intPreferencesKey("satellites_doubtful")
        val maxDownhill = doublePreferencesKey("max_downhill")
        val replayFile = stringPreferencesKey("replay_file")
        val replaySpeedUp = intPreferencesKey("replay_speed_up")
    }

    val settings: Flow<AppSettings> = store.data.map(::read)

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(change: (AppSettings) -> AppSettings) {
        store.edit { p ->
            val next = change(read(p))
            p[Keys.onboardingDone] = next.onboardingDone
            p[Keys.dragWarningAccepted] = next.dragWarningAccepted
            p[Keys.voiceEnabled] = next.voiceEnabled
            p[Keys.voiceEveryKm] = next.voiceEveryKm
            p[Keys.autoPause] = next.autoPause
            p[Keys.rollout] = next.rollout
            p[Keys.keepScreenOn] = next.keepScreenOn
            p[Keys.theme] = next.theme.name
            p[Keys.dragMetrics] = next.dragMetricKeys.joinToString(",")
            p[Keys.speedAccDoubtful] = next.speedAccDoubtfulMps
            p[Keys.satellitesDoubtful] = next.satellitesDoubtful
            p[Keys.maxDownhill] = next.maxDownhillPct
            val replay = next.replayFile
            if (replay != null) p[Keys.replayFile] = replay else p.remove(Keys.replayFile)
            p[Keys.replaySpeedUp] = next.replaySpeedUp
        }
    }

    private fun read(p: Preferences): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            onboardingDone = p[Keys.onboardingDone] ?: defaults.onboardingDone,
            dragWarningAccepted = p[Keys.dragWarningAccepted] ?: defaults.dragWarningAccepted,
            voiceEnabled = p[Keys.voiceEnabled] ?: defaults.voiceEnabled,
            voiceEveryKm = p[Keys.voiceEveryKm] ?: defaults.voiceEveryKm,
            autoPause = p[Keys.autoPause] ?: defaults.autoPause,
            rollout = p[Keys.rollout] ?: defaults.rollout,
            keepScreenOn = p[Keys.keepScreenOn] ?: defaults.keepScreenOn,
            theme = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: defaults.theme,
            dragMetricKeys = p[Keys.dragMetrics]?.split(',')?.filter { it.isNotBlank() } ?: defaults.dragMetricKeys,
            speedAccDoubtfulMps = p[Keys.speedAccDoubtful] ?: defaults.speedAccDoubtfulMps,
            satellitesDoubtful = p[Keys.satellitesDoubtful] ?: defaults.satellitesDoubtful,
            maxDownhillPct = p[Keys.maxDownhill] ?: defaults.maxDownhillPct,
            replayFile = p[Keys.replayFile],
            replaySpeedUp = p[Keys.replaySpeedUp] ?: defaults.replaySpeedUp,
        )
    }
}
