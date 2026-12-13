package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.RideListItem
import br.dev.erick.giro.dto.RidePeriod
import br.dev.erick.giro.dto.RidesState
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.RideRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.ZoneId

/** Ride history with bike and period filters (RF23). */
@OptIn(ExperimentalCoroutinesApi::class)
class RidesViewModel(
    rides: RideRepository,
    bikes: BikeRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private data class Filter(val bikeId: Long? = null, val period: RidePeriod = RidePeriod.ALL)

    private val filter = MutableStateFlow(Filter())

    private val filtered = filter.flatMapLatest { f -> rides.observeFinished(f.bikeId, from(f.period)) }

    val state: StateFlow<RidesState> = combine(filtered, bikes.observeAll(), filter) { list, all, f ->
        val names = all.associate { it.id to it.displayName }
        RidesState(
            loading = false,
            items = list.map { RideListItem(it, names[it.bikeId].orEmpty()) },
            bikes = all,
            bikeId = f.bikeId,
            period = f.period,
            totalDistanceM = list.sumOf { it.distanceM },
            totalMovingMs = list.sumOf { it.movingTimeMs },
            maxSpeedKmh = list.maxOfOrNull { it.maxSpeedKmh } ?: 0.0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RidesState())

    fun selectBike(id: Long?) = filter.update { it.copy(bikeId = id) }

    fun selectPeriod(period: RidePeriod) = filter.update { it.copy(period = period) }

    private fun from(period: RidePeriod): Long {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now()).atZone(zone).toLocalDate()
        return when (period) {
            RidePeriod.ALL -> 0
            RidePeriod.WEEK -> today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
            RidePeriod.MONTH -> today.minusDays(29).atStartOfDay(zone).toInstant().toEpochMilli()
            RidePeriod.YEAR -> today.withDayOfYear(1).atStartOfDay(zone).toInstant().toEpochMilli()
        }
    }

    companion object {
        val Factory = containerFactory { c, _ -> RidesViewModel(c.rides, c.bikes) }
    }
}
