package br.dev.erick.giro.service

import android.os.SystemClock
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.GpsQuality
import br.dev.erick.giro.dto.RecordingMode
import br.dev.erick.giro.dto.RecordingState
import br.dev.erick.giro.dto.SavedAttempt
import br.dev.erick.giro.engine.model.Confidence
import br.dev.erick.giro.engine.model.DragRun
import br.dev.erick.giro.engine.model.GpsSample
import br.dev.erick.giro.engine.model.mpsToKmh
import br.dev.erick.giro.engine.service.DragDetectorService
import br.dev.erick.giro.engine.service.LiveRideService
import br.dev.erick.giro.engine.service.RideAnalysisService
import br.dev.erick.giro.engine.service.RideTitleService
import br.dev.erick.giro.model.AppSettings
import br.dev.erick.giro.model.DragAttempt
import br.dev.erick.giro.model.DragAttemptResult
import br.dev.erick.giro.model.DragPoint
import br.dev.erick.giro.model.DragSession
import br.dev.erick.giro.model.Ride
import br.dev.erick.giro.model.RideStatus
import br.dev.erick.giro.model.Sample
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.DragRepository
import br.dev.erick.giro.repository.RideRepository
import br.dev.erick.giro.repository.SampleRepository
import br.dev.erick.giro.repository.SettingsRepository
import br.dev.erick.giro.service.location.LocationService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * One recording at a time, ride or drag (docs/02-design.md §5): reads the fixes, keeps the live
 * numbers, writes the samples every few seconds and speaks the updates. Every change of state
 * runs on one serial dispatcher, so the engine services need no locks.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RecordingSessionService(
    private val bikes: BikeRepository,
    private val rides: RideRepository,
    private val samples: SampleRepository,
    private val drag: DragRepository,
    private val settings: SettingsRepository,
    private val analysis: RideAnalysisService,
    private val titles: RideTitleService,
    private val voice: VoiceService,
    private val motion: MotionSensorService,
    private val locationFor: (AppSettings) -> LocationService,
) {
    private val serial = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + serial)
    private val lock = Mutex()

    private val _state = MutableStateFlow(RecordingState.IDLE)
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    private var jobs = emptyList<Job>()
    private var config = AppSettings()

    // Ride
    private var live = LiveRideService()
    private val buffer = mutableListOf<Sample>()
    private var lastFlushS = 0.0
    private var segment = 0
    private var nextVoiceKm = 0
    private var activeSinceMs: Long? = null
    private var accumulatedMs = 0L

    // Drag
    private var detector = DragDetectorService()
    private var savedRun: DragRun? = null
    private var bests = mutableMapOf<String, Double>()

    // GPS badge
    private var lastFix: GpsSample? = null
    private var lastFixAtMs = 0L

    val isActive: Boolean get() = _state.value.active

    /** Starts a ride on [bikeId] (RF07). Returns the new ride id. */
    suspend fun startRide(bikeId: Long): Long = locked {
        check(!_state.value.active) { "Já existe uma gravação em andamento" }
        config = settings.current()
        val bike = requireNotNull(bikes.find(bikeId)) { "Moto não encontrada" }
        val now = System.currentTimeMillis()
        val id = rides.insert(Ride(bikeId = bikeId, startedAt = now, title = titles.title(now, ZoneId.systemDefault())))
        resetRide()
        begin(RecordingState(active = true, mode = RecordingMode.RIDE, bikeId = bikeId, bikeName = bike.displayName, rideId = id, startedAt = now))
        id
    }

    /**
     * Continues a ride that was left open when the process died (RF09): the totals are rebuilt from
     * the stored samples and a new segment starts, so the gap is not counted as distance.
     */
    suspend fun resumeOpenRide(): Boolean = locked {
        if (_state.value.active) return@locked true
        config = settings.current()
        val ride = rides.findOpen().lastOrNull() ?: return@locked false
        val bike = bikes.find(ride.bikeId) ?: return@locked false
        val stored = samples.forRide(ride.id).map { it.toGps() }
        resetRide()
        live.restore(stored)
        segment = samples.lastSegment(ride.id) + 1
        nextVoiceKm = (live.stats().distanceM / 1000).toInt() / voiceStep() * voiceStep() + voiceStep()
        accumulatedMs = stored.lastOrNull()?.let { it.epochMs - ride.startedAt }?.coerceAtLeast(0) ?: 0
        rides.update(ride.copy(status = RideStatus.RECORDING, recovered = true))
        begin(
            RecordingState(
                active = true,
                mode = RecordingMode.RIDE,
                bikeId = bike.id,
                bikeName = bike.displayName,
                rideId = ride.id,
                startedAt = ride.startedAt,
                stats = live.stats(),
            ),
        )
        true
    }

    /** Closes the rides left open without continuing them. Returns the last one kept, if any. */
    suspend fun finishOpenRides(): Long? = locked {
        var kept: Long? = null
        rides.findOpen().filter { it.id != _state.value.rideId }.forEach { ride -> if (finalize(ride.id)) kept = ride.id }
        kept
    }

    /** Manual pause (RF11): fixes are ignored and the next one starts a new segment. */
    suspend fun pause() = locked {
        val current = _state.value
        if (!current.active || current.paused || current.mode != RecordingMode.RIDE) return@locked
        flush()
        activeSinceMs?.let { accumulatedMs += SystemClock.elapsedRealtime() - it }
        activeSinceMs = null
        current.rideId?.let { id -> rides.find(id)?.let { rides.update(it.copy(status = RideStatus.PAUSED)) } }
        _state.update { it.copy(paused = true, elapsedMs = accumulatedMs) }
    }

    suspend fun resume() = locked {
        val current = _state.value
        if (!current.active || !current.paused) return@locked
        segment++
        activeSinceMs = SystemClock.elapsedRealtime()
        current.rideId?.let { id -> rides.find(id)?.let { rides.update(it.copy(status = RideStatus.RECORDING)) } }
        _state.update { it.copy(paused = false) }
    }

    /** Ends the ride and stores its final numbers. Returns the ride id, or null when it was empty and got deleted. */
    suspend fun stopRide(): Long? = locked {
        val current = _state.value
        if (!current.active || current.mode != RecordingMode.RIDE) return@locked null
        end()
        flush()
        val id = current.rideId ?: return@locked null
        _state.value = RecordingState.IDLE
        id.takeIf { finalize(it) }
    }

    /** Starts the drag mode (RF29): no samples are kept, only the attempts. */
    suspend fun startDrag(bikeId: Long): Long = locked {
        check(!_state.value.active) { "Já existe uma gravação em andamento" }
        val bike = requireNotNull(bikes.find(bikeId)) { "Moto não encontrada" }
        config = settings.current()
        val now = System.currentTimeMillis()
        val sessionId = drag.insertSession(DragSession(bikeId = bikeId, startedAt = now, rollout = config.rollout))
        detector = DragDetectorService(config.dragMetrics, config.rolloutM, config.confidenceLimits)
        savedRun = null
        accumulatedMs = 0
        bests = drag.bests(bikeId).associate { it.metricKey to it.bestS }.toMutableMap()
        begin(RecordingState(active = true, mode = RecordingMode.DRAG, bikeId = bikeId, bikeName = bike.displayName, dragSessionId = sessionId, startedAt = now))
        sessionId
    }

    /** Ends the drag session. Returns its id, or null when no attempt was saved and it got deleted. */
    suspend fun stopDrag(): Long? = locked {
        val current = _state.value
        if (!current.active || current.mode != RecordingMode.DRAG) return@locked null
        end()
        _state.value = RecordingState.IDLE
        val id = current.dragSessionId ?: return@locked null
        if (current.attempts == 0) {
            drag.deleteSession(id)
            null
        } else {
            drag.endSession(id, System.currentTimeMillis())
            id
        }
    }

    /** Stops whatever is running, used when the foreground service is killed. */
    suspend fun stopAll() {
        when (_state.value.mode) {
            RecordingMode.RIDE -> stopRide()
            RecordingMode.DRAG -> stopDrag()
        }
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    private suspend fun begin(initial: RecordingState) {
        config = settings.current()
        val source = locationFor(config)
        lastFix = null
        activeSinceMs = SystemClock.elapsedRealtime()
        _state.value = initial.copy(replay = !source.isRealDevice, elapsedMs = accumulatedMs)

        val fixes = scope.launch {
            source.fixes()
                .catch { e -> _state.update { it.copy(error = e.message ?: "O GPS parou de responder") } }
                .collect { fix -> lock.withLock { onFix(fix) } }
        }
        val ticker = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                tick()
            }
        }
        jobs = listOfNotNull(
            fixes,
            ticker,
            if (initial.mode == RecordingMode.DRAG && source.isRealDevice) {
                scope.launch { motion.accel().collect { detector.onAccel(it) } }
            } else {
                null
            },
        )
    }

    private fun end() {
        jobs.forEach { it.cancel() }
        jobs = emptyList()
        activeSinceMs = null
    }

    private fun resetRide() {
        live = LiveRideService()
        buffer.clear()
        segment = 0
        accumulatedMs = 0
        lastFlushS = 0.0
        nextVoiceKm = voiceStep()
    }

    private suspend fun onFix(fix: GpsSample) {
        val current = _state.value
        if (!current.active) return
        lastFix = fix
        lastFixAtMs = SystemClock.elapsedRealtime()
        when (current.mode) {
            RecordingMode.RIDE -> if (!current.paused) onRideFix(fix.copy(segment = segment))
            RecordingMode.DRAG -> onDragFix(fix)
        }
        _state.update { it.copy(gps = quality()) }
    }

    private suspend fun onRideFix(fix: GpsSample) {
        val rideId = _state.value.rideId ?: return
        live.onSample(fix)
        buffer += Sample.of(rideId, fix)
        if (fix.timeS - lastFlushS >= FLUSH_EVERY_S) {
            flush()
            lastFlushS = fix.timeS
        }
        val stats = live.stats()
        _state.update { it.copy(stats = stats) }

        val km = stats.distanceM / 1000
        if (config.voiceEnabled && km >= nextVoiceKm) {
            voice.speak(VoiceService.distanceUpdate(nextVoiceKm, stats.avgMovingSpeedMps.mpsToKmh(), (stats.movingTimeS * 1000).toLong()))
        }
        while (km >= nextVoiceKm) nextVoiceKm += voiceStep()
    }

    private suspend fun onDragFix(fix: GpsSample) {
        val live = detector.onSample(fix)
        _state.update { it.copy(drag = live) }
        val run = live.lastRun
        if (run == null || run === savedRun) return
        savedRun = run
        val saved = saveAttempt(run)
        _state.update { it.copy(lastAttempt = saved, attempts = it.attempts + 1) }
    }

    private suspend fun saveAttempt(run: DragRun): SavedAttempt {
        val current = _state.value
        val attempt = DragAttempt(
            sessionId = requireNotNull(current.dragSessionId),
            bikeId = current.bikeId,
            startedAt = run.startedAtEpochMs,
            confidence = run.confidence.confidence,
            issues = DragAttempt.encodeIssues(run.confidence.issues),
            slopePct = run.slopePct,
            launchSource = run.launch.source,
            maxAccelG = run.maxAccelG,
            peakSpeedKmh = run.peakSpeedKmh,
        )
        val results = run.results.map { DragAttemptResult(attemptId = 0, metricKey = it.metric.key, timeS = it.timeS, endSpeedKmh = it.endSpeedKmh, distanceM = it.distanceM) }
        val points = run.curve.map { DragPoint(attemptId = 0, timeS = it.timeS, speedKmh = it.speedKmh) }
        val id = drag.saveAttempt(attempt, results, points)

        val previous = bests.toMap()
        // Records only count for reliable runs (RF33)
        val records = if (run.confidence.confidence == Confidence.RELIABLE) {
            run.results.filter { r -> bests[r.metric.key]?.let { r.timeS < it } ?: true }.map { it.metric.key }.toSet()
        } else {
            emptySet()
        }
        run.results.filter { it.metric.key in records }.forEach { bests[it.metric.key] = it.timeS }

        if (config.voiceEnabled) {
            // Speak the headline metric: the first configured one that was measured
            val headline = config.dragMetrics.firstNotNullOfOrNull { m -> run.results.firstOrNull { it.metric == m } }
            if (headline != null) {
                voice.speak(VoiceService.dragResult(Format.metricSpoken(headline.metric), headline.timeS, records.isNotEmpty()))
            }
        }
        return SavedAttempt(id, records, previous)
    }

    private suspend fun flush() {
        if (buffer.isEmpty()) return
        val batch = buffer.toList()
        buffer.clear()
        samples.insertAll(batch)
    }

    private suspend fun tick() {
        lock.withLock {
            val current = _state.value
            if (!current.active) return@withLock
            val running = activeSinceMs?.let { SystemClock.elapsedRealtime() - it } ?: 0
            _state.update { it.copy(elapsedMs = accumulatedMs + running, gps = quality()) }
        }
    }

    private fun quality(): GpsQuality {
        val fix = lastFix ?: return GpsQuality()
        return GpsQuality(
            hasFix = true,
            horizontalAccM = fix.horizontalAccM,
            speedAccMps = fix.speedAccMps,
            satellites = fix.satellites,
            fixAgeMs = SystemClock.elapsedRealtime() - lastFixAtMs,
        )
    }

    /** Stores the final numbers, or deletes a ride with fewer than two fixes. */
    private suspend fun finalize(rideId: Long): Boolean {
        val ride = rides.find(rideId) ?: return false
        val gps = samples.forRide(rideId).map { it.toGps() }
        if (gps.size < 2) {
            rides.delete(ride.id)
            return false
        }
        val stats = analysis.analyze(gps)
        rides.update(ride.withStats(stats).copy(status = RideStatus.FINISHED, endedAt = gps.last().epochMs))
        return true
    }

    private fun voiceStep(): Int = config.voiceEveryKm.coerceAtLeast(1)

    private suspend fun <T> locked(block: suspend () -> T): T = withContext(serial) { lock.withLock { block() } }

    private companion object {
        const val FLUSH_EVERY_S = 3.0
        const val TICK_MS = 1_000L
    }
}
