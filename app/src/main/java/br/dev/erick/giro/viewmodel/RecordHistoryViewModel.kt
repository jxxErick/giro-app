package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.RecordHistoryState
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.service.RecordService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** How one record of a bike got better over time (RF41). */
class RecordHistoryViewModel(bikeId: Long, key: String, bikes: BikeRepository, records: RecordService) : ViewModel() {

    val state: StateFlow<RecordHistoryState> = combine(bikes.observe(bikeId), records.history(bikeId, key)) { bike, points ->
        RecordHistoryState(loading = false, bikeName = bike?.displayName.orEmpty(), key = key, points = points)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordHistoryState(key = key))

    companion object {
        const val ARG_KEY = "key"

        val Factory = containerFactory { c, handle ->
            RecordHistoryViewModel(
                handle.longArg(BikeDetailViewModel.ARG_BIKE_ID),
                requireNotNull(handle.get<String>(ARG_KEY)),
                c.bikes,
                c.records,
            )
        }
    }
}
