package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.GarageRow
import br.dev.erick.giro.dto.GarageState
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.RideRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GarageViewModel(private val bikes: BikeRepository, rides: RideRepository) : ViewModel() {

    private val showArchived = MutableStateFlow(false)

    val state: StateFlow<GarageState> = combine(bikes.observeAll(), rides.observeTotalsByBike(), showArchived) { all, totals, archived ->
        val byBike = totals.associateBy { it.bikeId }
        GarageState(
            rows = all.filter { archived || !it.archived }.map { bike ->
                val total = byBike[bike.id]
                GarageRow(bike, recordedKm = (total?.distanceM ?: 0.0) / 1000, rides = total?.rides ?: 0)
            },
            showArchived = archived,
            hasArchived = all.any { it.archived },
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GarageState())

    fun toggleArchived() {
        showArchived.value = !showArchived.value
    }

    fun makeDefault(bikeId: Long) {
        viewModelScope.launch { bikes.setDefault(bikeId) }
    }

    companion object {
        val Factory = containerFactory { c, _ -> GarageViewModel(c.bikes, c.rides) }
    }
}
