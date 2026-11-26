package com.voltix.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voltix.app.data.CurrentNormalizer
import com.voltix.app.ui.VoltixViewModel
import com.voltix.app.ui.components.InfoRow
import com.voltix.app.ui.components.LevelRing
import com.voltix.app.ui.components.SectionCard
import com.voltix.app.ui.components.StatTile
import com.voltix.app.util.fmt
import com.voltix.app.util.formatMinutes
import kotlin.math.abs

@Composable
fun HomeScreen(vm: VoltixViewModel) {
    val live by vm.live.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val drain by vm.drain.collectAsStateWithLifecycle()
    val snap = live.snapshot

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (snap == null) {
            Text("Pil bilgisi okunuyor…", modifier = Modifier.padding(32.dp))
            return@Column
        }

        LevelRing(snap.levelPercent, snap.isPlugged)

        val status = when {
            snap.isPlugged && snap.levelPercent >= 100 -> "Dolu"
            snap.isPlugged -> "Şarj oluyor" + if (snap.plugType.isNotEmpty()) " • ${snap.plugType}" else ""
            else -> "Deşarj oluyor"
        }
        Text(status, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                label = if (snap.isPlugged) "Tam doluma" else "Bitmesine",
                value = when {
                    snap.isPlugged && snap.levelPercent >= 100 -> "Dolu"
                    else -> live.minutesRemaining?.let(::formatMinutes) ?: "Hesaplanıyor…"
                },
                modifier = Modifier.weight(1f),
            )
            if (snap.isPlugged && settings.chargeLimitEnabled && snap.levelPercent < settings.chargeLimit) {
                StatTile(
                    label = "%${settings.chargeLimit}'e",
                    value = live.minutesToLimit?.let(::formatMinutes) ?: "Hesaplanıyor…",
                    modifier = Modifier.weight(1f),
                )
            } else {
                StatTile(
                    label = "Hız",
                    value = live.ratePercentPerHour?.let { "%${fmt(abs(it), 1)}/sa" } ?: "Ölçülüyor",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        live.activeSession?.let { session ->
            SectionCard("Bu şarj") {
                InfoRow("Seviye", "%${session.startLevel} → %${session.lastLevel}")
                InfoRow("Süre", formatMinutes(session.durationMs / 60_000))
                InfoRow("Eklenen enerji", "${fmt(session.mahAdded, 0)} mAh")
                InfoRow("Ortalama akım", "${fmt(session.avgCurrentMa, 0)} mA")
                InfoRow("En yüksek sıcaklık", "${fmt(session.maxTemperatureC, 1)} °C", divider = false)
            }
        }

        SectionCard("Canlı durum") {
            InfoRow("Akım", live.smoothedCurrentMa?.let { "${fmt(it, 0)} mA" } ?: "Desteklenmiyor")
            InfoRow("Güç", snap.powerWatts?.let { "${fmt(abs(it), 2)} W" } ?: "—")
            InfoRow("Hız", live.ratePercentPerHour?.let { "%${fmt(it, 1)}/saat" } ?: "Veri toplanıyor")
            InfoRow("Sıcaklık", "${fmt(snap.temperatureC, 1)} °C")
            InfoRow("Voltaj", "${snap.voltageMv} mV")
            InfoRow("Sağlık (sistem)", snap.health)
            InfoRow("Teknoloji", snap.technology ?: "—")
            InfoRow("Kapasite", live.capacityMah?.let { "$it mAh" } ?: "Bilinmiyor")
            InfoRow(
                "Akım birimi",
                when (live.currentUnit) {
                    CurrentNormalizer.CurrentUnit.MICRO_AMP -> "µA (standart)"
                    CurrentNormalizer.CurrentUnit.MILLI_AMP -> "mA (otomatik düzeltildi)"
                    CurrentNormalizer.CurrentUnit.UNKNOWN -> "Algılanıyor…"
                },
                divider = false,
            )
        }

        SectionCard("Son 24 saat tüketim") {
            val d = drain
            if (d == null || (d.screenOnPercentPerHour == null && d.screenOffPercentPerHour == null)) {
                Text(
                    "Şarjdan çıkarıp bir süre kullandıktan sonra burada ekran açık/kapalı tüketimini göreceksin.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        "Ekran açık",
                        d.screenOnPercentPerHour?.let { "%${fmt(it, 1)}/sa" } ?: "—",
                        Modifier.weight(1f),
                        sub = "${fmt(d.screenOnHours, 1)} saat" + (d.screenOnAvgMa?.let { " • ${fmt(it, 0)} mA" } ?: ""),
                    )
                    StatTile(
                        "Ekran kapalı",
                        d.screenOffPercentPerHour?.let { "%${fmt(it, 1)}/sa" } ?: "—",
                        Modifier.weight(1f),
                        sub = "${fmt(d.screenOffHours, 1)} saat" + (d.screenOffAvgMa?.let { " • ${fmt(it, 0)} mA" } ?: ""),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Voltix • açık kaynak",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Light,
        )
    }
}
