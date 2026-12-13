package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.LiveState
import br.dev.erick.giro.repository.SettingsRepository
import br.dev.erick.giro.service.RecordingSessionService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The ride being recorded (RF10–RF12). */
class LiveViewModel(private val recording: RecordingSessionService, settings: SettingsRepository) : ViewModel() {

    private data class Local(val stopping: Boolean = false, val finishedRideId: Long? = null)

    private val local = MutableStateFlow(Local())

    val state: StateFlow<LiveState> = combine(recording.state, settings.settings, local) { rec, prefs, l ->
        LiveState(recording = rec, keepScreenOn = prefs.keepScreenOn, autoPause = prefs.autoPause, stopping = l.stopping, finishedRideId = l.finishedRideId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveState(recording = recording.state.value))

    fun pause() {
        viewModelScope.launch { recording.pause() }
    }

    fun resume() {
        viewModelScope.launch { recording.resume() }
    }

    fun stop() {
        if (local.value.stopping) return
        local.update { it.copy(stopping = true) }
        viewModelScope.launch {
            val id = runCatching { recording.stopRide() }.getOrNull()
            local.update { it.copy(stopping = false, finishedRideId = id ?: 0L) }
        }
    }

    fun dismissError() = recording.dismissError()

    companion object {
        val Factory = containerFactory { c, _ -> LiveViewModel(c.recording, c.settings) }
    }
}
