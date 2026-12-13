package br.dev.erick.giro.dto

import br.dev.erick.giro.model.Bike
import br.dev.erick.giro.model.Ride

data class HomeState(
    val loading: Boolean = true,
    val bike: Bike? = null,
    val bikes: List<Bike> = emptyList(),
    val bikeKm: Double = 0.0,
    val bikeRides: Int = 0,
    val recording: RecordingState = RecordingState.IDLE,
    val openRide: Ride? = null,
    val recent: List<Ride> = emptyList(),
    val replayFile: String? = null,
    val starting: Boolean = false,
    val message: String? = null,
)

data class OnboardingState(
    val step: Int = 0,
    val hasLocation: Boolean = false,
    val hasNotifications: Boolean = false,
    val batteryOk: Boolean = false,
    val manufacturerTip: String? = null,
    val hasBike: Boolean = false,
) {
    val lastStep: Boolean get() = step == STEPS - 1

    companion object {
        const val STEPS = 4
    }
}

data class LiveState(
    val recording: RecordingState = RecordingState.IDLE,
    val keepScreenOn: Boolean = true,
    /** The clock shows only the moving time. */
    val autoPause: Boolean = true,
    val stopping: Boolean = false,
    /** Set when the ride was saved: the screen opens its summary. Zero means it was empty and dropped. */
    val finishedRideId: Long? = null,
)
