package br.dev.erick.giro.repository

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import br.dev.erick.giro.model.Bike
import kotlinx.coroutines.flow.Flow

@Dao
interface BikeRepository {

    @Query("SELECT * FROM bike WHERE archived = 0 ORDER BY is_default DESC, created_at")
    fun observeActive(): Flow<List<Bike>>

    @Query("SELECT * FROM bike ORDER BY archived, is_default DESC, created_at")
    fun observeAll(): Flow<List<Bike>>

    @Query("SELECT * FROM bike WHERE id = :id")
    fun observe(id: Long): Flow<Bike?>

    @Query("SELECT * FROM bike WHERE id = :id")
    suspend fun find(id: Long): Bike?

    @Query("SELECT * FROM bike WHERE archived = 0 ORDER BY is_default DESC, created_at LIMIT 1")
    fun observeCurrent(): Flow<Bike?>

    @Query("SELECT * FROM bike WHERE archived = 0 ORDER BY is_default DESC, created_at LIMIT 1")
    suspend fun findCurrent(): Bike?

    @Insert
    suspend fun insert(bike: Bike): Long

    @Update
    suspend fun update(bike: Bike)

    /** Exactly one default bike (RF02). */
    @Query("UPDATE bike SET is_default = (id = :id)")
    suspend fun setDefault(id: Long)

    @Query("UPDATE bike SET archived = :archived, is_default = CASE WHEN :archived THEN 0 ELSE is_default END WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)
}
