package br.dev.erick.giro.ui.navigation

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val LIVE = "live"
    const val RIDES = "rides"
    const val RIDE = "ride/{rideId}"
    const val GARAGE = "garage"
    const val BIKE = "bike/{bikeId}"
    const val BIKE_EDIT = "bike/edit/{bikeId}"
    const val DRAG = "drag"
    const val DRAG_RUN = "drag/run/{runId}"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val DRAG_METRICS = "settings/drag-metrics"

    fun ride(id: Long) = "ride/$id"
    fun bike(id: Long) = "bike/$id"

    /** Id 0 opens an empty form for a new bike. */
    fun bikeEdit(id: Long) = "bike/edit/$id"
    fun dragRun(id: Long) = "drag/run/$id"
}
