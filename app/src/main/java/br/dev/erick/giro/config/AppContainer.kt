package br.dev.erick.giro.config

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import br.dev.erick.giro.engine.service.RideAnalysisService
import br.dev.erick.giro.engine.service.RideTitleService
import br.dev.erick.giro.engine.service.SessionSummaryService
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.DragRepository
import br.dev.erick.giro.repository.RideRepository
import br.dev.erick.giro.repository.SampleRepository
import br.dev.erick.giro.repository.SettingsRepository
import br.dev.erick.giro.service.PhotoService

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

    val photos by lazy { PhotoService(context) }
}
