package br.dev.erick.giro.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import br.dev.erick.giro.engine.model.AccelSample
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.math.sqrt

/** Linear acceleration (gravity removed) at ~50 Hz, for the drag launch (RF31). */
class MotionSensorService(private val context: Context) {

    private val manager get() = context.getSystemService(SensorManager::class.java)

    fun accel(): Flow<AccelSample> {
        val sensor = manager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) ?: return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val (x, y, z) = Triple(event.values[0], event.values[1], event.values[2])
                    // Sensor timestamps share the elapsedRealtimeNanos clock with the GNSS fixes
                    trySend(AccelSample(event.timestamp, sqrt((x * x + y * y + z * z).toDouble())))
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            awaitClose { manager.unregisterListener(listener) }
        }
    }
}
