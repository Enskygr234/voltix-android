package com.voltix.app

import android.app.Application
import android.content.Context
import com.voltix.app.data.SettingsStore
import com.voltix.app.data.db.VoltixDatabase
import com.voltix.app.service.BatteryMonitor
import com.voltix.app.service.Notifications

class VoltixApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
    }
}

/** Simple manual dependency container. */
class AppContainer(context: Context) {
    val db: VoltixDatabase = VoltixDatabase.create(context)
    val settings = SettingsStore(context)
    val monitor = BatteryMonitor(context, db, settings)
}
