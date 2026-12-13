package br.dev.erick.giro.config

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import br.dev.erick.giro.BuildConfig
import br.dev.erick.giro.engine.service.RideAnalysisService
import br.dev.erick.giro.engine.service.RideTitleService
import br.dev.erick.giro.engine.service.SessionSummaryService
import br.dev.erick.giro.model.AppSettings
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.DragRepository
import br.dev.erick.giro.repository.RideRepository
import br.dev.erick.giro.repository.SampleRepository
import br.dev.erick.giro.repository.SettingsRepository
import br.dev.erick.giro.service.BackupService
import br.dev.erick.giro.service.DeviceService
import br.dev.erick.giro.service.ExportService
import br.dev.erick.giro.service.MotionSensorService
import br.dev.erick.giro.service.PhotoService
import br.dev.erick.giro.service.RecordService
import br.dev.erick.giro.service.RecordingSessionService
import br.dev.erick.giro.service.StatsService
import br.dev.erick.giro.service.VoiceService
import br.dev.erick.giro.service.location.GnssLocationService
import br.dev.erick.giro.service.location.LocationService
import br.dev.erick.giro.service.location.ReplayLocationService

private val Context.settingsStore by preferencesDataStore(name = "settings")

/** Manual dependency injection: one instance of each piece for the whole app. */
class AppContainer(val context: Context) {

    val database: AppDatabase by lazy { AppDatabase.build(context) }
    val bikes: BikeRepository get() = database.bikes()
    val rides: RideRepository get() = database.rides()
    val samples: SampleRepository get() = database.samples()
    val drag: DragRepository get() = database.drag()
    val settings: SettingsRepository by lazy { SettingsRepository(context.settingsStore) }

    val rideAnalysis = RideAnalysisService()
    val rideTitles = RideTitleService()
    val sessionSummary = SessionSummaryService()
    val stats = StatsService()
    val records by lazy { RecordService(rides, drag) }
    val export by lazy { ExportService(context) }
    val backup by lazy { BackupService(context) { database } }

    val photos by lazy { PhotoService(context) }
    val gnss by lazy { GnssLocationService(context) }
    val voice by lazy { VoiceService(context) }
    val motion by lazy { MotionSensorService(context) }
    val device by lazy { DeviceService(context) }

    val recording by lazy {
        RecordingSessionService(bikes, rides, samples, drag, settings, rideAnalysis, rideTitles, voice, motion, ::locationFor)
    }

    fun replayFiles(): List<String> = ReplayLocationService.available(context)

    /** The real GNSS, or a replayed file in debug builds when one is chosen in the settings (RNF09). */
    fun locationFor(settings: AppSettings): LocationService {
        val replay = settings.replayFile
        return if (BuildConfig.DEBUG && replay != null) {
            ReplayLocationService(context, replay, settings.replaySpeedUp.toDouble())
        } else {
            gnss
        }
    }
}
