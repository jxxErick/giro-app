package br.dev.erick.giro.service.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import br.dev.erick.giro.engine.model.GpsSample
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.atomic.AtomicInteger

/**
 * Raw GNSS fixes from the GPS provider, at the highest rate the chip gives (docs/02-design.md §5).
 * No Google Play Services: the Doppler speed and its accuracy come straight from the chip.
 */
class GnssLocationService(private val context: Context) : LocationService {

    override val isRealDevice = true

    private val manager get() = context.getSystemService(LocationManager::class.java)

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isGpsEnabled(): Boolean = manager.isProviderEnabled(LocationManager.GPS_PROVIDER)

    @SuppressLint("MissingPermission")
    override fun fixes(): Flow<GpsSample> = callbackFlow {
        check(hasPermission()) { "Sem permissão de localização" }
        val usedInFix = AtomicInteger(-1)
        val handler = Handler(Looper.getMainLooper())

        val status = object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatus) {
                usedInFix.set((0 until status.satelliteCount).count { status.usedInFix(it) })
            }
        }
        val listener = LocationListener { location -> trySend(location.toSample(usedInFix.get())) }

        manager.registerGnssStatusCallback(status, handler)
        manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, listener, Looper.getMainLooper())

        awaitClose {
            manager.removeUpdates(listener)
            manager.unregisterGnssStatusCallback(status)
        }
    }

    private fun Location.toSample(satellites: Int) = GpsSample(
        elapsedNanos = elapsedRealtimeNanos,
        epochMs = time,
        lat = latitude,
        lon = longitude,
        altitudeM = if (hasAltitude()) altitude else null,
        speedMps = if (hasSpeed()) speed.toDouble() else null,
        bearingDeg = if (hasBearing()) bearing.toDouble() else null,
        horizontalAccM = if (hasAccuracy()) accuracy.toDouble() else null,
        speedAccMps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasSpeedAccuracy()) {
            speedAccuracyMetersPerSecond.toDouble()
        } else {
            null
        },
        satellites = satellites.takeIf { it >= 0 },
    )
}
