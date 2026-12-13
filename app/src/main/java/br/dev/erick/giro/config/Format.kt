package br.dev.erick.giro.config

import br.dev.erick.giro.engine.model.DragMetric
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Number and date formats in pt-BR (decimal comma). */
object Format {
    val locale: Locale = Locale.forLanguageTag("pt-BR")
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val dateTime = DateTimeFormatter.ofPattern("EEE, d 'de' MMM 'de' yyyy · HH:mm", locale)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", locale)
    private val date = DateTimeFormatter.ofPattern("dd/MM/yyyy", locale)
    private val time = DateTimeFormatter.ofPattern("HH:mm", locale)

    fun decimal(value: Double, digits: Int = 1): String = String.format(locale, "%,.${digits}f", value)

    /** Without thousands separator, for text fields the rider edits. */
    fun plain(value: Double, digits: Int = 0): String = String.format(locale, "%.${digits}f", value)

    fun km(meters: Double): String = decimal(meters / 1000, if (meters < 100_000) 1 else 0)

    fun kmWithUnit(meters: Double): String = "${km(meters)} km"

    fun speed(kmh: Double): String = decimal(kmh, 0)

    fun speedWithUnit(kmh: Double): String = "${speed(kmh)} km/h"

    /** Drag times: always two decimals ("4,27 s"). */
    fun seconds(value: Double): String = "${decimal(value, 2)} s"

    /** Difference against the record: "+0,32 s" or "−0,10 s". */
    fun delta(seconds: Double): String = (if (seconds >= 0) "+" else "−") + decimal(abs(seconds), 2) + " s"

    fun g(value: Double): String = "${decimal(value, 2)} G"

    fun meters(value: Double): String = "${decimal(value, 0)} m"

    /** Clock style for the live screen: 1:02:03 or 02:03. */
    fun clock(totalMs: Long): String {
        val s = (totalMs / 1000).coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(locale, "%d:%02d:%02d", h, m, sec) else String.format(locale, "%02d:%02d", m, sec)
    }

    /** Compact duration for summaries: "1 h 05 min" or "12 min". */
    fun duration(totalMs: Long): String {
        val minutes = (totalMs / 60_000.0).roundToLong()
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) String.format(locale, "%d h %02d min", h, m) else "$m min"
    }

    fun dateTime(epochMs: Long): String = dateTime.format(Instant.ofEpochMilli(epochMs).atZone(zone))
        .replaceFirstChar { it.titlecase(locale) }

    fun dayMonth(epochMs: Long): String = dayMonth.format(Instant.ofEpochMilli(epochMs).atZone(zone))

    fun date(epochMs: Long): String = date.format(Instant.ofEpochMilli(epochMs).atZone(zone))

    /** Wall clock time: "18:42". */
    fun time(epochMs: Long): String = time.format(Instant.ofEpochMilli(epochMs).atZone(zone))

    /** Short label for lists and charts: "0–100 km/h", "402 m", "100–0 km/h". */
    fun metric(metric: DragMetric): String = when (metric) {
        is DragMetric.SpeedRange -> "${metric.fromKmh}–${metric.toKmh} km/h"
        is DragMetric.Distance -> "${metric.meters} m"
        is DragMetric.Braking -> "${metric.fromKmh}–0 km/h"
    }

    /** What the voice says: "0 a 100", "402 metros", "Frenagem de 100 a 0". */
    fun metricSpoken(metric: DragMetric): String = when (metric) {
        is DragMetric.SpeedRange -> "${metric.fromKmh} a ${metric.toKmh}"
        is DragMetric.Distance -> "${metric.meters} metros"
        is DragMetric.Braking -> "Frenagem de ${metric.fromKmh} a 0"
    }

    /** "1 rolê", "3 rolês". */
    fun count(n: Int, singular: String, plural: String): String = "$n ${if (n == 1) singular else plural}"

    /** Parses what the rider typed, accepting a comma or a dot. */
    fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()
}
