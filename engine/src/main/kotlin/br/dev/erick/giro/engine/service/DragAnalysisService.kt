package br.dev.erick.giro.engine.service

import br.dev.erick.giro.engine.model.AccelSample
import br.dev.erick.giro.engine.model.ConfidenceLimits
import br.dev.erick.giro.engine.model.CurvePoint
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.engine.model.DragResult
import br.dev.erick.giro.engine.model.DragRun
import br.dev.erick.giro.engine.model.GpsSample
import br.dev.erick.giro.engine.model.STANDARD_GRAVITY
import br.dev.erick.giro.engine.model.kmhToMps
import br.dev.erick.giro.engine.model.mpsToKmh
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sqrt

/** Measures one drag attempt from its fixes (RF26–RF30, docs/02-design.md §6.3). */
class DragAnalysisService(
    private val launchService: LaunchService = LaunchService(),
    private val confidenceService: ConfidenceService = ConfidenceService(),
    private val stationaryMps: Double = 1.0.kmhToMps(),
    private val stopMps: Double = 1.0.kmhToMps(),
    private val startMps: Double = 3.0.kmhToMps(),
) {

    /**
     * [samples] must start with the bike stopped. Returns null when there is no launch in them.
     * Metrics the run did not reach are left out of the results.
     */
    fun analyze(
        samples: List<GpsSample>,
        accel: List<AccelSample>,
        metrics: List<DragMetric>,
        rolloutM: Double = 0.0,
        limits: ConfidenceLimits = ConfidenceLimits(),
    ): DragRun? {
        val fixes = samples.filter { it.speedMps != null }
        val stopIndex = lastStopBeforeMove(fixes) ?: return null
        val launch = launchService.estimate(fixes, stopIndex, accel) ?: return null
        val start = launch.timeS + launchService.rolloutTimeS(rolloutM, launch.initialAccelMps2)

        val after = fixes.drop(stopIndex + 1).filter { it.timeS > launch.timeS }
        val t = DoubleArray(after.size + 1)
        val v = DoubleArray(after.size + 1)
        t[0] = launch.timeS
        after.forEachIndexed { i, fix ->
            t[i + 1] = fix.timeS
            v[i + 1] = fix.speedMps!!
        }
        val d = DoubleArray(t.size)
        for (i in 1 until t.size) d[i] = d[i - 1] + (v[i - 1] + v[i]) / 2 * (t[i] - t[i - 1])
        val timeline = Timeline(t, v, d)

        val peak = v.indices.maxBy { v[it] }
        val results = metrics.mapNotNull { metric ->
            when (metric) {
                is DragMetric.SpeedRange -> speedRange(timeline, metric, start)
                is DragMetric.Distance -> distance(timeline, metric, start)
                is DragMetric.Braking -> braking(timeline, metric, peak)
            }
        }

        val maxAccel = (1..peak).maxOfOrNull { i -> (v[i] - v[i - 1]) / (t[i] - t[i - 1]) } ?: 0.0
        val stop = fixes[stopIndex]
        val runFixes = fixes.subList(stopIndex, fixes.size)
        val slope = slopePct(fixes, stopIndex, after.getOrNull(peak - 1), d[peak], limits)

        return DragRun(
            launch = launch,
            startTimeS = start,
            startedAtEpochMs = stop.epochMs + ((launch.timeS - stop.timeS) * 1000).roundToLong(),
            results = results,
            curve = t.indices.map { CurvePoint(t[it] - start, v[it].mpsToKmh()) },
            peakSpeedKmh = v[peak].mpsToKmh(),
            maxAccelG = maxAccel / STANDARD_GRAVITY,
            slopePct = slope,
            confidence = confidenceService.evaluate(runFixes, slope, limits),
        )
    }

    private class Timeline(val t: DoubleArray, val v: DoubleArray, val d: DoubleArray)

    private fun lastStopBeforeMove(fixes: List<GpsSample>): Int? {
        val firstMoving = fixes.indexOfFirst { it.speedMps!! >= startMps }
        if (firstMoving <= 0) return null
        return (firstMoving - 1 downTo 0).firstOrNull { fixes[it].speedMps!! < stationaryMps }
    }

    /** First time the speed reaches [target] on the way up, interpolated between fixes. */
    private fun crossUp(line: Timeline, target: Double): Double? {
        for (i in 0 until line.t.size - 1) {
            if (line.v[i] < target && line.v[i + 1] >= target) {
                return line.t[i] + (target - line.v[i]) / (line.v[i + 1] - line.v[i]) * (line.t[i + 1] - line.t[i])
            }
        }
        return null
    }

    private fun speedRange(line: Timeline, metric: DragMetric.SpeedRange, start: Double): DragResult? {
        val to = crossUp(line, metric.toKmh.toDouble().kmhToMps()) ?: return null
        val from = if (metric.fromKmh == 0) start else crossUp(line, metric.fromKmh.toDouble().kmhToMps()) ?: return null
        return DragResult(metric, to - from)
    }

    /** Within a fix interval the speed is a line, so the distance is a parabola solved for the target. */
    private fun distance(line: Timeline, metric: DragMetric.Distance, start: Double): DragResult? {
        val target = metric.meters.toDouble()
        for (i in 0 until line.t.size - 1) {
            if (line.d[i] < target && line.d[i + 1] >= target) {
                val dt = line.t[i + 1] - line.t[i]
                val a = (line.v[i + 1] - line.v[i]) / dt
                val remaining = target - line.d[i]
                val tau = if (abs(a) < 1e-9) {
                    remaining / line.v[i]
                } else {
                    (-line.v[i] + sqrt(line.v[i] * line.v[i] + 2 * a * remaining)) / a
                }
                val endSpeed = line.v[i] + a * tau
                return DragResult(metric, line.t[i] + tau - start, endSpeedKmh = endSpeed.mpsToKmh())
            }
        }
        return null
    }

    /** From the speed on the way down after the peak to the stop, extrapolated with the last deceleration. */
    private fun braking(line: Timeline, metric: DragMetric.Braking, peak: Int): DragResult? {
        val target = metric.fromKmh.toDouble().kmhToMps()
        val t = line.t
        val v = line.v
        val cross = (peak until t.size - 1).firstOrNull { v[it] >= target && v[it + 1] < target } ?: return null
        val brakeStart = t[cross] + (v[cross] - target) / (v[cross] - v[cross + 1]) * (t[cross + 1] - t[cross])
        val stop = (cross + 1 until t.size).firstOrNull { v[it] <= stopMps } ?: return null

        val decelFrom = if (stop - 2 >= cross) stop - 2 else stop - 1
        val decel = (v[decelFrom] - v[decelFrom + 1]) / (t[decelFrom + 1] - t[decelFrom])
        val stopTime = if (decel > 0) {
            (t[stop - 1] + v[stop - 1] / decel).coerceAtMost(t[stop])
        } else {
            t[stop]
        }

        val times = mutableListOf(brakeStart)
        val speeds = mutableListOf(target)
        for (k in cross + 1 until stop) {
            times += t[k]
            speeds += v[k]
        }
        times += stopTime
        speeds += 0.0
        var distance = 0.0
        for (k in 1 until times.size) distance += (speeds[k - 1] + speeds[k]) / 2 * (times[k] - times[k - 1])
        return DragResult(metric, stopTime - brakeStart, distanceM = distance)
    }

    /** Altitude change from the start to the peak, in %; null when the run was too short to judge. */
    private fun slopePct(
        fixes: List<GpsSample>,
        stopIndex: Int,
        peakFix: GpsSample?,
        distanceToPeakM: Double,
        limits: ConfidenceLimits,
    ): Double? {
        if (peakFix == null || distanceToPeakM < limits.minSlopeDistanceM) return null
        val startAltitudes = fixes.subList(maxOf(0, stopIndex - 2), stopIndex + 1).mapNotNull { it.altitudeM }
        val endAltitude = peakFix.altitudeM ?: return null
        if (startAltitudes.isEmpty()) return null
        return (endAltitude - startAltitudes.average()) / distanceToPeakM * 100
    }
}
