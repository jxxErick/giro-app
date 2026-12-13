package br.dev.erick.giro.dto

import br.dev.erick.giro.model.Bike

data class GarageRow(val bike: Bike, val recordedKm: Double, val rides: Int) {
    val odometerKm: Double get() = bike.odometerKm(recordedKm)
}

data class GarageState(
    val rows: List<GarageRow> = emptyList(),
    val showArchived: Boolean = false,
    val hasArchived: Boolean = false,
    val loading: Boolean = true,
)

/** What the bike form holds while the rider types (RF01). Numbers stay as text until saved. */
data class BikeForm(
    val id: Long = 0,
    val brand: String = "",
    val model: String = "",
    val year: String = "",
    val displacementCc: String = "",
    val powerHp: String = "",
    val weightKg: String = "",
    val nickname: String = "",
    val color: String = "",
    val initialOdometerKm: String = "",
    val photoPath: String? = null,
    val archived: Boolean = false,
    val isDefault: Boolean = false,
    val createdAt: Long = 0,
    val odometerAdjustmentKm: Double = 0.0,
)

data class BikeEditState(
    val form: BikeForm = BikeForm(),
    val errors: Map<String, String> = emptyMap(),
    val importingPhoto: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val message: String? = null,
) {
    val isNew: Boolean get() = form.id == 0L
}
