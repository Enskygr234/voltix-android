package com.voltix.app.data

data class BatterySnapshot(
    val timeMs: Long,
    val levelPercent: Int,
    val isCharging: Boolean,
    val isPlugged: Boolean,
    /** AC, USB, Kablosuz, Dock or empty. */
    val plugType: String,
    /** mA; positive = charging, negative = discharging. Null if the device does not report it. */
    val currentMa: Double?,
    val voltageMv: Int,
    val temperatureC: Double,
    val health: String,
    val technology: String?,
    /** Design capacity in mAh, if it can be read. */
    val designCapacityMah: Int?,
) {
    val powerWatts: Double?
        get() = currentMa?.let { it * voltageMv / 1_000_000.0 }
}
