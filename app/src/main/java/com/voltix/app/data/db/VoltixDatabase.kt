package com.voltix.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Reading::class, ChargeSession::class, ChargerTest::class],
    version = 1,
    exportSchema = false,
)
abstract class VoltixDatabase : RoomDatabase() {
    abstract fun readings(): ReadingDao
    abstract fun sessions(): SessionDao
    abstract fun chargerTests(): ChargerTestDao

    companion object {
        fun create(context: Context): VoltixDatabase =
            Room.databaseBuilder(context, VoltixDatabase::class.java, "voltix.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
