package com.voltix.app.domain

import com.voltix.app.data.Settings

enum class AlertType { CHARGE_LIMIT, FULL, HIGH_TEMP, LOW_BATTERY }

/**
 * Decides when alerts should fire. Each alert fires once when its condition
 * becomes true, and does not fire again until the condition clears
 * (no repeated alerts every 2 seconds).
 */
class AlertEvaluator {
    private val active = mutableSetOf<AlertType>()

    fun evaluate(level: Int, plugged: Boolean, temperatureC: Double, s: Settings): List<AlertType> {
        val fired = mutableListOf<AlertType>()

        fun check(type: AlertType, condition: Boolean, resetWhen: Boolean = !condition) {
            if (condition) {
                if (active.add(type)) fired += type
            } else if (resetWhen) {
                active.remove(type)
            }
        }

        check(AlertType.CHARGE_LIMIT, s.chargeLimitEnabled && plugged && level >= s.chargeLimit && level < 100)
        check(AlertType.FULL, s.fullAlertEnabled && plugged && level >= 100)
        check(
            AlertType.HIGH_TEMP,
            condition = s.tempAlertEnabled && temperatureC >= s.tempLimit,
            // Hysteresis: must drop 2 °C below the limit before it can fire again.
            resetWhen = !s.tempAlertEnabled || temperatureC < s.tempLimit - 2,
        )
        check(AlertType.LOW_BATTERY, s.lowAlertEnabled && !plugged && level <= s.lowLimit)

        return fired
    }
}
