package br.dev.erick.giro.config

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import br.dev.erick.giro.model.Bike
import br.dev.erick.giro.model.DragAttempt
import br.dev.erick.giro.model.DragAttemptResult
import br.dev.erick.giro.model.DragPoint
import br.dev.erick.giro.model.DragSession
import br.dev.erick.giro.model.Ride
import br.dev.erick.giro.model.Sample
import br.dev.erick.giro.repository.BikeRepository
import br.dev.erick.giro.repository.DragRepository
import br.dev.erick.giro.repository.RideRepository
import br.dev.erick.giro.repository.SampleRepository

@Database(
    entities = [Bike::class, Ride::class, Sample::class, DragSession::class, DragAttempt::class, DragAttemptResult::class, DragPoint::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bikes(): BikeRepository
    abstract fun rides(): RideRepository
    abstract fun samples(): SampleRepository
    abstract fun drag(): DragRepository

    companion object {
        const val FILE_NAME = "giro.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, FILE_NAME).build()
    }
}
