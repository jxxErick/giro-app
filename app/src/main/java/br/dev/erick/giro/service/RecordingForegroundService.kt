package br.dev.erick.giro.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import br.dev.erick.giro.GiroApp
import br.dev.erick.giro.MainActivity
import br.dev.erick.giro.R
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.config.NotificationChannels
import br.dev.erick.giro.dto.RecordingMode
import br.dev.erick.giro.dto.RecordingState
import br.dev.erick.giro.engine.model.DragPhase
import br.dev.erick.giro.engine.model.mpsToKmh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the process alive while recording with the screen off (RF08). The recording itself lives
 * in [RecordingSessionService]; this service only holds the notification and restarts the open
 * ride when Android brings it back (START_STICKY, RF09).
 */
class RecordingForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcher: Job? = null
    private val session get() = (application as GiroApp).container.recording

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!enterForeground(notification(session.state.value))) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent == null) {
            // Restarted by the system after the process died: continue the open ride
            scope.launch {
                val resumed = runCatching { session.resumeOpenRide() }.getOrDefault(false)
                if (!resumed) stopSelf()
            }
        }
        watch()
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun enterForeground(notification: Notification): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        true
    } catch (e: SecurityException) {
        // Permission revoked, or the system refused a location service from the background
        Log.w(TAG, "Cannot start the recording service", e)
        false
    } catch (e: IllegalStateException) {
        Log.w(TAG, "Cannot start the recording service", e)
        false
    }

    private fun watch() {
        if (watcher != null) return
        val manager = getSystemService(NotificationManager::class.java)
        watcher = scope.launch {
            var wasActive = session.state.value.active
            session.state
                .map { NotificationContent.of(it) }
                .distinctUntilChanged()
                .conflate()
                .collectLatest { content ->
                    if (content == null) {
                        if (wasActive) stopForegroundAndSelf()
                        return@collectLatest
                    }
                    wasActive = true
                    manager.notify(NOTIFICATION_ID, build(content))
                }
        }
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification(state: RecordingState): Notification =
        build(NotificationContent.of(state) ?: NotificationContent("Giro", "Preparando o GPS…"))

    private fun build(content: NotificationContent): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(MainActivity.EXTRA_OPEN_LIVE, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, NotificationChannels.RECORDING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(content.title)
            .setContentText(content.text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /** Only the text, rounded, so the notification is not rebuilt on every fix. */
    private data class NotificationContent(val title: String, val text: String) {
        companion object {
            fun of(state: RecordingState): NotificationContent? {
                if (!state.active) return null
                return when (state.mode) {
                    RecordingMode.RIDE -> NotificationContent(
                        title = if (state.paused) "Rolê pausado" else "Gravando rolê · ${state.bikeName}",
                        text = "${Format.kmWithUnit(state.stats.distanceM)} · ${Format.clock(state.elapsedMs / 10_000 * 10_000)} · " +
                            "máx ${Format.speedWithUnit(state.stats.maxSpeedMps.mpsToKmh())}",
                    )
                    RecordingMode.DRAG -> NotificationContent(
                        title = "Modo arrancada · ${state.bikeName}",
                        text = when (state.drag.phase) {
                            DragPhase.ARMED -> "Pronto: pode acelerar"
                            DragPhase.RUNNING -> "Medindo…"
                            else -> "Pare a moto para armar · ${Format.count(state.attempts, "tentativa", "tentativas")}"
                        },
                    )
                }
            }
        }
    }

    companion object {
        private const val TAG = "GiroRecording"
        private const val NOTIFICATION_ID = 1

        /** Call from the foreground UI right after the session started (Android 12+ rules). */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, RecordingForegroundService::class.java).setAction("start"))
        }
    }
}
