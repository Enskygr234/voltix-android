package com.voltix.app.data

import kotlin.math.abs

/**
 * Converts the raw value from BatteryManager.BATTERY_PROPERTY_CURRENT_NOW into
 * a reliable milliamp value.
 *
 * Android documentation says this value is in microamps (µA) and positive while
 * charging. In practice:
 *  - Some devices (e.g. many Samsung models) report milliamps (mA).
 *  - Some devices report it with the sign flipped (negative while charging).
 *
 * This class watches incoming samples and learns the device's unit and sign
 * convention automatically.
 */
class CurrentNormalizer(
    private val windowSize: Int = 10,
) {
    enum class CurrentUnit { MICRO_AMP, MILLI_AMP, UNKNOWN }

    private val rawSamples = ArrayDeque<Long>()

    var detectedUnit: CurrentUnit = CurrentUnit.UNKNOWN
        private set

    /** +1: device follows the spec, -1: sign is flipped, null: not learned yet. */
    var signFactor: Int? = null
        private set

    /**
     * @param raw value returned by BATTERY_PROPERTY_CURRENT_NOW
     * @param isCharging is the battery currently charging (BatteryManager.EXTRA_STATUS)
     * @return current in mA (positive = into battery, negative = drawn from battery),
     *         or null if the device does not report a value.
     */
    fun normalize(raw: Long, isCharging: Boolean): Double? {
        // Some devices return Long.MIN_VALUE or 0 when the value is unsupported.
        if (raw == Long.MIN_VALUE || raw == Int.MIN_VALUE.toLong()) return null

        rawSamples.addLast(raw)
        if (rawSamples.size > windowSize) rawSamples.removeFirst()
        detectedUnit = detectUnit()

        val milliAmps = when (detectedUnit) {
            CurrentUnit.MILLI_AMP -> raw.toDouble()
            else -> raw / 1000.0 // assume the spec (µA) until proven otherwise
        }

        learnSign(milliAmps, isCharging)
        return milliAmps * (signFactor ?: 1)
    }

    private fun detectUnit(): CurrentUnit {
        val nonZero = rawSamples.filter { it != 0L }.map { abs(it) }.sorted()
        if (nonZero.size < 3) return detectedUnit
        val median = nonZero[nonZero.size / 2]
        // A phone draws/charges with roughly 20 mA – 10,000 mA.
        // In µA that is 20,000 – 10,000,000; in mA it is 20 – 10,000.
        return if (median >= MICRO_AMP_THRESHOLD) CurrentUnit.MICRO_AMP else CurrentUnit.MILLI_AMP
    }

    private fun learnSign(milliAmps: Double, isCharging: Boolean) {
        if (signFactor != null) return
        // Only learn while charging with a clear current; idle noise can mislead.
        if (isCharging && abs(milliAmps) >= MIN_CLEAR_CURRENT_MA) {
            signFactor = if (milliAmps > 0) 1 else -1
        }
    }

    fun reset() {
        rawSamples.clear()
        detectedUnit = CurrentUnit.UNKNOWN
        signFactor = null
    }

    companion object {
        const val MICRO_AMP_THRESHOLD = 15_000L
        const val MIN_CLEAR_CURRENT_MA = 100.0
    }
}
