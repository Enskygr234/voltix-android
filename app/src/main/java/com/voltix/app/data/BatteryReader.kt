package com.voltix.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/**
 * Reads battery data from Android's sticky ACTION_BATTERY_CHANGED intent
 * and from BatteryManager.
 */
class BatteryReader(private val context: Context) {

    private val batteryManager =
        context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    private val normalizer = CurrentNormalizer()

    val currentUnit: CurrentNormalizer.CurrentUnit get() = normalizer.detectedUnit

    private val designCapacity: Int? by lazy { readDesignCapacity() }

    fun read(): BatterySnapshot? {
        val intent = context.registerReceiver(
            null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ) ?: return null

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)
        val tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)

        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val rawCurrent = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = normalizer.normalize(rawCurrent, isCharging)

        return BatterySnapshot(
            timeMs = System.currentTimeMillis(),
            levelPercent = if (scale > 0) level * 100 / scale else level,
            isCharging = isCharging,
            isPlugged = plugged != 0,
            plugType = plugName(plugged),
            currentMa = currentMa,
            // Some devices report volts (4) instead of millivolts (4068).
            voltageMv = if (voltage in 1..20) voltage * 1000 else voltage,
            temperatureC = temp / 10.0,
            health = healthName(health),
            technology = tech,
            designCapacityMah = designCapacity,
        )
    }

    /**
     * Android has no public API for design capacity. PowerProfile is an internal
     * class; it is read via reflection and works on most devices.
     */
    @SuppressLint("PrivateApi")
    private fun readDesignCapacity(): Int? = try {
        val cls = Class.forName("com.android.internal.os.PowerProfile")
        val profile = cls.getConstructor(Context::class.java).newInstance(context)
        val value = cls.getMethod("getBatteryCapacity").invoke(profile) as Double
        value.toInt().takeIf { it in 500..20_000 }
    } catch (_: Throwable) {
        null
    }

    private fun plugName(code: Int) = when (code) {
        BatteryManager.BATTERY_PLUGGED_AC -> "AC"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Kablosuz"
        BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
        else -> ""
    }

    private fun healthName(code: Int) = when (code) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "İyi"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Aşırı ısınma"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Ölü"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Aşırı voltaj"
        BatteryManager.BATTERY_HEALTH_COLD -> "Soğuk"
        else -> "Bilinmiyor"
    }
}
