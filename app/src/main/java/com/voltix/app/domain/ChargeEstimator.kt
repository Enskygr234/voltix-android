package com.voltix.app.domain

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Estimates time to full (while charging) or time to empty (while discharging).
 *
 * Returns null when there is not enough data, so the UI can show
 * "Calculating…" instead of a made-up number.
 */
class ChargeEstimator(
    private val windowMs: Long = 30 * 60 * 1000L,
    private val minSpanMs: Long = 5 * 60 * 1000L,
) {
    data class Sample(val timeMs: Long, val levelPercent: Double)

    private val samples = ArrayDeque<Sample>()

    fun add(sample: Sample) {
        samples.addLast(sample)
        while (samples.isNotEmpty() && sample.timeMs - samples.first().timeMs > windowMs) {
            samples.removeFirst()
        }
    }

    fun clear() = samples.clear()

    /** Change in level per hour (% / hour), found with linear regression. Null if data is insufficient. */
    fun ratePercentPerHour(): Double? {
        if (samples.size < 3) return null
        val span = samples.last().timeMs - samples.first().timeMs
        if (span < minSpanMs) return null

        val t0 = samples.first().timeMs
        val xs = samples.map { (it.timeMs - t0) / 3_600_000.0 }
        val ys = samples.map { it.levelPercent }
        val meanX = xs.average()
        val meanY = ys.average()
        var num = 0.0
        var den = 0.0
        for (i in xs.indices) {
            num += (xs[i] - meanX) * (ys[i] - meanY)
            den += (xs[i] - meanX) * (xs[i] - meanX)
        }
        if (den == 0.0) return null
        val slope = num / den
        return if (abs(slope) < MIN_MEANINGFUL_RATE) null else slope
    }

    /** Estimate from level history, in minutes. */
    fun minutesRemaining(currentLevel: Double, charging: Boolean): Long? {
        val rate = ratePercentPerHour() ?: return null
        return fromRate(currentLevel, rate, charging)
    }

    companion object {
        /** Below this rate (%/h) the estimate is meaningless (e.g. 14+ days). */
        const val MIN_MEANINGFUL_RATE = 0.5

        /**
         * Minutes to reach [target] from [level] at [ratePerHour] (%/h).
         * Default target: 100 when charging, 0 when discharging.
         */
        fun fromRate(
            level: Double,
            ratePerHour: Double,
            charging: Boolean,
            target: Double = if (charging) 100.0 else 0.0,
        ): Long? {
            if (charging && (ratePerHour <= 0 || target <= level)) return null
            if (!charging && (ratePerHour >= 0 || target >= level)) return null
            val hours = abs(target - level) / abs(ratePerHour)
            return (hours * 60).roundToLong()
        }

        /**
         * Instant estimate from current. Works without waiting for history,
         * but it is noisy, so it should be smoothed.
         *
         * @param currentMa positive = charging, negative = discharging
         */
        fun fromCurrent(
            level: Double,
            capacityMah: Int,
            currentMa: Double,
            target: Double = if (currentMa > 0) 100.0 else 0.0,
        ): Long? {
            if (capacityMah <= 0 || abs(currentMa) < MIN_CURRENT_MA) return null
            if (currentMa > 0 && target <= level) return null
            if (currentMa < 0 && target >= level) return null
            val remainingMah = capacityMah * abs(target - level) / 100.0
            val hours = remainingMah / abs(currentMa)
            return (hours * 60).roundToLong()
        }

        const val MIN_CURRENT_MA = 30.0
    }
}
