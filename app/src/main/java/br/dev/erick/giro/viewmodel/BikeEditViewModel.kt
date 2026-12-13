package br.dev.erick.giro.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.BikeEditState
import br.dev.erick.giro.dto.BikeForm
import br.dev.erick.giro.model.Bike
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.service.PhotoService
import br.dev.erick.giro.ui.component.Format
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BikeEditViewModel(
    private val bikeId: Long,
    private val bikes: BikeRepository,
    private val photos: PhotoService,
) : ViewModel() {

    private val _state = MutableStateFlow(BikeEditState())
    val state: StateFlow<BikeEditState> = _state.asStateFlow()

    /** Photos imported in this visit; the ones not kept are deleted when leaving. */
    private val importedPhotos = mutableListOf<String>()
    private var originalPhoto: String? = null

    init {
        if (bikeId != 0L) {
            viewModelScope.launch {
                val bike = bikes.find(bikeId) ?: return@launch
                originalPhoto = bike.photoPath
                _state.update { it.copy(form = bike.toForm()) }
            }
        }
    }

    fun edit(change: (BikeForm) -> BikeForm) {
        _state.update { it.copy(form = change(it.form), errors = emptyMap()) }
    }

    fun pickPhoto(uri: Uri) {
        _state.update { it.copy(importingPhoto = true) }
        viewModelScope.launch {
            runCatching { photos.import(uri) }
                .onSuccess { path ->
                    importedPhotos += path
                    _state.update { it.copy(form = it.form.copy(photoPath = path), importingPhoto = false) }
                }
                .onFailure { e -> _state.update { it.copy(importingPhoto = false, message = e.message) } }
        }
    }

    fun removePhoto() = edit { it.copy(photoPath = null) }

    fun messageShown() = _state.update { it.copy(message = null) }

    fun save() {
        val form = _state.value.form
        val errors = validate(form)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val bike = form.toBike()
            val id = if (bike.id == 0L) bikes.insert(bike) else bike.id.also { bikes.update(bike) }
            if (bikes.findCurrent()?.isDefault != true || form.isDefault) bikes.setDefault(id)
            // Keep the chosen photo, drop the replaced and the discarded ones
            (importedPhotos + listOfNotNull(originalPhoto)).filter { it != bike.photoPath }.forEach(photos::delete)
            importedPhotos.clear()
            _state.update { it.copy(saving = false, saved = true) }
        }
    }

    fun setArchived(archived: Boolean) {
        if (bikeId == 0L) return
        viewModelScope.launch {
            bikes.setArchived(bikeId, archived)
            if (archived) bikes.findCurrent()?.let { if (!it.isDefault) bikes.setDefault(it.id) }
            _state.update { it.copy(form = it.form.copy(archived = archived, isDefault = false), saved = archived) }
        }
    }

    override fun onCleared() {
        // Leaving without saving: drop photos imported in this visit
        if (!_state.value.saved) importedPhotos.forEach(photos::delete)
    }

    private fun validate(form: BikeForm): Map<String, String> = buildMap {
        if (form.brand.isBlank()) put("brand", "Informe a marca")
        if (form.model.isBlank()) put("model", "Informe o modelo")
        if (form.year.isNotBlank() && form.year.toIntOrNull()?.takeIf { it in 1900..2100 } == null) put("year", "Ano inválido")
        if (form.displacementCc.isNotBlank() && form.displacementCc.toIntOrNull()?.takeIf { it in 1..5000 } == null) {
            put("displacementCc", "Cilindrada inválida")
        }
        positive(form.powerHp, "powerHp", "Potência inválida")
        positive(form.weightKg, "weightKg", "Peso inválido")
        if (form.initialOdometerKm.isNotBlank() && Format.parseDecimal(form.initialOdometerKm)?.takeIf { it >= 0 } == null) {
            put("initialOdometerKm", "Quilometragem inválida")
        }
    }

    private fun MutableMap<String, String>.positive(text: String, key: String, error: String) {
        if (text.isNotBlank() && Format.parseDecimal(text)?.takeIf { it > 0 } == null) put(key, error)
    }

    private fun Bike.toForm() = BikeForm(
        id = id,
        brand = brand,
        model = model,
        year = year?.toString().orEmpty(),
        displacementCc = displacementCc?.toString().orEmpty(),
        powerHp = powerHp?.let { Format.decimal(it, 0) }.orEmpty(),
        weightKg = weightKg?.let { Format.decimal(it, 0) }.orEmpty(),
        nickname = nickname.orEmpty(),
        color = color.orEmpty(),
        initialOdometerKm = Format.decimal(initialOdometerKm, 0),
        photoPath = photoPath,
        archived = archived,
        isDefault = isDefault,
        createdAt = createdAt,
        odometerAdjustmentKm = odometerAdjustmentKm,
    )

    private fun BikeForm.toBike() = Bike(
        id = id,
        brand = brand.trim(),
        model = model.trim(),
        year = year.toIntOrNull(),
        displacementCc = displacementCc.toIntOrNull(),
        powerHp = Format.parseDecimal(powerHp),
        weightKg = Format.parseDecimal(weightKg),
        nickname = nickname.trim().ifBlank { null },
        color = color.trim().ifBlank { null },
        photoPath = photoPath,
        initialOdometerKm = Format.parseDecimal(initialOdometerKm) ?: 0.0,
        odometerAdjustmentKm = odometerAdjustmentKm,
        isDefault = isDefault,
        archived = archived,
        createdAt = if (createdAt == 0L) System.currentTimeMillis() else createdAt,
    )

    companion object {
        const val ARG_BIKE_ID = "bikeId"

        val Factory = containerFactory { c, handle ->
            BikeEditViewModel(handle.longArg(ARG_BIKE_ID), c.bikes, c.photos)
        }
    }
}
