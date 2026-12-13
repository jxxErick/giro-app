package br.dev.erick.giro.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.RideShareState
import br.dev.erick.giro.engine.service.RideAnalysisService
import br.dev.erick.giro.model.Sample
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.RideRepository
import br.dev.erick.giro.repository.SampleRepository
import br.dev.erick.giro.service.ExportService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Share card, GPX and CSV of one ride (RF45, RF46). */
class RideShareViewModel(
    private val rideId: Long,
    private val rides: RideRepository,
    private val samples: SampleRepository,
    private val bikes: BikeRepository,
    private val analysis: RideAnalysisService,
    private val export: ExportService,
) : ViewModel() {

    private val _state = MutableStateFlow(RideShareState())
    val state: StateFlow<RideShareState> = _state.asStateFlow()

    private var fixes: List<Sample> = emptyList()

    init {
        viewModelScope.launch {
            val ride = rides.find(rideId)
            val bike = ride?.let { bikes.find(it.bikeId) }
            fixes = samples.forRide(rideId)
            val route = withContext(Dispatchers.Default) { analysis.route(fixes.map { it.toGps() }) }
            _state.update { RideShareState(loading = false, ride = ride, bike = bike, route = route) }
        }
    }

    suspend fun gpx(): File? = withContext(Dispatchers.IO) { _state.value.ride?.let { export.gpxFile(it, fixes) } }

    suspend fun csv(): File? = withContext(Dispatchers.IO) { _state.value.ride?.let { export.csvFile(it, fixes) } }

    suspend fun image(card: Bitmap): File? = withContext(Dispatchers.IO) {
        _state.value.ride?.let { export.imageFile(card, ExportService.fileName(it)) }
    }

    fun shareIntent(file: File, mime: String, title: String) = export.shareIntent(file, mime, title)

    companion object {
        val Factory = containerFactory { c, handle ->
            RideShareViewModel(handle.longArg(RideDetailViewModel.ARG_RIDE_ID), c.rides, c.samples, c.bikes, c.rideAnalysis, c.export)
        }
    }
}
