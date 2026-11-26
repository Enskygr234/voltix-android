package com.voltix.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.voltix.app.MainActivity
import com.voltix.app.R
import com.voltix.app.data.BatterySnapshot
import com.voltix.app.data.Settings
import com.voltix.app.domain.AlertType
import com.voltix.app.util.fmt
import com.voltix.app.util.formatMinutes
import kotlin.math.abs

object Notifications {
    const val CHANNEL_MONITOR = "monitor"
    const val CHANNEL_ALERTS = "alerts"
    const val ID_MONITOR = 1
    private const val ID_ALERT_BASE = 100

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MONITOR, "Canlı pil durumu", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Bildirim çubuğunda anlık akım, güç ve kalan süre"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "Pil uyarıları", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Şarj limiti, sıcaklık ve düşük pil uyarıları"
                enableVibration(true)
            }
        )
    }

    private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun monitorText(state: LiveState): Pair<String, String> {
        val snap = state.snapshot ?: return "Voltix" to "Pil okunuyor…"
        val status = when {
            snap.isPlugged && snap.levelPercent >= 100 -> "Dolu"
            snap.isPlugged -> "Şarj oluyor"
            else -> "Deşarj"
        }
        val title = "%${snap.levelPercent} • $status"
        val parts = mutableListOf<String>()
        state.smoothedCurrentMa?.let { parts += "${fmt(it, 0)} mA" }
        state.smoothedCurrentMa?.let { parts += "${fmt(abs(it * snap.voltageMv / 1_000_000.0), 1)} W" }
        parts += "${fmt(snap.temperatureC, 1)} °C"
        state.minutesRemaining?.let {
            parts += (if (snap.isPlugged) "Dolmasına " else "Bitmesine ") + formatMinutes(it)
        }
        return title to parts.joinToString(" • ")
    }

    fun monitorNotification(context: Context, state: LiveState): Notification {
        val (title, text) = monitorText(state)
        return NotificationCompat.Builder(context, CHANNEL_MONITOR)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openAppIntent(context))
            .build()
    }

    @SuppressLint("MissingPermission")
    fun updateMonitor(context: Context, state: LiveState) {
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        nm.notify(ID_MONITOR, monitorNotification(context, state))
    }

    @SuppressLint("MissingPermission")
    fun showAlert(context: Context, type: AlertType, snap: BatterySnapshot, s: Settings) {
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        val (title, text) = when (type) {
            AlertType.CHARGE_LIMIT -> "Şarj %${snap.levelPercent}'e ulaştı" to
                "Pil ömrü için şarj aletini çıkarabilirsin (limit: %${s.chargeLimit})."
            AlertType.FULL -> "Pil tamamen doldu" to "Şarj aletini çıkarabilirsin."
            AlertType.HIGH_TEMP -> "Pil ısındı: ${fmt(snap.temperatureC, 1)} °C" to
                "Ağır uygulamaları kapatıp telefonu serin bir yere koy."
            AlertType.LOW_BATTERY -> "Pil düşük: %${snap.levelPercent}" to
                "Şarj etmeyi unutma."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .build()
        nm.notify(ID_ALERT_BASE + type.ordinal, notification)
    }
}
