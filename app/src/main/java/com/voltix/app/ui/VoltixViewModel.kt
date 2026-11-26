package com.voltix.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.voltix.app.VoltixApp
import com.voltix.app.data.Settings
import com.voltix.app.data.db.ChargeSession
import com.voltix.app.data.db.ChargerTest
import com.voltix.app.data.db.Reading
import com.voltix.app.domain.DrainCalculator
import com.voltix.app.domain.DrainStats
import com.voltix.app.domain.HealthEstimator
import com.voltix.app.service.LiveState
import com.voltix.app.service.MonitorService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryRange(val label: String, val ms: Long) {
    H6("6 saat", 6 * HOUR),
    H24("24 saat", 24 * HOUR),
    D7("7 gün", 7 * 24 * HOUR),
}

private const val HOUR = 3_600_000L

data class ChargerTestUi(
    val running: Boolean = false,
    val progress: Float = 0f,
    val liveMa: Double? = null,
    val message: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class VoltixViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as VoltixApp).container
    private val db = container.db
    private val sharing = SharingStarted.WhileSubscribed(5_000)

    val live: StateFlow<LiveState> = container.monitor.state
    val settings: StateFlow<Settings> = container.settings.flow

    private val _range = MutableStateFlow(HistoryRange.H24)
    val range: StateFlow<HistoryRange> = _range.asStateFlow()

    val history: StateFlow<List<Reading>> = _range
        .flatMapLatest { r -> db.readings().since(System.currentTimeMillis() - r.ms) }
        .map { downsample(it, 400) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, sharing, emptyList())

    val sessions: StateFlow<List<ChargeSession>> = db.sessions().recent()
        .stateIn(viewModelScope, sharing, emptyList())

    val chargerTests: StateFlow<List<ChargerTest>> = db.chargerTests().all()
        .stateIn(viewModelScope, sharing, emptyList())

    val drain: StateFlow<DrainStats?> = db.readings().since(System.currentTimeMillis() - 24 * HOUR)
        .map { DrainCalculator.compute(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, sharing, null)

    val health: StateFlow<HealthEstimator.Result?> = db.sessions().recent()
        .map { HealthEstimator.estimate(it) }
        .stateIn(viewModelScope, sharing, null)

    private val _chargerTest = MutableStateFlow(ChargerTestUi())
    val chargerTest: StateFlow<ChargerTestUi> = _chargerTest.asStateFlow()
    private var testJob: Job? = null

    fun setRange(r: HistoryRange) {
        _range.value = r
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        val before = container.settings.value
        container.settings.update(transform)
        val after = container.settings.value
        if (before.serviceEnabled != after.serviceEnabled) {
            val ctx = getApplication<Application>()
            if (after.serviceEnabled) MonitorService.start(ctx) else MonitorService.stop(ctx)
        }
    }

    fun startChargerTest(name: String) {
        if (testJob?.isActive == true) return
        testJob = viewModelScope.launch {
            val currents = mutableListOf<Double>()
            val watts = mutableListOf<Double>()
            val started = System.currentTimeMillis()
            _chargerTest.value = ChargerTestUi(running = true, message = "Ölçülüyor… Telefonu kullanma.")
            while (true) {
                val elapsed = System.currentTimeMillis() - started
                if (elapsed >= TEST_MS) break
                val snap = live.value.snapshot
                if (snap == null || !snap.isPlugged) {
                    _chargerTest.value = ChargerTestUi(message = "Şarj aleti takılı değil. Takıp tekrar dene.")
                    return@launch
                }
                snap.currentMa?.let { currents += it }
                snap.powerWatts?.let { watts += it }
                _chargerTest.value = _chargerTest.value.copy(
                    progress = elapsed / TEST_MS.toFloat(),
                    liveMa = snap.currentMa,
                )
                delay(2_000)
            }
            if (currents.size < 5) {
                _chargerTest.value = ChargerTestUi(message = "Bu cihaz akım bilgisi vermiyor, test yapılamadı.")
                return@launch
            }
            // Skip the first few seconds (charger ramp-up).
            val stable = currents.drop(currents.size / 6)
            val test = ChargerTest(
                time = System.currentTimeMillis(),
                name = name.ifBlank { "Şarj aleti" },
                avgCurrentMa = stable.average(),
                maxCurrentMa = currents.max(),
                avgWatts = if (watts.isNotEmpty()) watts.drop(watts.size / 6).average() else 0.0,
                durationSec = (TEST_MS / 1000).toInt(),
            )
            db.chargerTests().insert(test)
            _chargerTest.value = ChargerTestUi(message = "Kaydedildi: ${test.name}")
        }
    }

    fun cancelChargerTest() {
        testJob?.cancel()
        _chargerTest.value = ChargerTestUi(message = "Test iptal edildi.")
    }

    fun deleteChargerTest(id: Long) = viewModelScope.launch { db.chargerTests().delete(id) }

    fun clearHistory() = viewModelScope.launch {
        db.readings().clear()
        db.sessions().clear()
    }

    private fun downsample(list: List<Reading>, max: Int): List<Reading> {
        if (list.size <= max) return list
        val step = list.size / max + 1
        return list.filterIndexed { i, _ -> i % step == 0 || i == list.lastIndex }
    }

    companion object {
        private const val TEST_MS = 60_000L
    }
}
