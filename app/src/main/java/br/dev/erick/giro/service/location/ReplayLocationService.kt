package br.dev.erick.giro.service.location

import android.content.Context
import android.os.SystemClock
import br.dev.erick.giro.engine.model.GpsSample
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.math.roundToLong

/**
 * Plays a recorded CSV from the assets in real time instead of the GNSS (RNF09), so rides and
 * drag runs can be tested on the emulator. Columns: t_s,lat,lon,alt_m,speed_mps,hacc_m,speedacc_mps,sats
 */
class ReplayLocationService(
    private val context: Context,
    private val file: String,
    private val speedUp: Double = 1.0,
) : LocationService {

    override val isRealDevice = false

    override fun fixes(): Flow<GpsSample> = flow {
        val rows = read()
        if (rows.isEmpty()) return@flow
        val startClock = SystemClock.elapsedRealtimeNanos()
        // The replay clock runs speedUp times faster than the real one, so it keeps growing across
        // restarts and a recovered ride gets later timestamps than the ones already stored
        val base = (startClock * speedUp).roundToLong()
        val startEpoch = System.currentTimeMillis()
        val t0 = rows.first().timeS
        for (row in rows) {
            // Stored times stay at the recorded pace so speeds match positions; only the wait is shortened
            val offsetS = row.timeS - t0
            val due = base + (offsetS * 1e9).roundToLong()
            val realDue = startClock + (offsetS / speedUp * 1e9).roundToLong()
            val wait = (realDue - SystemClock.elapsedRealtimeNanos()) / 1_000_000
            if (wait > 0) delay(wait)
            emit(
                row.copy(
                    elapsedNanos = due,
                    epochMs = startEpoch + (offsetS * 1000).roundToLong(),
                ),
            )
        }
    }

    private fun read(): List<GpsSample> = context.assets.open("$FOLDER/$file").bufferedReader().useLines { lines ->
        lines.drop(1).filter { it.isNotBlank() }.map { line ->
            val c = line.split(',')
            GpsSample(
                elapsedNanos = (c[0].toDouble() * 1e9).roundToLong(),
                epochMs = 0,
                lat = c[1].toDouble(),
                lon = c[2].toDouble(),
                altitudeM = c[3].toDoubleOrNull(),
                speedMps = c[4].toDoubleOrNull(),
                horizontalAccM = c[5].toDoubleOrNull(),
                speedAccMps = c[6].toDoubleOrNull(),
                satellites = c[7].toIntOrNull(),
            )
        }.toList()
    }

    companion object {
        const val FOLDER = "replay"

        fun available(context: Context): List<String> =
            context.assets.list(FOLDER)?.filter { it.endsWith(".csv") }?.sorted().orEmpty()
    }
}
