package br.dev.erick.giro.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bike")
data class Bike(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val brand: String,
    val model: String,
    val year: Int? = null,
    @ColumnInfo(name = "displacement_cc") val displacementCc: Int? = null,
    @ColumnInfo(name = "power_hp") val powerHp: Double? = null,
    @ColumnInfo(name = "weight_kg") val weightKg: Double? = null,
    val nickname: String? = null,
    val color: String? = null,
    @ColumnInfo(name = "photo_path") val photoPath: String? = null,
    @ColumnInfo(name = "initial_odometer_km") val initialOdometerKm: Double = 0.0,
    @ColumnInfo(name = "odometer_adjustment_km") val odometerAdjustmentKm: Double = 0.0,
    @ColumnInfo(name = "is_default") val isDefault: Boolean = false,
    val archived: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
) {
    val displayName: String get() = nickname?.takeIf { it.isNotBlank() } ?: "$brand $model"

    /** Odometer estimate (RF04): what it showed at registration, plus the km recorded, plus the manual correction. */
    fun odometerKm(recordedKm: Double): Double = initialOdometerKm + recordedKm + odometerAdjustmentKm
}
