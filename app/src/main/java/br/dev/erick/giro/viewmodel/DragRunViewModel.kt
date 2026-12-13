package br.dev.erick.giro.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.CompareOption
import br.dev.erick.giro.dto.CurveData
import br.dev.erick.giro.dto.DragRunState
import br.dev.erick.giro.model.DragPoint
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.DragRepository
import br.dev.erick.giro.service.ExportService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** One drag attempt: times, curve and the overlay with another attempt (RF34, RF36). */
class DragRunViewModel(
    private val attemptId: Long,
    private val drag: DragRepository,
    bikes: BikeRepository,
    private val export: ExportService,
) : ViewModel() {

    private val _state = MutableStateFlow(DragRunState())
    val state: StateFlow<DragRunState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val results = drag.results(attemptId)
            val curve = curveOf(drag.points(attemptId))
            _state.update { it.copy(results = results, curve = curve) }
        }
        viewModelScope.launch {
            combine(drag.observeAttempt(attemptId), drag.observeRecentAttempts(RECENT), bikes.observeAll()) { attempt, recent, all ->
                val names = all.associate { it.id to it.displayName }
                val bike = all.firstOrNull { it.id == attempt?.bikeId }
                val options = recent.filter { it.id != attemptId }.map { CompareOption(it, names[it.bikeId].orEmpty()) }
                val change: (DragRunState) -> DragRunState = { s ->
                    s.copy(loading = false, attempt = attempt, bikeName = bike?.displayName.orEmpty(), bikePhoto = bike?.photoPath, options = options)
                }
                change
            }.collect { change -> _state.update(change) }
        }
    }

    fun compareWith(option: CompareOption?) {
        _state.update { it.copy(compareWith = option, compareCurve = null) }
        if (option == null) return
        viewModelScope.launch {
            val curve = curveOf(drag.points(option.attempt.id))
            _state.update { if (it.compareWith == option) it.copy(compareCurve = curve) else it }
        }
    }

    /** RF45: the share card as a PNG in the shared cache folder. */
    suspend fun image(card: Bitmap): File = withContext(Dispatchers.IO) { export.imageFile(card, "giro-arrancada-$attemptId") }

    fun shareIntent(file: File) = export.shareIntent(file, "image/png", "Compartilhar arrancada")

    fun delete() {
        viewModelScope.launch {
            drag.deleteAttempt(attemptId)
            _state.update { it.copy(deleted = true) }
        }
    }

    companion object {
        const val ARG_RUN_ID = "runId"
        private const val RECENT = 30

        fun curveOf(points: List<DragPoint>) = CurveData(
            timeS = DoubleArray(points.size) { points[it].timeS },
            speedKmh = DoubleArray(points.size) { points[it].speedKmh },
        )

        val Factory = containerFactory { c, handle -> DragRunViewModel(handle.longArg(ARG_RUN_ID), c.drag, c.bikes, c.export) }
    }
}
