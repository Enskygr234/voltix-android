package com.voltix.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.voltix.app.VoltixApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps monitoring when the app is closed.
 * Shows a live battery notification in the status bar.
 */
class MonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val monitor = (application as VoltixApp).container.monitor
        ServiceCompat.startForeground(
            this,
            Notifications.ID_MONITOR,
            Notifications.monitorNotification(this, monitor.state.value),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        monitor.start()

        scope.launch {
            var lastText = ""
            var lastTime = 0L
            monitor.state.collect { state ->
                val text = Notifications.monitorText(state).toString()
                val now = System.currentTimeMillis()
                if (text != lastText && now - lastTime >= 3_000) {
                    lastText = text
                    lastTime = now
                    Notifications.updateMonitor(this@MonitorService, state)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, MonitorService::class.java))
            } catch (t: Throwable) {
                // Android 12+ may not allow starting from the background; it starts when the app opens.
                Log.w("MonitorService", "start failed", t)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitorService::class.java))
        }
    }
}
