package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.DragMetricsState
import br.dev.erick.giro.dto.MetricKind
import br.dev.erick.giro.dto.MetricOption
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Which drag metrics are measured, including the rider's own ranges and braking (RF27, RF28). */
class DragMetricsViewModel(private val settings: SettingsRepository) : ViewModel() {

    private data class Form(val kind: MetricKind = MetricKind.SPEED, val from: String = "", val to: String = "", val error: String? = null)

    private val form = MutableStateFlow(Form())

    val state: StateFlow<DragMetricsState> = combine(settings.settings, form) { prefs, f ->
        DragMetricsState(options(prefs.dragMetricKeys), f.kind, f.from, f.to, f.error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DragMetricsState())

    fun setKind(kind: MetricKind) = form.update { Form(kind = kind) }

    fun setFrom(text: String) = form.update { it.copy(from = text.filter(Char::isDigit).take(4), error = null) }

    fun setTo(text: String) = form.update { it.copy(to = text.filter(Char::isDigit).take(4), error = null) }

    fun toggle(metric: DragMetric, enabled: Boolean) {
        viewModelScope.launch {
            settings.update { s ->
                val keys = if (enabled) s.dragMetricKeys + metric.key else s.dragMetricKeys - metric.key
                s.copy(dragMetricKeys = ordered(keys.distinct()))
            }
        }
    }

    fun remove(metric: DragMetric) = toggle(metric, enabled = false)

    /** Validates the form and adds the metric, switched on. */
    fun add() {
        val f = form.value
        val result = build(f.kind, f.from.toIntOrNull(), f.to.toIntOrNull())
        result.onSuccess { metric ->
            toggle(metric, enabled = true)
            form.update { Form(kind = it.kind) }
        }.onFailure { e -> form.update { it.copy(error = e.message) } }
    }

    companion object {
        private const val MAX_KMH = 350
        private const val MAX_METERS = 2_000

        fun options(keys: List<String>): List<MetricOption> {
            val enabled = keys.toSet()
            val defaults = DragMetric.DEFAULTS.map { MetricOption(it, it.key in enabled, custom = false) }
            val custom = keys.mapNotNull(DragMetric::parse).filter { it !in DragMetric.DEFAULTS }.map { MetricOption(it, true, custom = true) }
            return defaults + custom
        }

        /** Defaults first in their usual order, then the rider's own in the order they were added. */
        fun ordered(keys: List<String>): List<String> {
            val defaults = DragMetric.DEFAULTS.map { it.key }
            return defaults.filter { it in keys } + keys.filter { it !in defaults }
        }

        fun build(kind: MetricKind, from: Int?, to: Int?): Result<DragMetric> = runCatching {
            when (kind) {
                MetricKind.SPEED -> {
                    require(from != null && to != null) { "Preencha as duas velocidades" }
                    require(to in 1..MAX_KMH) { "Use até $MAX_KMH km/h" }
                    require(from < to) { "A velocidade inicial tem que ser menor que a final" }
                    DragMetric.SpeedRange(from, to)
                }
                MetricKind.DISTANCE -> {
                    require(to != null) { "Preencha a distância" }
                    require(to in 10..MAX_METERS) { "Use de 10 a $MAX_METERS metros" }
                    DragMetric.Distance(to)
                }
                MetricKind.BRAKING -> {
                    require(from != null) { "Preencha a velocidade" }
                    require(from in 20..MAX_KMH) { "Use de 20 a $MAX_KMH km/h" }
                    DragMetric.Braking(from)
                }
            }
        }

        val Factory = containerFactory { c, _ -> DragMetricsViewModel(c.settings) }
    }
}
