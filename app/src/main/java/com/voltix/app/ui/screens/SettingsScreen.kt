package com.voltix.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voltix.app.ui.VoltixViewModel
import com.voltix.app.ui.components.SectionCard
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(vm: VoltixViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    var capacityText by remember(s.capacityOverrideMah) {
        mutableStateOf(if (s.capacityOverrideMah > 0) s.capacityOverrideMah.toString() else "")
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionCard("İzleme") {
            SwitchRow(
                "Arka planda izle",
                "Uygulama kapalıyken de ölçer, bildirim çubuğunda canlı durum gösterir. Geçmiş ve alarmlar için gerekli.",
                s.serviceEnabled,
            ) { v -> vm.updateSettings { it.copy(serviceEnabled = v) } }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = {
                runCatching {
                    context.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }) { Text("Pil optimizasyonunu kapat") }
            Text(
                "Bazı telefonlar (Samsung, Xiaomi) arka plan uygulamalarını kapatır. Voltix'i listeden 'optimize etme' olarak ayarla.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard("Uyarılar") {
            SwitchRow("Şarj limiti uyarısı", "Pil ömrü için belirlenen seviyede haber ver.", s.chargeLimitEnabled) { v ->
                vm.updateSettings { it.copy(chargeLimitEnabled = v) }
            }
            if (s.chargeLimitEnabled) {
                SliderRow("Limit", s.chargeLimit, 50..95, step = 5, suffix = "%", prefix = true) { v ->
                    vm.updateSettings { it.copy(chargeLimit = v) }
                }
            }
            SwitchRow("Tam dolunca uyar", "%100 olduğunda bildirim gönder.", s.fullAlertEnabled) { v ->
                vm.updateSettings { it.copy(fullAlertEnabled = v) }
            }
            SwitchRow("Sıcaklık alarmı", "Pil fazla ısınınca uyar.", s.tempAlertEnabled) { v ->
                vm.updateSettings { it.copy(tempAlertEnabled = v) }
            }
            if (s.tempAlertEnabled) {
                SliderRow("Eşik", s.tempLimit, 35..50, step = 1, suffix = " °C") { v ->
                    vm.updateSettings { it.copy(tempLimit = v) }
                }
            }
            SwitchRow("Düşük pil uyarısı", "Belirlenen seviyenin altına inince uyar.", s.lowAlertEnabled) { v ->
                vm.updateSettings { it.copy(lowAlertEnabled = v) }
            }
            if (s.lowAlertEnabled) {
                SliderRow("Eşik", s.lowLimit, 5..30, step = 5, suffix = "%", prefix = true) { v ->
                    vm.updateSettings { it.copy(lowLimit = v) }
                }
            }
        }

        SectionCard("Pil") {
            OutlinedTextField(
                value = capacityText,
                onValueChange = { txt ->
                    capacityText = txt.filter(Char::isDigit).take(5)
                    val v = capacityText.toIntOrNull() ?: 0
                    vm.updateSettings { it.copy(capacityOverrideMah = if (v in 500..20_000) v else 0) }
                },
                label = { Text("Kapasite (mAh) — boş = otomatik") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Telefonun kapasitesi yanlış okunuyorsa buraya doğru değeri yaz (ör. 4750).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard("Veri") {
            Text("Ölçümler 30 gün saklanır, sonra otomatik silinir.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { confirmClear = true }) { Text("Geçmişi ve şarj kayıtlarını sil") }
        }

        SectionCard("Hakkında") {
            Text("Voltix 1.0.0 — açık kaynak (MIT)", style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Enskygr234/voltix-android"))
                    )
                }
            }) { Text("GitHub'da kaynak kodu") }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Geçmiş silinsin mi?") },
            text = { Text("Tüm ölçümler ve şarj oturumları silinir. Şarj aleti testleri kalır. Bu işlem geri alınamaz.") },
            confirmButton = {
                TextButton(onClick = { vm.clearHistory(); confirmClear = false }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun SwitchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.padding(horizontal = 8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Int,
    range: IntRange,
    step: Int,
    suffix: String,
    prefix: Boolean = false,
    onChange: (Int) -> Unit,
) {
    val shown = if (prefix && suffix == "%") "%$value" else "$value$suffix"
    Column(Modifier.padding(start = 8.dp, bottom = 4.dp)) {
        Text("$label: $shown", style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = value.toFloat(),
            onValueChange = { v -> onChange(((v / step).roundToInt() * step).coerceIn(range)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first) / step - 1,
        )
    }
}
