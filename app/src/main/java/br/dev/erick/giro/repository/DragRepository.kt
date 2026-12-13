package br.dev.erick.giro.repository

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import br.dev.erick.giro.model.BikeMetricBest
import br.dev.erick.giro.model.DragAttempt
import br.dev.erick.giro.model.DragAttemptResult
import br.dev.erick.giro.model.DragPoint
import br.dev.erick.giro.model.DragSession
import br.dev.erick.giro.model.MetricBest
import br.dev.erick.giro.model.MetricHistoryPoint
import br.dev.erick.giro.model.MetricRecord
import kotlinx.coroutines.flow.Flow

@Dao
abstract class DragRepository {

    @Insert
    abstract suspend fun insertSession(session: DragSession): Long

    @Query("UPDATE drag_session SET ended_at = :endedAt WHERE id = :id")
    abstract suspend fun endSession(id: Long, endedAt: Long)

    @Insert
    protected abstract suspend fun insertAttempt(attempt: DragAttempt): Long

    @Insert
    protected abstract suspend fun insertResults(results: List<DragAttemptResult>)

    @Insert
    protected abstract suspend fun insertPoints(points: List<DragPoint>)

    /** Stores an attempt with its results and curve in one transaction. */
    @Transaction
    open suspend fun saveAttempt(attempt: DragAttempt, results: List<DragAttemptResult>, points: List<DragPoint>): Long {
        val id = insertAttempt(attempt)
        insertResults(results.map { it.copy(attemptId = id) })
        insertPoints(points.map { it.copy(attemptId = id) })
        return id
    }

    @Query("DELETE FROM drag_session WHERE id = :id")
    abstract suspend fun deleteSession(id: Long)

    @Query("DELETE FROM drag_attempt WHERE id = :id")
    abstract suspend fun deleteAttempt(id: Long)

    @Query("SELECT * FROM drag_attempt WHERE session_id = :sessionId ORDER BY started_at DESC")
    abstract fun observeAttempts(sessionId: Long): Flow<List<DragAttempt>>

    @Query(
        """
        SELECT r.* FROM drag_result r JOIN drag_attempt a ON a.id = r.attempt_id
        WHERE a.session_id = :sessionId
        """,
    )
    abstract fun observeSessionResults(sessionId: Long): Flow<List<DragAttemptResult>>

    @Query("SELECT * FROM drag_attempt WHERE bike_id = :bikeId ORDER BY started_at DESC")
    abstract fun observeAttemptsOfBike(bikeId: Long): Flow<List<DragAttempt>>

    @Query("SELECT * FROM drag_attempt ORDER BY started_at DESC LIMIT :limit")
    abstract fun observeRecentAttempts(limit: Int): Flow<List<DragAttempt>>

    @Query("SELECT * FROM drag_attempt WHERE id = :id")
    abstract fun observeAttempt(id: Long): Flow<DragAttempt?>

    @Query("SELECT * FROM drag_result WHERE attempt_id = :attemptId")
    abstract suspend fun results(attemptId: Long): List<DragAttemptResult>

    @Query("SELECT * FROM drag_point WHERE attempt_id = :attemptId ORDER BY t_s")
    abstract suspend fun points(attemptId: Long): List<DragPoint>

    /** Best reliable time of each metric of a bike (RF39, RF40). */
    @Query(
        """
        SELECT r.metric_key AS metric_key, MIN(r.time_s) AS best_s
        FROM drag_result r JOIN drag_attempt a ON a.id = r.attempt_id
        WHERE a.bike_id = :bikeId AND a.confidence = 'RELIABLE'
        GROUP BY r.metric_key
        """,
    )
    abstract fun observeBests(bikeId: Long): Flow<List<MetricBest>>

    @Query(
        """
        SELECT r.metric_key AS metric_key, MIN(r.time_s) AS best_s
        FROM drag_result r JOIN drag_attempt a ON a.id = r.attempt_id
        WHERE a.bike_id = :bikeId AND a.confidence = 'RELIABLE'
        GROUP BY r.metric_key
        """,
    )
    abstract suspend fun bests(bikeId: Long): List<MetricBest>

    /**
     * Best reliable time of each metric of a bike, with its attempt. SQLite takes the bare columns
     * from the row that holds the MIN, so attempt_id and started_at belong to the record itself.
     */
    @Query(
        """
        SELECT r.metric_key AS metric_key, MIN(r.time_s) AS best_s, a.id AS attempt_id, a.started_at AS started_at
        FROM drag_result r JOIN drag_attempt a ON a.id = r.attempt_id
        WHERE a.bike_id = :bikeId AND a.confidence = 'RELIABLE'
        GROUP BY r.metric_key
        """,
    )
    abstract fun observeRecords(bikeId: Long): Flow<List<MetricRecord>>

    @Query(
        """
        SELECT a.bike_id AS bike_id, r.metric_key AS metric_key, MIN(r.time_s) AS best_s
        FROM drag_result r JOIN drag_attempt a ON a.id = r.attempt_id
        WHERE a.confidence = 'RELIABLE'
        GROUP BY a.bike_id, r.metric_key
        """,
    )
    abstract fun observeBestsByBike(): Flow<List<BikeMetricBest>>

    /** Every reliable time of one metric, oldest first (RF41). */
    @Query(
        """
        SELECT a.started_at AS started_at, r.time_s AS time_s, a.id AS attempt_id
        FROM drag_result r JOIN drag_attempt a ON a.id = r.attempt_id
        WHERE a.bike_id = :bikeId AND a.confidence = 'RELIABLE' AND r.metric_key = :metricKey
        ORDER BY a.started_at
        """,
    )
    abstract fun observeHistory(bikeId: Long, metricKey: String): Flow<List<MetricHistoryPoint>>
}
