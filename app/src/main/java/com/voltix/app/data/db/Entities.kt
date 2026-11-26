package com.voltix.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A battery measurement recorded once a minute. */
@Entity(tableName = "readings", indices = [Index("time")])
data class Reading(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val level: Int,
    val currentMa: Double?,
    val voltageMv: Int,
    val temperatureC: Double,
    val charging: Boolean,
    val plugged: Boolean,
    val screenOn: Boolean,
)

/** From plugging in to unplugging. endTime == null means the session is still in progress. */
@Entity(tableName = "charge_sessions", indices = [Index("startTime")])
data class ChargeSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTime: Long,
    val endTime: Long?,
    val lastUpdate: Long,
    val startLevel: Int,
    val endLevel: Int,
    val mahAdded: Double,
    val avgCurrentMa: Double,
    val maxTemperatureC: Double,
)

/** Result of a charger/cable speed test. */
@Entity(tableName = "charger_tests")
data class ChargerTest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val name: String,
    val avgCurrentMa: Double,
    val maxCurrentMa: Double,
    val avgWatts: Double,
    val durationSec: Int,
)
