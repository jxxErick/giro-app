package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.HomeState
import br.dev.erick.giro.model.Ride
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.RideRepository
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

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val bikes: BikeRepository,
    rides: RideRepository,
    settings: SettingsRepository,
    private val recording: RecordingSessionService,
    private val device: DeviceService,
    private val openRides: suspend () -> List<Ride>,
) : ViewModel() {

    private data class Local(val openRide: Ride? = null, val starting: Boolean = false, val message: String? = null)

    private val local = MutableStateFlow(Local())

    private val bikeTotals = bikes.observeCurrent().flatMapLatest { bike ->
        if (bike == null) {
            flowOf(0.0 to 0)
        } else {
            combine(rides.observeDistanceM(bike.id), rides.observeCount(bike.id)) { m, n -> bike.odometerKm(m / 1000) to n }
        }
    }

    val state: StateFlow<HomeState> = combine(
        combine(bikes.observeCurrent(), bikes.observeActive(), bikeTotals, ::Triple),
        rides.observeRecent(3),
        recording.state,
        settings.settings,
        local,
    ) { (bike, all, totals), recent, rec, prefs, l ->
        HomeState(
            loading = false,
            bike = bike,
            bikes = all,
            bikeKm = totals.first,
            bikeRides = totals.second,
            recording = rec,
            openRide = l.openRide.takeIf { !rec.active },
            recent = recent,
            replayFile = prefs.replayFile,
            starting = l.starting,
            message = l.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    init {
        checkOpenRide()
    }

    val needsLocation: Boolean get() = !device.hasLocation()

    fun checkOpenRide() {
        viewModelScope.launch {
            if (recording.isActive) return@launch
            local.update { it.copy(openRide = openRides().lastOrNull()) }
        }
    }

    fun selectBike(id: Long) {
        viewModelScope.launch { bikes.setDefault(id) }
    }

    /** Starts a ride on the current bike; [onStarted] runs on the main thread to start the foreground service. */
    fun startRide(onStarted: () -> Unit) {
        val bike = state.value.bike ?: return
        if (local.value.starting) return
        local.update { it.copy(starting = true) }
        viewModelScope.launch {
            runCatching { recording.startRide(bike.id) }
                .onSuccess { onStarted() }
                .onFailure { e -> local.update { it.copy(message = e.message ?: "Não deu para começar a gravar") } }
            local.update { it.copy(starting = false) }
        }
    }

    /** Continues the ride left open (RF09). */
    fun continueOpenRide(onStarted: () -> Unit) {
        viewModelScope.launch {
            if (recording.resumeOpenRide()) onStarted()
            local.update { it.copy(openRide = null) }
        }
    }

    /** Closes the ride left open with what was recorded; [onSaved] gets its id. */
    fun finishOpenRide(onSaved: (Long?) -> Unit) {
        viewModelScope.launch {
            val id = recording.finishOpenRides()
            local.update { it.copy(openRide = null) }
            onSaved(id)
        }
    }

    fun messageShown() = local.update { it.copy(message = null) }

    companion object {
        val Factory = containerFactory { c, _ ->
            HomeViewModel(c.bikes, c.rides, c.settings, c.recording, c.device, openRides = { c.rides.findOpen() })
        }
    }
}
