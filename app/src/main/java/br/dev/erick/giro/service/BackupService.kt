package br.dev.erick.giro.service

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SimpleSQLiteQuery
import br.dev.erick.giro.BuildConfig
import br.dev.erick.giro.config.AppDatabase
import br.dev.erick.giro.exception.BackupException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.system.exitProcess

/**
 * Backup and restore of everything in one zip (RF47): the database, the settings and the bike
 * photos. The rider saves it anywhere through the Android file picker (Drive included).
 */
class BackupService(private val context: Context, private val database: () -> AppDatabase) {

    private val dbFile: File get() = context.getDatabasePath(AppDatabase.FILE_NAME)
    private val settingsFile: File get() = File(context.filesDir, "datastore/$SETTINGS")
    private val photosDir: File get() = File(context.filesDir, PhotoService.DIRECTORY)

    suspend fun export(out: OutputStream) = withContext(Dispatchers.IO) {
        // Move the write-ahead log into the main file so the copy is complete
        database().query(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)")).use { it.moveToFirst() }
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            manifest(DB_VERSION, BuildConfig.VERSION_NAME, System.currentTimeMillis()).store(zip, "Giro backup")
            zip.closeEntry()
            add(zip, DATABASE, dbFile)
            if (settingsFile.exists()) add(zip, SETTINGS, settingsFile)
            photosDir.listFiles()?.filter { it.isFile }?.forEach { add(zip, "${PhotoService.DIRECTORY}/${it.name}", it) }
        }
    }

    /**
     * Checks the zip, then swaps the data. The app must restart afterwards ([restartApp]): Room and
     * the settings store still hold the old files open.
     */
    suspend fun restore(input: InputStream) = withContext(Dispatchers.IO) {
        val staging = File(context.cacheDir, "restore").apply {
            deleteRecursively()
            mkdirs()
        }
        try {
            unzip(input, staging)
            val manifest = File(staging, MANIFEST).takeIf { it.exists() }?.inputStream()?.use { Properties().apply { load(it) } }
                ?: throw BackupException("Este arquivo não é um backup do Giro")
            check(manifest)
            val db = File(staging, DATABASE).takeIf { it.exists() } ?: throw BackupException("O backup não tem o banco de dados")
            prepare(db)

            database().close()
            listOf(dbFile, File(dbFile.path + "-wal"), File(dbFile.path + "-shm")).forEach { it.delete() }
            db.copyTo(dbFile, overwrite = true)
            File(staging, SETTINGS).takeIf { it.exists() }?.copyTo(settingsFile.apply { parentFile?.mkdirs() }, overwrite = true)
            photosDir.deleteRecursively()
            File(staging, PhotoService.DIRECTORY).takeIf { it.isDirectory }?.copyRecursively(photosDir, overwrite = true)
        } finally {
            staging.deleteRecursively()
        }
    }

    /** Opens the app again from scratch so every store reads the restored files. */
    fun restartApp() {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        context.startActivity(Intent.makeRestartActivityTask(launch.component))
        exitProcess(0)
    }

    private fun add(zip: ZipOutputStream, name: String, file: File) {
        zip.putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun unzip(input: InputStream, into: File) {
        var total = 0L
        ZipInputStream(input.buffered()).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                if (entry.isDirectory) return@forEach
                val target = targetOf(entry.name) ?: throw BackupException("O backup tem um arquivo estranho: ${entry.name}")
                val file = File(into, target).apply { parentFile?.mkdirs() }
                file.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) throw BackupException("O backup é grande demais")
                        out.write(buffer, 0, n)
                    }
                }
            }
        }
    }

    /** The restored database must open, be one this app knows, and point the photos to this phone. */
    private fun prepare(db: File) {
        val sql = runCatching { SQLiteDatabase.openDatabase(db.path, null, SQLiteDatabase.OPEN_READWRITE) }
            .getOrElse { throw BackupException("O banco de dados do backup está corrompido") }
        sql.use {
            if (it.version > DB_VERSION) throw BackupException("Este backup é de uma versão mais nova do Giro. Atualize o app antes.")
            it.rawQuery("SELECT photo_path FROM bike WHERE photo_path IS NOT NULL", null).use { c ->
                val paths = buildList { while (c.moveToNext()) add(c.getString(0)) }
                paths.forEach { old ->
                    it.execSQL("UPDATE bike SET photo_path = ? WHERE photo_path = ?", arrayOf(File(photosDir, File(old).name).path, old))
                }
            }
        }
    }

    companion object {
        const val MIME = "application/zip"
        const val FORMAT = 1
        private const val MANIFEST = "manifest.properties"
        private const val DATABASE = "giro.db"
        private const val SETTINGS = "settings.preferences_pb"
        private const val MAX_BYTES = 512L * 1024 * 1024

        /** Database version this build reads; a backup from a newer one is refused. */
        const val DB_VERSION = 1

        fun manifest(dbVersion: Int, appVersion: String, createdAt: Long) = Properties().apply {
            setProperty("format", FORMAT.toString())
            setProperty("db_version", dbVersion.toString())
            setProperty("app_version", appVersion)
            setProperty("created_at", createdAt.toString())
        }

        fun check(manifest: Properties) {
            if (manifest.getProperty("format")?.toIntOrNull() != FORMAT) throw BackupException("Formato de backup desconhecido")
            val db = manifest.getProperty("db_version")?.toIntOrNull() ?: throw BackupException("Backup sem a versão do banco")
            if (db > DB_VERSION) throw BackupException("Este backup é de uma versão mais nova do Giro. Atualize o app antes.")
        }

        /**
         * Where a zip entry may go, or null when it is not one we write. Blocks path tricks such as
         * "../" (zip slip) by accepting only the exact names and flat photo file names.
         */
        fun targetOf(name: String): String? = when {
            name == MANIFEST || name == DATABASE || name == SETTINGS -> name
            name.startsWith("${PhotoService.DIRECTORY}/") -> {
                val file = name.removePrefix("${PhotoService.DIRECTORY}/")
                file.takeIf { it.isNotEmpty() && it.matches(Regex("[A-Za-z0-9._-]+")) && it != "." && it != ".." }
                    ?.let { "${PhotoService.DIRECTORY}/$it" }
            }
            else -> null
        }

        fun fileName(now: Long): String = "giro-backup-${java.time.Instant.ofEpochMilli(now).toString().take(10)}.zip"
    }
}
