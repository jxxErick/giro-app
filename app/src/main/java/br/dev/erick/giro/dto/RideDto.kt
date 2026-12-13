package br.dev.erick.giro.dto

import br.dev.erick.giro.engine.model.LatLon
import br.dev.erick.giro.engine.model.RideStats
import br.dev.erick.giro.engine.model.RouteSegment
import br.dev.erick.giro.model.Bike
import br.dev.erick.giro.model.Ride

/** The ride profile thinned out for the charts; index i is the same point in every array. */
class RideProfile(
    val distanceKm: DoubleArray,
    val speedKmh: DoubleArray,
    /** Null when the fixes had no altitude. */
    val altitudeM: DoubleArray?,
    val positions: List<LatLon>,
) {
    val isEmpty: Boolean get() = distanceKm.size < 2
}

data class RideDetailState(
    val loading: Boolean = true,
    val ride: Ride? = null,
    val bike: Bike? = null,
    val bikes: List<Bike> = emptyList(),
    val stats: RideStats? = null,
    val route: List<RouteSegment> = emptyList(),
    val start: LatLon? = null,
    val end: LatLon? = null,
    val profile: RideProfile? = null,
    val deleted: Boolean = false,
)

enum class RidePeriod(val label: String) {
    ALL("Tudo"),
    WEEK("7 dias"),
    MONTH("30 dias"),
    YEAR("Este ano"),
}

data class RideListItem(val ride: Ride, val bikeName: String)

data class RidesState(
    val loading: Boolean = true,
    val items: List<RideListItem> = emptyList(),
    val bikes: List<Bike> = emptyList(),
    val bikeId: Long? = null,
    val period: RidePeriod = RidePeriod.ALL,
    val totalDistanceM: Double = 0.0,
    val totalMovingMs: Long = 0,
    val maxSpeedKmh: Double = 0.0,
)

/** The ride share screen (RF45, RF46): the card is drawn from this. */
data class RideShareState(
    val loading: Boolean = true,
    val ride: Ride? = null,
    val bike: Bike? = null,
    val route: List<RouteSegment> = emptyList(),
)
