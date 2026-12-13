package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.AttemptRow
import br.dev.erick.giro.dto.DragState
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.engine.model.SessionAttempt
import br.dev.erick.giro.engine.service.SessionSummaryService
import br.dev.erick.giro.model.DragAttempt
import br.dev.erick.giro.model.DragAttemptResult
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.DragRepository
import br.dev.erick.giro.repository.SettingsRepository
import br.dev.erick.giro.service.DeviceService
import br.dev.erick.giro.service.RecordingSessionService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Drag mode (RF26–RF37): first-use warning, the live run and the session summary. */
@OptIn(ExperimentalCoroutinesApi::class)
class DragViewModel(
    private val settings: SettingsRepository,
    bikes: BikeRepository,
    drag: DragRepository,
    private val recording: RecordingSessionService,
    private val summary: SessionSummaryService,
    private val device: DeviceService,
) : ViewModel() {

    private data class Local(val sessionId: Long? = null, val starting: Boolean = false, val message: String? = null)

    private val local = MutableStateFlow(Local(sessionId = recording.state.value.dragSessionId))

    private val session = local.flatMapLatest { l ->
        val id = l.sessionId ?: return@flatMapLatest flowOf(emptyList<DragAttempt>() to emptyList())
        combine(drag.observeAttempts(id), drag.observeSessionResults(id)) { a, r -> a to r }
    }

    val state: StateFlow<DragState> = combine(recording.state, settings.settings, bikes.observeCurrent(), session, local) { rec, prefs, bike, (attempts, results), l ->
        val metrics = prefs.dragMetrics
        val rows = rows(attempts, results)
        DragState(
            loading = false,
            warningAccepted = prefs.dragWarningAccepted,
            bike = bike,
            metrics = metrics,
            rollout = prefs.rollout,
            recording = rec,
            sessionId = l.sessionId,
            attempts = rows,
            summary = summary.summarize(rows.map { it.toSessionAttempt() }, metrics),
            replayFile = prefs.replayFile,
            starting = l.starting,
            message = l.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DragState(recording = recording.state.value))

    val needsLocation: Boolean get() = !device.hasLocation()

    init {
        // Follow the running session, and keep the last one on screen after it ends
        viewModelScope.launch {
            recording.state.collect { rec -> rec.dragSessionId?.let { id -> local.update { it.copy(sessionId = id) } } }
        }
    }

    /** RF37: the rider confirms once that drag runs happen only on a track or closed area. */
    fun acceptWarning() {
        viewModelScope.launch { settings.update { it.copy(dragWarningAccepted = true) } }
    }

    /** Starts a session on the current bike; [onStarted] starts the foreground service. */
    fun start(onStarted: () -> Unit) {
        val bike = state.value.bike ?: return
        if (local.value.starting) return
        local.update { it.copy(starting = true) }
        viewModelScope.launch {
            runCatching { recording.startDrag(bike.id) }
                .onSuccess { id ->
                    local.update { it.copy(sessionId = id) }
                    onStarted()
                }
                .onFailure { e -> local.update { it.copy(message = e.message ?: "Não deu para começar a sessão") } }
            local.update { it.copy(starting = false) }
        }
    }

    fun stop() {
        viewModelScope.launch {
            val kept = recording.stopDrag()
            if (kept == null) local.update { it.copy(sessionId = null) }
        }
    }

    fun messageShown() = local.update { it.copy(message = null) }

    fun dismissError() = recording.dismissError()

    companion object {
        fun rows(attempts: List<DragAttempt>, results: List<DragAttemptResult>): List<AttemptRow> {
            val byAttempt = results.groupBy { it.attemptId }
            return attempts.mapIndexed { i, a ->
                AttemptRow(a, byAttempt[a.id].orEmpty().associateBy { it.metricKey }, number = attempts.size - i)
            }
        }

        private fun AttemptRow.toSessionAttempt() = SessionAttempt(
            confidence = attempt.confidence,
            timesS = results.values.mapNotNull { r -> DragMetric.parse(r.metricKey)?.let { it to r.timeS } }.toMap(),
        )

        val Factory = containerFactory { c, _ ->
            DragViewModel(c.settings, c.bikes, c.drag, c.recording, c.sessionSummary, c.device)
        }
    }
}
