package br.dev.erick.giro.service.location

import br.dev.erick.giro.engine.model.GpsSample
import kotlinx.coroutines.flow.Flow

/** A source of fixes: the real GNSS or a replayed file (RNF09). */
interface LocationService {
    /** Cold flow: starts listening on collect and stops when cancelled. */
    fun fixes(): Flow<GpsSample>

    /** False for replays, where the accelerometer does not match the fixes. */
    val isRealDevice: Boolean
}
