package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.BikeDetailState
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.RideRepository
import br.dev.erick.giro.repository.SettingsRepository
import br.dev.erick.giro.service.RecordService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Bike sheet (RF03, RF04): totals, odometer, records and recent rides. */
@OptIn(ExperimentalCoroutinesApi::class)
class BikeDetailViewModel(
    private val bikeId: Long,
    private val bikes: BikeRepository,
    rides: RideRepository,
    settings: SettingsRepository,
    records: RecordService,
) : ViewModel() {

    private val totals = combine(rides.observeDistanceM(bikeId), rides.observeCount(bikeId), rides.observeMovingTimeMs(bikeId), ::Triple)

    private val bikeRecords = settings.settings.map { it.dragMetrics }.flatMapLatest { metrics -> records.observe(bikeId, metrics) }

    val state: StateFlow<BikeDetailState> = combine(
        bikes.observe(bikeId),
        totals,
        bikeRecords,
        rides.observeFinished(bikeId),
    ) { bike, (meters, count, moving), recs, list ->
        BikeDetailState(
            loading = false,
            bike = bike,
            recordedKm = meters / 1000,
            rides = count,
            movingMs = moving,
            records = recs,
            recent = list.take(RECENT),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BikeDetailState())

    /** RF04: the rider reads the dashboard; the difference to the estimate becomes the correction. */
    fun correctOdometer(readingKm: Double) {
        val current = state.value
        val bike = current.bike ?: return
        viewModelScope.launch {
            bikes.update(bike.copy(odometerAdjustmentKm = adjustmentFor(readingKm, bike.initialOdometerKm, current.recordedKm)))
        }
    }

    companion object {
        const val ARG_BIKE_ID = "bikeId"
        private const val RECENT = 5

        fun adjustmentFor(readingKm: Double, initialKm: Double, recordedKm: Double): Double = readingKm - initialKm - recordedKm

        val Factory = containerFactory { c, handle ->
            BikeDetailViewModel(handle.longArg(ARG_BIKE_ID), c.bikes, c.rides, c.settings, c.records)
        }
    }
}
