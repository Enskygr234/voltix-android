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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voltix.app.domain.HealthEstimator
import com.voltix.app.ui.VoltixViewModel
import com.voltix.app.ui.components.InfoRow
import com.voltix.app.ui.components.SectionCard
import com.voltix.app.util.fmt

@Composable
fun ToolsScreen(vm: VoltixViewModel) {
    val live by vm.live.collectAsStateWithLifecycle()
    val health by vm.health.collectAsStateWithLifecycle()
    val tests by vm.chargerTests.collectAsStateWithLifecycle()
    val test by vm.chargerTest.collectAsStateWithLifecycle()
    var testName by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionCard("Pil sağlığı") {
            val design = live.capacityMah
            val h = health
            if (h == null) {
                Text(
                    "Tahmin için en az bir kez %${HealthEstimator.MIN_LEVEL_GAIN} veya daha fazla şarj etmen gerekiyor. " +
                        "Ne kadar çok şarj kaydı olursa tahmin o kadar doğru olur.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
            }
            InfoRow("Tasarım kapasitesi", design?.let { "$it mAh" } ?: "Bilinmiyor")
            InfoRow("Tahmini gerçek kapasite", h?.let { "${it.estimatedCapacityMah} mAh" } ?: "—")
            val percent = if (h != null && design != null) HealthEstimator.healthPercent(h.estimatedCapacityMah, design) else null
            InfoRow(
                "Sağlık",
                percent?.let {
                    "%$it " + when {
                        it >= 90 -> "(çok iyi)"
                        it >= 80 -> "(iyi)"
                        it >= 70 -> "(orta)"
                        else -> "(zayıf)"
                    }
                } ?: "—",
            )
            InfoRow("Kullanılan şarj kaydı", h?.sessionsUsed?.toString() ?: "0", divider = false)
            Text(
                "Not: Tahmin, şarj sırasında ölçülen akıma dayanır; cihazın akım sensörü kalitesine göre ±%10 sapabilir.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard("Şarj aleti / kablo testi") {
            Text(
                "Şarj aletini tak, ekranı açık bırak ve telefonu kullanma. 60 saniye ölçüp ortalama akımı kaydeder. " +
                    "Farklı adaptör ve kabloları karşılaştırmak için kullan.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = testName,
                onValueChange = { testName = it.take(40) },
                label = { Text("İsim (ör. Samsung 25W + orijinal kablo)") },
                singleLine = true,
                enabled = !test.running,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            if (test.running) {
                LinearProgressIndicator(progress = { test.progress }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Anlık: ${test.liveMa?.let { fmt(it, 0) + " mA" } ?: "—"}")
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = vm::cancelChargerTest) { Text("İptal") }
            } else {
                Button(onClick = { vm.startChargerTest(testName) }) { Text("Testi başlat") }
            }
            test.message?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.primary)
            }

            if (tests.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Sonuçlar (en hızlıdan yavaşa)", fontWeight = FontWeight.Bold)
                val best = tests.maxOf { it.avgCurrentMa }.coerceAtLeast(1.0)
                tests.forEachIndexed { i, t ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${i + 1}. ${t.name}", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Ort. ${fmt(t.avgCurrentMa, 0)} mA • ${fmt(t.avgWatts, 1)} W • Maks. ${fmt(t.maxCurrentMa, 0)} mA",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            LinearProgressIndicator(
                                progress = { (t.avgCurrentMa / best).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                            )
                        }
                        IconButton(onClick = { vm.deleteChargerTest(t.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Sil")
                        }
                    }
                    if (i != tests.lastIndex) HorizontalDivider()
                }
            }
        }

        SectionCard("Pil ömrü ipuçları") {
            listOf(
                "Pili sürekli %100'de tutmak yaşlanmayı hızlandırır; %20–80 arası en sağlıklısıdır.",
                "Şarj olurken oyun oynamak pili ısıtır. 40 °C üstü uzun vadede kapasite kaybettirir.",
                "Gece şarjında telefonun 'pil koruma' / 'uyarlanabilir şarj' özelliğini açabilirsin.",
                "Kaliteli kablo ve adaptör kullan; yukarıdaki testle farkı görebilirsin.",
            ).forEach {
                Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}
