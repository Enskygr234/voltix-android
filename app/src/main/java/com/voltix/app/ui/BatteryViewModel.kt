package com.voltix.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.voltix.app.data.BatteryReader
import com.voltix.app.data.BatterySnapshot
import com.voltix.app.data.CurrentNormalizer
import com.voltix.app.domain.ChargeEstimator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BatteryUiState(
    val snapshot: BatterySnapshot? = null,
    /** Smoothed current (mA). */
    val smoothedCurrentMa: Double? = null,
    /** Estimated minutes to full / empty. Null = still calculating. */
    val minutesRemaining: Long? = null,
    val ratePercentPerHour: Double? = null,
    val currentUnit: CurrentNormalizer.CurrentUnit = CurrentNormalizer.CurrentUnit.UNKNOWN,
)

class BatteryViewModel(app: Application) : AndroidViewModel(app) {

    private val reader = BatteryReader(app)
    private val estimator = ChargeEstimator()
    private var smoothed: Double? = null
    private var lastCharging: Boolean? = null

    private val _state = MutableStateFlow(BatteryUiState())
    val state: StateFlow<BatteryUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                tick()
                delay(POLL_MS)
            }
        }
    }

    private fun tick() {
        val snap = reader.read() ?: return

        // Plugging in/out changes direction: reset history.
        if (lastCharging != null && lastCharging != snap.isCharging) {
            estimator.clear()
            smoothed = null
        }
        lastCharging = snap.isCharging

        estimator.add(ChargeEstimator.Sample(snap.timeMs, snap.levelPercent.toDouble()))

        smoothed = snap.currentMa?.let { now ->
            smoothed?.let { it + SMOOTHING * (now - it) } ?: now
        }

        val level = snap.levelPercent.toDouble()
        val fromHistory = estimator.minutesRemaining(level, snap.isCharging)
        val fromCurrent = smoothed?.let { cur ->
            snap.designCapacityMah?.let { ChargeEstimator.fromCurrent(level, it, cur) }
        }

        _state.value = BatteryUiState(
            snapshot = snap,
            smoothedCurrentMa = smoothed,
            // History is more reliable; until it builds up, use the current-based estimate.
            minutesRemaining = fromHistory ?: fromCurrent,
            ratePercentPerHour = estimator.ratePercentPerHour(),
            currentUnit = reader.currentUnit,
        )
    }

    companion object {
        private const val POLL_MS = 2_000L
        private const val SMOOTHING = 0.2
    }
}
