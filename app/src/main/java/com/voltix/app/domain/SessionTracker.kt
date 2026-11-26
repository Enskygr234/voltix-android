package com.voltix.app.domain

/**
 * Tracks charging sessions from plug-in to unplug and integrates the
 * energy delivered to the battery (mAh) from current samples.
 */
class SessionTracker(
    /** Gaps larger than this (e.g. the process was killed) are not integrated. */
    private val maxGapMs: Long = 5 * 60 * 1000L,
) {
    data class Active(
        val startTime: Long,
        val startLevel: Int,
        val lastTime: Long,
        val lastLevel: Int,
        val mahAdded: Double,
        val maxTemperatureC: Double,
        val currentSumMa: Double,
        val currentCount: Int,
    ) {
        val avgCurrentMa: Double get() = if (currentCount > 0) currentSumMa / currentCount else 0.0
        val durationMs: Long get() = lastTime - startTime
    }

    sealed interface Event {
        data class Started(val session: Active) : Event
        data class Updated(val session: Active) : Event
        data class Ended(val session: Active) : Event
    }

    var active: Active? = null
        private set

    fun onSample(timeMs: Long, level: Int, plugged: Boolean, currentMa: Double?, temperatureC: Double): Event? {
        val current = active
        if (plugged) {
            if (current == null) {
                val started = Active(timeMs, level, timeMs, level, 0.0, temperatureC, 0.0, 0)
                active = started
                return Event.Started(started)
            }
            val dt = timeMs - current.lastTime
            val addMah = if (currentMa != null && currentMa > 0 && dt in 1..maxGapMs) {
                currentMa * dt / 3_600_000.0
            } else 0.0
            val updated = current.copy(
                lastTime = timeMs,
                lastLevel = level,
                mahAdded = current.mahAdded + addMah,
                maxTemperatureC = maxOf(current.maxTemperatureC, temperatureC),
                currentSumMa = current.currentSumMa + (currentMa?.takeIf { it > 0 } ?: 0.0),
                currentCount = current.currentCount + if (currentMa != null && currentMa > 0) 1 else 0,
            )
            active = updated
            return Event.Updated(updated)
        }
        if (current != null) {
            active = null
            return Event.Ended(current.copy(lastTime = timeMs, lastLevel = level))
        }
        return null
    }
}
