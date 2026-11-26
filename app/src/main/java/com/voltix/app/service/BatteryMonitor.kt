package com.voltix.app.service

import android.content.Context
import android.os.PowerManager
import android.util.Log
import com.voltix.app.data.BatteryReader
import com.voltix.app.data.BatterySnapshot
import com.voltix.app.data.CurrentNormalizer
import com.voltix.app.data.SettingsStore
import com.voltix.app.data.db.ChargeSession
import com.voltix.app.data.db.Reading
import com.voltix.app.data.db.VoltixDatabase
import com.voltix.app.domain.AlertEvaluator
import com.voltix.app.domain.ChargeEstimator
import com.voltix.app.domain.SessionTracker
import com.voltix.app.widget.BatteryWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class LiveState(
    val snapshot: BatterySnapshot? = null,
    val smoothedCurrentMa: Double? = null,
    /** Minutes to full (charging) or empty (discharging). Null = calculating. */
    val minutesRemaining: Long? = null,
    /** Minutes until the charge limit (e.g. 80%) is reached. */
    val minutesToLimit: Long? = null,
    val ratePercentPerHour: Double? = null,
    val currentUnit: CurrentNormalizer.CurrentUnit = CurrentNormalizer.CurrentUnit.UNKNOWN,
    val screenOn: Boolean = true,
    val capacityMah: Int? = null,
    val activeSession: SessionTracker.Active? = null,
)

/**
 * The heart of the app: reads the battery periodically, records it to the database,
 * tracks charging sessions, fires alerts and updates the widget.
 *
 * Samples every 2 s while the UI is visible and every 15 s in the background (saves battery).
 */
class BatteryMonitor(
    private val context: Context,
    private val db: VoltixDatabase,
    private val settings: SettingsStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val reader = BatteryReader(context)
    private val estimator = ChargeEstimator()
    private val sessions = SessionTracker()
    private val alerts = AlertEvaluator()
    private val power = context.getSystemService(PowerManager::class.java)

    private var smoothed: Double? = null
    private var lastPlugged: Boolean? = null
    private var lastRecord = 0L
    private var lastSessionWrite = 0L
    private var activeSessionId: Long? = null
    private var lastWidgetUpdate = 0L
    private var lastWidgetKey = ""
    private var lastPrune = 0L

    @Volatile private var uiVisible = false
    private var job: Job? = null
    private val wake = Channel<Unit>(Channel.CONFLATED)

    private val _state = MutableStateFlow(LiveState())
    val state: StateFlow<LiveState> = _state.asStateFlow()

    @Synchronized
    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            closeStaleSessions()
            while (isActive) {
                try {
                    tick()
                } catch (t: Throwable) {
                    Log.w(TAG, "tick failed", t)
                }
                val interval = if (uiVisible) FAST_MS else SLOW_MS
                withTimeoutOrNull(interval) { wake.receive() }
            }
        }
    }

    fun setUiVisible(visible: Boolean) {
        uiVisible = visible
        if (visible) wake.trySend(Unit)
    }

    private suspend fun tick() {
        val snap = reader.read() ?: return
        val now = snap.timeMs
        val s = settings.value

        // Plugging in/out changes direction: reset history.
        if (lastPlugged != null && lastPlugged != snap.isPlugged) {
            estimator.clear()
            smoothed = null
        }
        lastPlugged = snap.isPlugged

        estimator.add(ChargeEstimator.Sample(now, snap.levelPercent.toDouble()))
        smoothed = snap.currentMa?.let { cur -> smoothed?.let { it + SMOOTHING * (cur - it) } ?: cur }

        val capacity = s.capacityOverrideMah.takeIf { it > 0 } ?: snap.designCapacityMah
        val level = snap.levelPercent.toDouble()
        val rate = estimator.ratePercentPerHour()
        val charging = snap.isPlugged

        val remaining = rate?.let { ChargeEstimator.fromRate(level, it, charging) }
            ?: smoothed?.let { cur -> capacity?.let { ChargeEstimator.fromCurrent(level, it, cur) } }

        val toLimit = if (charging && s.chargeLimitEnabled && level < s.chargeLimit) {
            val target = s.chargeLimit.toDouble()
            rate?.let { ChargeEstimator.fromRate(level, it, true, target) }
                ?: smoothed?.let { cur -> capacity?.let { ChargeEstimator.fromCurrent(level, it, cur, target) } }
        } else null

        val event = sessions.onSample(now, snap.levelPercent, snap.isPlugged, snap.currentMa, snap.temperatureC)
        handleSessionEvent(event, now)

        val screenOn = power?.isInteractive ?: true
        val newState = LiveState(
            snapshot = snap,
            smoothedCurrentMa = smoothed,
            minutesRemaining = remaining,
            minutesToLimit = toLimit,
            ratePercentPerHour = rate,
            currentUnit = reader.currentUnit,
            screenOn = screenOn,
            capacityMah = capacity,
            activeSession = sessions.active,
        )
        _state.value = newState

        alerts.evaluate(snap.levelPercent, snap.isPlugged, snap.temperatureC, s).forEach {
            Notifications.showAlert(context, it, snap, s)
        }

        if (now - lastRecord >= RECORD_MS) {
            lastRecord = now
            db.readings().insert(
                Reading(
                    time = now,
                    level = snap.levelPercent,
                    currentMa = snap.currentMa,
                    voltageMv = snap.voltageMv,
                    temperatureC = snap.temperatureC,
                    charging = snap.isCharging,
                    plugged = snap.isPlugged,
                    screenOn = screenOn,
                )
            )
        }

        if (now - lastPrune >= PRUNE_EVERY_MS) {
            lastPrune = now
            db.readings().deleteOlderThan(now - KEEP_MS)
        }

        val widgetKey = "${snap.levelPercent}-${snap.isPlugged}"
        if (widgetKey != lastWidgetKey || now - lastWidgetUpdate >= WIDGET_MS) {
            lastWidgetKey = widgetKey
            lastWidgetUpdate = now
            BatteryWidget.updateAll(context, newState)
        }
    }

    private suspend fun handleSessionEvent(event: SessionTracker.Event?, now: Long) {
        when (event) {
            is SessionTracker.Event.Started -> {
                activeSessionId = db.sessions().insert(event.session.toEntity(id = 0, ended = false))
                lastSessionWrite = now
            }
            is SessionTracker.Event.Updated -> {
                val id = activeSessionId ?: return
                if (now - lastSessionWrite >= RECORD_MS) {
                    lastSessionWrite = now
                    db.sessions().update(event.session.toEntity(id, ended = false))
                }
            }
            is SessionTracker.Event.Ended -> {
                val id = activeSessionId ?: return
                activeSessionId = null
                if (event.session.durationMs < MIN_SESSION_MS) {
                    db.sessions().deleteById(id)
                } else {
                    db.sessions().update(event.session.toEntity(id, ended = true))
                }
            }
            null -> Unit
        }
    }

    /** Close sessions left open when the process was killed. */
    private suspend fun closeStaleSessions() {
        db.sessions().open().forEach { db.sessions().update(it.copy(endTime = it.lastUpdate)) }
    }

    private fun SessionTracker.Active.toEntity(id: Long, ended: Boolean) = ChargeSession(
        id = id,
        startTime = startTime,
        endTime = if (ended) lastTime else null,
        lastUpdate = lastTime,
        startLevel = startLevel,
        endLevel = lastLevel,
        mahAdded = mahAdded,
        avgCurrentMa = avgCurrentMa,
        maxTemperatureC = maxTemperatureC,
    )

    companion object {
        private const val TAG = "BatteryMonitor"
        private const val FAST_MS = 2_000L
        private const val SLOW_MS = 15_000L
        private const val RECORD_MS = 60_000L
        private const val WIDGET_MS = 60_000L
        private const val MIN_SESSION_MS = 2 * 60_000L
        private const val PRUNE_EVERY_MS = 6 * 3_600_000L
        private const val KEEP_MS = 30L * 24 * 3_600_000L
        private const val SMOOTHING = 0.2
    }
}
