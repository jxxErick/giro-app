package br.dev.erick.giro.engine.model

/** What a drag run measures. [key] is stable: it is stored in the database and in the settings. */
sealed interface DragMetric {
    val key: String

    /** Time from [fromKmh] to [toKmh]; 0 means from the launch. */
    data class SpeedRange(val fromKmh: Int, val toKmh: Int) : DragMetric {
        init {
            require(fromKmh in 0 until toKmh) { "Invalid speed range $fromKmh-$toKmh" }
        }

        override val key get() = "speed:$fromKmh-$toKmh"
    }

    /** Time from the launch to [meters], with the speed at the line. */
    data class Distance(val meters: Int) : DragMetric {
        init {
            require(meters > 0) { "Invalid distance $meters" }
        }

        override val key get() = "dist:$meters"
    }

    /** Time and distance from [fromKmh] down to a full stop. */
    data class Braking(val fromKmh: Int) : DragMetric {
        init {
            require(fromKmh > 0) { "Invalid braking speed $fromKmh" }
        }

        override val key get() = "brake:$fromKmh-0"
    }

    companion object {
        val DEFAULTS: List<DragMetric> = listOf(
            SpeedRange(0, 60),
            SpeedRange(0, 100),
            SpeedRange(60, 100),
            Distance(201),
            Distance(402),
            Braking(100),
        )

        private val speedKey = Regex("""speed:(\d+)-(\d+)""")
        private val distanceKey = Regex("""dist:(\d+)""")
        private val brakingKey = Regex("""brake:(\d+)-0""")

        fun parse(key: String): DragMetric? = runCatching {
            speedKey.matchEntire(key)?.let { m ->
                return@runCatching SpeedRange(m.groupValues[1].toInt(), m.groupValues[2].toInt())
            }
            distanceKey.matchEntire(key)?.let { m -> return@runCatching Distance(m.groupValues[1].toInt()) }
            brakingKey.matchEntire(key)?.let { m -> return@runCatching Braking(m.groupValues[1].toInt()) }
            null
        }.getOrNull()
    }
}

/**
 * One measured metric. [timeS] is the elapsed time; [endSpeedKmh] is set for distances and
 * [distanceM] for braking.
 */
data class DragResult(
    val metric: DragMetric,
    val timeS: Double,
    val endSpeedKmh: Double? = null,
    val distanceM: Double? = null,
)
