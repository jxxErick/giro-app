package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.BuildConfig
import br.dev.erick.giro.model.AppSettings
import br.dev.erick.giro.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settings: SettingsRepository,
    /** Replay files bundled in debug builds; empty in release. */
    val replayFiles: List<String>,
) : ViewModel() {

    val state: StateFlow<AppSettings?> = settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val version: String = BuildConfig.VERSION_NAME
    val debug: Boolean = BuildConfig.DEBUG

    fun update(change: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settings.update(change) }
    }

    companion object {
        val Factory = containerFactory { c, _ ->
            SettingsViewModel(c.settings, if (BuildConfig.DEBUG) c.replayFiles() else emptyList())
        }
    }
}
