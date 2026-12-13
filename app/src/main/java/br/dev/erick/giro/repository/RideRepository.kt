package br.dev.erick.giro.repository

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import br.dev.erick.giro.model.BikeTotals
import br.dev.erick.giro.model.Ride
import kotlinx.coroutines.flow.Flow

@Dao
interface RideRepository {

    @Insert
    suspend fun insert(ride: Ride): Long

    @Update
    suspend fun update(ride: Ride)

    @Query("DELETE FROM ride WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM ride WHERE id = :id")
    fun observe(id: Long): Flow<Ride?>

    @Query("SELECT * FROM ride WHERE id = :id")
    suspend fun find(id: Long): Ride?

    /** Rides left open by a recording that did not end (RF09). */
    @Query("SELECT * FROM ride WHERE status != 'FINISHED' ORDER BY started_at")
    suspend fun findOpen(): List<Ride>

    /** Finished rides, optionally of one bike, started in [from, to) (RF23). */
    @Query(
        """
        SELECT * FROM ride
        WHERE status = 'FINISHED' AND (:bikeId IS NULL OR bike_id = :bikeId)
          AND started_at >= :from AND started_at < :to
        ORDER BY started_at DESC
        """,
    )
    fun observeFinished(bikeId: Long?, from: Long = 0, to: Long = Long.MAX_VALUE): Flow<List<Ride>>

    @Query("SELECT * FROM ride WHERE status = 'FINISHED' ORDER BY started_at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<Ride>>

    @Query("SELECT bike_id, SUM(distance_m) AS distance_m, COUNT(*) AS rides FROM ride WHERE status = 'FINISHED' GROUP BY bike_id")
    fun observeTotalsByBike(): Flow<List<BikeTotals>>

    @Query("SELECT COALESCE(SUM(distance_m), 0) FROM ride WHERE bike_id = :bikeId AND status = 'FINISHED'")
    fun observeDistanceM(bikeId: Long): Flow<Double>

    @Query("SELECT COUNT(*) FROM ride WHERE bike_id = :bikeId AND status = 'FINISHED'")
    fun observeCount(bikeId: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(moving_time_ms), 0) FROM ride WHERE bike_id = :bikeId AND status = 'FINISHED'")
    fun observeMovingTimeMs(bikeId: Long): Flow<Long>

    @Query("SELECT * FROM ride WHERE bike_id = :bikeId AND status = 'FINISHED' ORDER BY max_speed_kmh DESC LIMIT 1")
    fun observeFastest(bikeId: Long): Flow<Ride?>

    @Query("SELECT * FROM ride WHERE bike_id = :bikeId AND status = 'FINISHED' ORDER BY distance_m DESC LIMIT 1")
    fun observeLongest(bikeId: Long): Flow<Ride?>

    @Query("SELECT * FROM ride WHERE bike_id = :bikeId AND status = 'FINISHED' ORDER BY started_at")
    fun observeAllOf(bikeId: Long): Flow<List<Ride>>
}
