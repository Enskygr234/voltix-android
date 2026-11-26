package com.voltix.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.voltix.app.VoltixApp

/** Restarts monitoring after the phone reboots or the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val app = context.applicationContext as VoltixApp
        if (app.container.settings.value.serviceEnabled) {
            MonitorService.start(context)
        }
    }
}
