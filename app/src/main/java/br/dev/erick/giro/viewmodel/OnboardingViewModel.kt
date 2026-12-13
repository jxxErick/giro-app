package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.OnboardingState
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.SettingsRepository
import br.dev.erick.giro.service.DeviceService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** First run (RF57): what the app does, permissions, battery and the first bike. */
class OnboardingViewModel(
    private val settings: SettingsRepository,
    private val device: DeviceService,
    private val bikes: BikeRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(OnboardingState(manufacturerTip = device.manufacturerTip()))
    val state: StateFlow<OnboardingState> = _state.asStateFlow()

    init {
        refresh()
    }

    /** Called when the screen comes back from a system dialog or the settings. */
    fun refresh() {
        viewModelScope.launch {
            val hasBike = bikes.findCurrent() != null
            _state.update {
                it.copy(
                    hasLocation = device.hasLocation(),
                    hasNotifications = device.hasNotifications(),
                    batteryOk = device.ignoresBatteryOptimizations(),
                    hasBike = hasBike,
                )
            }
        }
    }

    fun batteryIntent() = device.batteryOptimizationIntent()

    fun appSettingsIntent() = device.appSettingsIntent()

    fun next() = _state.update { it.copy(step = (it.step + 1).coerceAtMost(OnboardingState.STEPS - 1)) }

    fun back() = _state.update { it.copy(step = (it.step - 1).coerceAtLeast(0)) }

    /** Returns through [onDone] whether a bike still has to be registered. */
    fun finish(onDone: (needsBike: Boolean) -> Unit) {
        viewModelScope.launch {
            settings.update { it.copy(onboardingDone = true) }
            onDone(bikes.findCurrent() == null)
        }
    }

    companion object {
        val Factory = containerFactory { c, _ -> OnboardingViewModel(c.settings, c.device, c.bikes) }
    }
}
