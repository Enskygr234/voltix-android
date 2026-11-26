package com.voltix.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voltix.app.data.db.ChargeSession
import com.voltix.app.ui.HistoryRange
import com.voltix.app.ui.VoltixViewModel
import com.voltix.app.ui.components.LineChart
import com.voltix.app.ui.components.SectionCard
import com.voltix.app.util.fmt
import com.voltix.app.util.formatMinutes
import com.voltix.app.util.formatTime

@Composable
fun HistoryScreen(vm: VoltixViewModel) {
    val range by vm.range.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val primary = MaterialTheme.colorScheme.primary

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryRange.entries.forEach { r ->
                    FilterChip(selected = r == range, onClick = { vm.setRange(r) }, label = { Text(r.label) })
                }
            }
        }
        item {
            SectionCard("Pil seviyesi") {
                LineChart(history.map { it.time to it.level.toDouble() }, "%", primary, fixedMin = 0.0, fixedMax = 100.0)
            }
        }
        item {
            SectionCard("Sıcaklık") {
                LineChart(history.map { it.time to it.temperatureC }, " °C", Color(0xFFEF6C00), decimals = 1)
            }
        }
        item {
            SectionCard("Akım (+ şarj, − deşarj)") {
                LineChart(
                    history.mapNotNull { r -> r.currentMa?.let { r.time to it } },
                    " mA",
                    Color(0xFF1E88E5),
                )
            }
        }
        item {
            Text("Şarj oturumları", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (sessions.isEmpty()) {
            item {
                Text(
                    "Henüz kayıtlı şarj yok. Telefonu şarja taktığında burada görünecek.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        items(sessions, key = { it.id }) { SessionItem(it) }
    }
}

@Composable
private fun SessionItem(s: ChargeSession) {
    val end = s.endTime ?: s.lastUpdate
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(s.startTime, "dd MMM, HH:mm"), fontWeight = FontWeight.Bold)
                Text(
                    if (s.endTime == null) "Devam ediyor" else formatMinutes((end - s.startTime) / 60_000),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                "%${s.startLevel} → %${s.endLevel}  •  +${fmt(s.mahAdded, 0)} mAh",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                "Ort. ${fmt(s.avgCurrentMa, 0)} mA  •  Maks. ${fmt(s.maxTemperatureC, 1)} °C",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
