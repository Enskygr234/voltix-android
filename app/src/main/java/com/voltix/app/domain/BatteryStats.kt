package com.voltix.app.domain

import com.voltix.app.data.db.ChargeSession
import com.voltix.app.data.db.Reading
import kotlin.math.abs
import kotlin.math.roundToInt

object HealthEstimator {
    /** Only sessions with at least this much level gained are used; small sessions are too noisy. */
    const val MIN_LEVEL_GAIN = 15

    data class Result(val estimatedCapacityMah: Int, val sessionsUsed: Int)

    /**
     * Real capacity ≈ mAh added / (level gained / 100).
     * Takes the median of the last 10 suitable sessions.
     */
    fun estimate(sessions: List<ChargeSession>): Result? {
        val samples = sessions
            .filter { it.endTime != null && it.endLevel - it.startLevel >= MIN_LEVEL_GAIN && it.mahAdded > 0 }
            .sortedByDescending { it.startTime }
            .take(10)
            .map { it.mahAdded * 100.0 / (it.endLevel - it.startLevel) }
            .sorted()
        if (samples.isEmpty()) return null
        val median = if (samples.size % 2 == 1) {
            samples[samples.size / 2]
        } else {
            (samples[samples.size / 2 - 1] + samples[samples.size / 2]) / 2
        }
        return Result(median.roundToInt(), samples.size)
    }

    fun healthPercent(estimatedMah: Int, designMah: Int): Int? =
        if (designMah > 0) (estimatedMah * 100.0 / designMah).roundToInt().coerceIn(0, 120) else null
}

data class DrainStats(
    val screenOnPercentPerHour: Double?,
    val screenOffPercentPerHour: Double?,
    val screenOnHours: Double,
    val screenOffHours: Double,
    val screenOnAvgMa: Double?,
    val screenOffAvgMa: Double?,
)

object DrainCalculator {
    private const val MAX_GAP_MS = 10 * 60 * 1000L
    private const val MIN_HOURS = 0.25

    /** Splits drain while unplugged into screen-on and screen-off buckets. */
    fun compute(readings: List<Reading>): DrainStats {
        var onDrop = 0.0; var onHours = 0.0; var onMa = 0.0; var onMaHours = 0.0
        var offDrop = 0.0; var offHours = 0.0; var offMa = 0.0; var offMaHours = 0.0

        for (i in 1 until readings.size) {
            val a = readings[i - 1]
            val b = readings[i]
            if (a.plugged || b.plugged) continue
            val dt = b.time - a.time
            if (dt <= 0 || dt > MAX_GAP_MS) continue
            val hours = dt / 3_600_000.0
            val drop = (a.level - b.level).toDouble()
            val ma = a.currentMa?.let { abs(it) }
            if (a.screenOn) {
                onDrop += drop; onHours += hours
                if (ma != null) { onMa += ma * hours; onMaHours += hours }
            } else {
                offDrop += drop; offHours += hours
                if (ma != null) { offMa += ma * hours; offMaHours += hours }
            }
        }

        return DrainStats(
            screenOnPercentPerHour = if (onHours >= MIN_HOURS) onDrop / onHours else null,
            screenOffPercentPerHour = if (offHours >= MIN_HOURS) offDrop / offHours else null,
            screenOnHours = onHours,
            screenOffHours = offHours,
            screenOnAvgMa = if (onMaHours >= MIN_HOURS) onMa / onMaHours else null,
            screenOffAvgMa = if (offMaHours >= MIN_HOURS) offMa / offMaHours else null,
        )
    }
}
