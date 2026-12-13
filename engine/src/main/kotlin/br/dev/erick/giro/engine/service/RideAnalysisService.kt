package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.GpsSample
import br.dev.erick.giro.engine.model.LatLon
import br.dev.erick.giro.engine.model.ProfilePoint
import br.dev.erick.giro.engine.model.RideStats
import br.dev.erick.giro.engine.model.RouteSegment
import br.dev.erick.giro.engine.model.STANDARD_GRAVITY
import br.dev.erick.giro.engine.model.SpeedBand
import br.dev.erick.giro.engine.model.Split
import br.dev.erick.giro.engine.model.kmhToMps
import br.dev.erick.giro.engine.model.mpsToKmh
import kotlin.math.abs

/** Final numbers of a ride, recomputed from every stored fix (docs/02-design.md §6.2). */
class RideAnalysisService(
    private val filter: SampleFilterService = SampleFilterService(),
    private val minDistanceSpeedMps: Double = 0.5,
    private val movingSpeedMps: Double = 3.0.kmhToMps(),
    private val maxMovingGapS: Double = 10.0,
    private val gapS: Double = 5.0,
    private val elevationHysteresisM: Double = 3.0,
    private val maxSpeedAccMps: Double = 1.5,
    private val maxHorizontalAccM: Double = 25.0,
    private val spikeMps: Double = 8.0.kmhToMps(),
    private val trustedSpeedAccMps: Double = 0.5,
    private val maxNeighborG: Double = 1.5,
    private val gWindowMaxGapS: Double = 2.0,
    private val maxPlausibleG: Double = 2.0,
) {

    fun analyze(raw: List<GpsSample>): RideStats {
        val s = filter.filter(raw)
        if (s.isEmpty()) return RideStats.EMPTY
        val v = speeds(s)

        var distance = 0.0
        var moving = 0.0
        var pairs = 0
        var pairTime = 0.0
        var gaps = 0
        val cumulative = DoubleArray(s.size)
        for (i in 1 until s.size) {
            val dt = s[i].timeS - s[i - 1].timeS
            val sameSegment = s[i].segment == s[i - 1].segment
            val avgSpeed = (v[i] + v[i - 1]) / 2
            if (sameSegment) {
                pairs++
                pairTime += dt
                if (avgSpeed > minDistanceSpeedMps) distance += GeoService.distanceM(s[i - 1], s[i])
                if (dt <= maxMovingGapS && avgSpeed >= movingSpeedMps) moving += dt
                if (dt > gapS) gaps++
            }
            cumulative[i] = distance
        }

        val totalTime = s.last().timeS - s.first().timeS
        val altitudes = s.mapNotNull { it.altitudeM }
        val maxIndex = reliableMaxIndex(s, v)
        val (maxAccel, maxBrake) = gExtremes(s)

        return RideStats(
            distanceM = distance,
            totalTimeS = totalTime,
            movingTimeS = moving,
            avgSpeedMps = if (totalTime > 0) distance / totalTime else 0.0,
            avgMovingSpeedMps = if (moving > 0) distance / moving else 0.0,
            maxSpeedMps = maxIndex?.let { v[it] } ?: 0.0,
            maxSpeedPoint = maxIndex?.let { LatLon(s[it].lat, s[it].lon) },
            minAltitudeM = altitudes.minOrNull(),
            maxAltitudeM = altitudes.maxOrNull(),
            elevationGainM = elevationGain(altitudes),
            maxAccelG = maxAccel,
            maxBrakeG = maxBrake,
            sampleRateHz = if (pairTime > 0) pairs / pairTime else 0.0,
            gapCount = gaps,
            splits = splits(s, cumulative),
        )
    }

    /** Route split into colored stretches; a band change shares its point so the line stays continuous. */
    fun route(raw: List<GpsSample>): List<RouteSegment> {
        val s = filter.filter(raw)
        val v = speeds(s)
        val result = mutableListOf<RouteSegment>()
        var points = mutableListOf<LatLon>()
        var band: SpeedBand? = null
        for (i in s.indices) {
            val point = LatLon(s[i].lat, s[i].lon)
            val pointBand = SpeedBand.of(v[i].mpsToKmh())
            val newSegment = i > 0 && s[i].segment != s[i - 1].segment
            if (band == null || newSegment) {
                if (band != null && points.size >= 2) result += RouteSegment(band, points)
                points = mutableListOf(point)
                band = pointBand
            } else if (pointBand != band) {
                points += point
                if (points.size >= 2) result += RouteSegment(band, points)
                points = mutableListOf(point)
                band = pointBand
            } else {
                points += point
            }
        }
        if (band != null && points.size >= 2) result += RouteSegment(band, points)
        return result
    }

    /** Filtered fixes with time and distance from the start, for the charts. */
    fun profile(raw: List<GpsSample>): List<ProfilePoint> {
        val s = filter.filter(raw)
        if (s.isEmpty()) return emptyList()
        val v = speeds(s)
        var distance = 0.0
        return s.mapIndexed { i, sample ->
            if (i > 0 && sample.segment == s[i - 1].segment && (v[i] + v[i - 1]) / 2 > minDistanceSpeedMps) {
                distance += GeoService.distanceM(s[i - 1], sample)
            }
            ProfilePoint(
                timeS = sample.timeS - s.first().timeS,
                distanceM = distance,
                speedKmh = v[i].mpsToKmh(),
                altitudeM = sample.altitudeM,
                position = LatLon(sample.lat, sample.lon),
            )
        }
    }

    private fun speeds(s: List<GpsSample>) = DoubleArray(s.size) { i ->
        val previous = if (i > 0 && s[i].segment == s[i - 1].segment) s[i - 1] else null
        GeoService.speedMps(previous, s[i])
    }

    /**
     * Highest speed that survives the spike checks: good accuracy, physically possible change to
     * the neighbors, and not a lone point standing above two agreeing neighbors.
     */
    private fun reliableMaxIndex(s: List<GpsSample>, v: DoubleArray): Int? {
        var best: Int? = null
        for (i in s.indices) {
            if (!isReliable(s, v, i)) continue
            if (best == null || v[i] > v[best]) best = i
        }
        return best
    }

    private fun isReliable(s: List<GpsSample>, v: DoubleArray, i: Int): Boolean {
        val sample = s[i]
        if ((sample.speedAccMps ?: 0.0) > maxSpeedAccMps) return false
        if ((sample.horizontalAccM ?: 0.0) > maxHorizontalAccM) return false
        val previous = neighbor(s, i, -1)
        val next = neighbor(s, i, +1)
        for (n in listOfNotNull(previous, next)) {
            val g = abs(v[i] - v[n]) / abs(s[i].timeS - s[n].timeS) / STANDARD_GRAVITY
            if (g > maxNeighborG) return false
        }
        if (previous != null && next != null) {
            val standsOut = v[i] - v[previous] > spikeMps && v[i] - v[next] > spikeMps
            val neighborsAgree = abs(v[previous] - v[next]) <= spikeMps
            val trusted = (sample.speedAccMps ?: Double.MAX_VALUE) <= trustedSpeedAccMps
            if (standsOut && neighborsAgree && !trusted) return false
        }
        return true
    }

    private fun neighbor(s: List<GpsSample>, i: Int, step: Int): Int? {
        val n = i + step
        if (n !in s.indices || s[n].segment != s[i].segment) return null
        return n.takeIf { abs(s[n].timeS - s[i].timeS) <= 3.0 }
    }

    /** Max acceleration and max braking in G, from the Doppler speed over two intervals. */
    private fun gExtremes(s: List<GpsSample>): Pair<Double, Double> {
        var accel = 0.0
        var brake = 0.0
        for (i in 2 until s.size) {
            val a = s[i - 2]
            val b = s[i - 1]
            val c = s[i]
            if (a.segment != c.segment || b.segment != c.segment) continue
            if (b.timeS - a.timeS > gWindowMaxGapS || c.timeS - b.timeS > gWindowMaxGapS) continue
            val va = a.speedMps ?: continue
            val vc = c.speedMps ?: continue
            val g = (vc - va) / (c.timeS - a.timeS) / STANDARD_GRAVITY
            if (abs(g) > maxPlausibleG) continue
            if (g > accel) accel = g
            if (-g > brake) brake = -g
        }
        return accel to brake
    }

    private fun elevationGain(altitudes: List<Double>): Double {
        if (altitudes.isEmpty()) return 0.0
        var gain = 0.0
        var base = altitudes.first()
        for (alt in altitudes) {
            if (alt - base >= elevationHysteresisM) {
                gain += alt - base
                base = alt
            } else if (base - alt >= elevationHysteresisM) {
                base = alt
            }
        }
        return gain
    }

    private fun splits(s: List<GpsSample>, cumulative: DoubleArray): List<Split> {
        val result = mutableListOf<Split>()
        var lastCross = s.first().timeS
        var nextKm = 1
        for (i in 1 until s.size) {
            while (cumulative[i] >= nextKm * 1000.0 && cumulative[i] > cumulative[i - 1]) {
                val fraction = (nextKm * 1000.0 - cumulative[i - 1]) / (cumulative[i] - cumulative[i - 1])
                val cross = s[i - 1].timeS + fraction * (s[i].timeS - s[i - 1].timeS)
                val time = cross - lastCross
                result += Split(nextKm, time, if (time > 0) 1000.0 / time else 0.0)
                lastCross = cross
                nextKm++
            }
        }
        return result
    }
}
