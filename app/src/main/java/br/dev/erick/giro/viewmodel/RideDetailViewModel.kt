package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.RideDetailState
import br.dev.erick.giro.dto.RideProfile
import br.dev.erick.giro.engine.model.GpsSample
import br.dev.erick.giro.engine.model.LatLon
import br.dev.erick.giro.engine.model.ProfilePoint
import br.dev.erick.giro.engine.model.RideStats
import br.dev.erick.giro.engine.model.RouteSegment
import br.dev.erick.giro.engine.service.RideAnalysisService
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.RideRepository
import br.dev.erick.giro.repository.SampleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ride summary (RF17–RF22): numbers, map, charts and splits, computed from the stored fixes. */
class RideDetailViewModel(
    private val rideId: Long,
    private val rides: RideRepository,
    private val samples: SampleRepository,
    bikes: BikeRepository,
    private val analysis: RideAnalysisService,
) : ViewModel() {

    private val _state = MutableStateFlow(RideDetailState())
    val state: StateFlow<RideDetailState> = _state.asStateFlow()

    /** Fixes kept for exports, loaded once. */
    var fixes: List<GpsSample> = emptyList()
        private set

    init {
        viewModelScope.launch {
            combine(rides.observe(rideId), bikes.observeAll()) { ride, all -> ride to all }.collect { (ride, all) ->
                _state.update { it.copy(ride = ride, bikes = all.filter { b -> !b.archived || b.id == ride?.bikeId }, bike = all.firstOrNull { b -> b.id == ride?.bikeId }) }
            }
        }
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.Default) {
                val gps = samples.forRide(rideId).map { it.toGps() }
                val profile = analysis.profile(gps)
                Loaded(gps, analysis.analyze(gps), analysis.route(gps), profile, thin(profile))
            }
            fixes = loaded.gps
            _state.update {
                it.copy(
                    loading = false,
                    stats = loaded.stats,
                    route = loaded.route,
                    start = loaded.full.firstOrNull()?.position,
                    end = loaded.full.lastOrNull()?.position,
                    profile = loaded.chart,
                )
            }
        }
    }

    fun save(title: String, note: String, bikeId: Long) {
        val ride = _state.value.ride ?: return
        viewModelScope.launch {
            rides.update(ride.copy(title = title.trim().ifBlank { ride.title }, note = note.trim().ifBlank { null }, bikeId = bikeId))
        }
    }

    fun delete() {
        viewModelScope.launch {
            rides.delete(rideId)
            _state.update { it.copy(deleted = true) }
        }
    }

    private class Loaded(
        val gps: List<GpsSample>,
        val stats: RideStats,
        val route: List<RouteSegment>,
        val full: List<ProfilePoint>,
        val chart: RideProfile,
    )

    companion object {
        const val ARG_RIDE_ID = "rideId"
        private const val MAX_CHART_POINTS = 600

        /** Keeps at most [MAX_CHART_POINTS] points, always including the fastest one. */
        fun thin(points: List<ProfilePoint>): RideProfile {
            val step = (points.size + MAX_CHART_POINTS - 1) / MAX_CHART_POINTS
            val fastest = points.indices.maxByOrNull { points[it].speedKmh }
            val kept = points.indices.filter { it % step.coerceAtLeast(1) == 0 || it == fastest || it == points.lastIndex }.map { points[it] }
            val hasAltitude = kept.count { it.altitudeM != null } >= kept.size / 2 && kept.isNotEmpty()
            var lastAlt = kept.firstOrNull { it.altitudeM != null }?.altitudeM ?: 0.0
            return RideProfile(
                distanceKm = DoubleArray(kept.size) { kept[it].distanceM / 1000 },
                speedKmh = DoubleArray(kept.size) { kept[it].speedKmh },
                altitudeM = if (hasAltitude) DoubleArray(kept.size) { i -> (kept[i].altitudeM ?: lastAlt).also { a -> lastAlt = a } } else null,
                positions = kept.map { LatLon(it.position.lat, it.position.lon) },
            )
        }

        val Factory = containerFactory { c, handle ->
            RideDetailViewModel(handle.longArg(ARG_RIDE_ID), c.rides, c.samples, c.bikes, c.rideAnalysis)
        }
    }
}
