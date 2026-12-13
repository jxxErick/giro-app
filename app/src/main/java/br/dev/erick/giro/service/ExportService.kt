package br.dev.erick.giro.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import br.dev.erick.giro.model.Ride
import br.dev.erick.giro.model.Sample
import java.io.File
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Ride export as GPX (opens in Strava and Google Earth) and CSV of the raw fixes (RF46). */
class ExportService(private val context: Context) {

    fun gpxFile(ride: Ride, samples: List<Sample>): File = write("${fileName(ride)}.gpx", gpx(ride, samples))

    fun csvFile(ride: Ride, samples: List<Sample>): File = write("${fileName(ride)}.csv", csv(samples))

    /** PNG of a share card, ready for the share sheet. */
    fun imageFile(bitmap: Bitmap, name: String): File {
        val file = File(shareDir(context), "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    /** Opens the Android share sheet for a file in the shared cache folder. */
    fun shareIntent(file: File, mime: String, title: String): Intent {
        val uri: Uri = FileProvider.getUriForFile(context, authority(context), file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, title)
    }

    private fun write(name: String, text: String): File {
        val dir = shareDir(context)
        // Old exports are cache: keep only the latest few
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(KEEP)?.forEach { it.delete() }
        return File(dir, name).apply { writeText(text) }
    }

    companion object {
        private const val KEEP = 10
        private val iso = DateTimeFormatter.ISO_INSTANT

        fun authority(context: Context) = "${context.packageName}.files"

        fun shareDir(context: Context): File = File(context.cacheDir, "share").apply { mkdirs() }

        /** "giro-2026-12-13-rol-de-domingo" style: ASCII only, safe in any app. */
        fun fileName(ride: Ride): String {
            val day = Instant.ofEpochMilli(ride.startedAt).toString().take(10)
            val slug = java.text.Normalizer.normalize(ride.title, java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{M}"), "")
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .take(40)
            return listOf("giro", day, slug).filter { it.isNotEmpty() }.joinToString("-")
        }

        /** GPX 1.1, one track segment per recording segment (pauses split the line). */
        fun gpx(ride: Ride, samples: List<Sample>): String = buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<gpx version="1.1" creator="Giro" xmlns="http://www.topografix.com/GPX/1/1">""")
            appendLine("  <metadata><name>${xml(ride.title)}</name><time>${iso.format(Instant.ofEpochMilli(ride.startedAt))}</time></metadata>")
            appendLine("  <trk>")
            appendLine("    <name>${xml(ride.title)}</name>")
            appendLine("    <type>motorcycling</type>")
            samples.groupBy { it.segment }.toSortedMap().values.forEach { segment ->
                appendLine("    <trkseg>")
                segment.forEach { s ->
                    append("      <trkpt lat=\"${num(s.lat, 7)}\" lon=\"${num(s.lon, 7)}\">")
                    s.altitudeM?.let { append("<ele>${num(it, 1)}</ele>") }
                    append("<time>${iso.format(Instant.ofEpochMilli(s.epochMs))}</time>")
                    appendLine("</trkpt>")
                }
                appendLine("    </trkseg>")
            }
            appendLine("  </trk>")
            appendLine("</gpx>")
        }

        /** Every fix as recorded, for spreadsheets and analysis. */
        fun csv(samples: List<Sample>): String = buildString {
            appendLine("time_utc,segment,lat,lon,altitude_m,speed_kmh,horizontal_acc_m,speed_acc_kmh,satellites")
            samples.forEach { s ->
                appendLine(
                    listOf(
                        iso.format(Instant.ofEpochMilli(s.epochMs)),
                        s.segment.toString(),
                        num(s.lat, 7),
                        num(s.lon, 7),
                        s.altitudeM?.let { num(it, 1) }.orEmpty(),
                        s.speedMps?.let { num(it * 3.6, 2) }.orEmpty(),
                        s.horizontalAccM?.let { num(it, 1) }.orEmpty(),
                        s.speedAccMps?.let { num(it * 3.6, 2) }.orEmpty(),
                        s.satellites?.toString().orEmpty(),
                    ).joinToString(","),
                )
            }
        }

        /** Dot decimals whatever the phone language: GPX and CSV readers expect them. */
        private fun num(value: Double, digits: Int) = String.format(Locale.ROOT, "%.${digits}f", value)

        private fun xml(text: String) = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }
}
