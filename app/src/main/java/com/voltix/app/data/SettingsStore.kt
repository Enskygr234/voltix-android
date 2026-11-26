package com.voltix.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Settings(
    val serviceEnabled: Boolean = true,
    val chargeLimitEnabled: Boolean = true,
    val chargeLimit: Int = 80,
    val fullAlertEnabled: Boolean = false,
    val tempAlertEnabled: Boolean = true,
    val tempLimit: Int = 40,
    val lowAlertEnabled: Boolean = true,
    val lowLimit: Int = 15,
    /** 0 = use the value read from the device. */
    val capacityOverrideMah: Int = 0,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("voltix_settings", Context.MODE_PRIVATE)
    private val _flow = MutableStateFlow(load())
    val flow: StateFlow<Settings> = _flow.asStateFlow()
    val value: Settings get() = _flow.value

    fun update(transform: (Settings) -> Settings) {
        val next = transform(_flow.value)
        save(next)
        _flow.value = next
    }

    private fun load() = Settings(
        serviceEnabled = prefs.getBoolean("service", true),
        chargeLimitEnabled = prefs.getBoolean("limit_on", true),
        chargeLimit = prefs.getInt("limit", 80),
        fullAlertEnabled = prefs.getBoolean("full_on", false),
        tempAlertEnabled = prefs.getBoolean("temp_on", true),
        tempLimit = prefs.getInt("temp", 40),
        lowAlertEnabled = prefs.getBoolean("low_on", true),
        lowLimit = prefs.getInt("low", 15),
        capacityOverrideMah = prefs.getInt("capacity", 0),
    )

    private fun save(s: Settings) = prefs.edit()
        .putBoolean("service", s.serviceEnabled)
        .putBoolean("limit_on", s.chargeLimitEnabled)
        .putInt("limit", s.chargeLimit)
        .putBoolean("full_on", s.fullAlertEnabled)
        .putBoolean("temp_on", s.tempAlertEnabled)
        .putInt("temp", s.tempLimit)
        .putBoolean("low_on", s.lowAlertEnabled)
        .putInt("low", s.lowLimit)
        .putInt("capacity", s.capacityOverrideMah)
        .apply()
}
