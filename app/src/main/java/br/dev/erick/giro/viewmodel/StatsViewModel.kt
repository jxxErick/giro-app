package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.StatsPeriod
import br.dev.erick.giro.dto.StatsState
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.DragRepository
import br.dev.erick.giro.repository.RideRepository
import br.dev.erick.giro.service.StatsService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Totals by period with a bike filter (RF42) and the bikes side by side (RF43). */
class StatsViewModel(
    rides: RideRepository,
    bikes: BikeRepository,
    drag: DragRepository,
    private val stats: StatsService,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    /** [selected] null follows the latest period. */
    private data class Filter(val period: StatsPeriod = StatsPeriod.WEEK, val bikeId: Long? = null, val selected: Int? = null)

    private val filter = MutableStateFlow(Filter())

    val state: StateFlow<StatsState> = combine(rides.observeFinished(null), bikes.observeActive(), drag.observeBestsByBike(), filter) { all, active, bests, f ->
        val mine = if (f.bikeId == null) all else all.filter { it.bikeId == f.bikeId }
        val buckets = stats.buckets(mine, f.period, now())
        StatsState(
            loading = false,
            period = f.period,
            bikeId = f.bikeId,
            bikes = active,
            buckets = buckets,
            selected = (f.selected ?: buckets.lastIndex).coerceAtMost(buckets.lastIndex),
            comparison = if (active.size >= 2) stats.compare(active, all, bests) else emptyList(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsState())

    fun selectPeriod(period: StatsPeriod) = filter.update { it.copy(period = period, selected = null) }

    fun selectBike(id: Long?) = filter.update { it.copy(bikeId = id) }

    fun selectBucket(index: Int) = filter.update { it.copy(selected = index) }

    companion object {
        val Factory = containerFactory { c, _ -> StatsViewModel(c.rides, c.bikes, c.drag, c.stats) }
    }
}
