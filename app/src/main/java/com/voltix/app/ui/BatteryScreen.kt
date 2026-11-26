package com.voltix.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatteryScreen(vm: BatteryViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snap = state.snapshot

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Voltix") }, actions = {
                if (snap != null) {
                    Text(
                        if (snap.isCharging) "Şarj oluyor" else "Deşarj",
                        modifier = Modifier.padding(end = 16.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (snap == null) {
                Text("Pil bilgisi okunamadı")
                return@Column
            }

            LevelRing(snap.levelPercent)
            Spacer(Modifier.height(16.dp))

            Text(
                text = if (snap.isCharging) "Tam doluma kalan" else "Bitmesine kalan",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = state.minutesRemaining?.let(::formatMinutes) ?: "Hesaplanıyor…",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )

            Spacer(Modifier.height(24.dp))

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    InfoRow("Akım", state.smoothedCurrentMa?.let { "${fmt(it, 0)} mA" } ?: "Desteklenmiyor")
                    InfoRow("Güç", snap.powerWatts?.let { "${fmt(abs(it), 2)} W" } ?: "—")
                    InfoRow("Hız", state.ratePercentPerHour?.let { "%${fmt(it, 1)}/saat" } ?: "Veri toplanıyor")
                    InfoRow("Sıcaklık", "${fmt(snap.temperatureC, 1)} °C")
                    InfoRow("Voltaj", "${snap.voltageMv} mV")
                    InfoRow("Sağlık", snap.health)
                    InfoRow("Kapasite", snap.designCapacityMah?.let { "$it mAh" } ?: "Bilinmiyor")
                    InfoRow("Akım birimi", state.currentUnit.label(), last = true)
                }
            }
        }
    }
}

@Composable
private fun LevelRing(level: Int) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, style = stroke)
            drawArc(color, -90f, 360f * level / 100f, false, style = stroke)
        }
        Text("%$level", fontSize = 48.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InfoRow(label: String, value: String, last: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
    if (!last) HorizontalDivider()
}

private fun com.voltix.app.data.CurrentNormalizer.CurrentUnit.label() = when (this) {
    com.voltix.app.data.CurrentNormalizer.CurrentUnit.MICRO_AMP -> "µA (standart)"
    com.voltix.app.data.CurrentNormalizer.CurrentUnit.MILLI_AMP -> "mA (otomatik düzeltildi)"
    com.voltix.app.data.CurrentNormalizer.CurrentUnit.UNKNOWN -> "Algılanıyor…"
}

private val trLocale = Locale.forLanguageTag("tr-TR")

private fun fmt(value: Double, decimals: Int) = String.format(trLocale, "%.${decimals}f", value)

internal fun formatMinutes(total: Long): String {
    val h = total / 60
    val m = total % 60
    return if (h > 0) "${h}sa ${m}dk" else "${m}dk"
}
