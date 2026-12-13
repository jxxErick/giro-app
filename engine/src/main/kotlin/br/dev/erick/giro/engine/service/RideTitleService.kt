package br.dev.erick.giro.engine.service

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/** Default ride title such as "Rolê de domingo à tarde" (RF22). */
class RideTitleService {

    fun title(epochMs: Long, zone: ZoneId): String {
        val time = Instant.ofEpochMilli(epochMs).atZone(zone)
        val day = when (time.dayOfWeek) {
            DayOfWeek.MONDAY -> "segunda"
            DayOfWeek.TUESDAY -> "terça"
            DayOfWeek.WEDNESDAY -> "quarta"
            DayOfWeek.THURSDAY -> "quinta"
            DayOfWeek.FRIDAY -> "sexta"
            DayOfWeek.SATURDAY -> "sábado"
            DayOfWeek.SUNDAY -> "domingo"
        }
        val period = when (time.hour) {
            in 0..4 -> "de madrugada"
            in 5..11 -> "de manhã"
            in 12..17 -> "à tarde"
            else -> "à noite"
        }
        return "Rolê de $day $period"
    }
}
