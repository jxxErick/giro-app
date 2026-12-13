package br.dev.erick.giro.repository

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import br.dev.erick.giro.model.Sample

@Dao
interface SampleRepository {

    @Insert
    suspend fun insertAll(samples: List<Sample>)

    @Query("SELECT * FROM sample WHERE ride_id = :rideId ORDER BY elapsed_nanos")
    suspend fun forRide(rideId: Long): List<Sample>

    @Query("SELECT COALESCE(MAX(segment), 0) FROM sample WHERE ride_id = :rideId")
    suspend fun lastSegment(rideId: Long): Int

    @Query("SELECT COUNT(*) FROM sample WHERE ride_id = :rideId")
    suspend fun count(rideId: Long): Int
}
