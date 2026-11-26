package com.voltix.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingDao {
    @Insert
    suspend fun insert(reading: Reading)

    @Query("SELECT * FROM readings WHERE time >= :from ORDER BY time ASC")
    fun since(from: Long): Flow<List<Reading>>

    @Query("SELECT * FROM readings WHERE time >= :from ORDER BY time ASC")
    suspend fun sinceOnce(from: Long): List<Reading>

    @Query("DELETE FROM readings WHERE time < :before")
    suspend fun deleteOlderThan(before: Long)

    @Query("DELETE FROM readings")
    suspend fun clear()
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: ChargeSession): Long

    @Update
    suspend fun update(session: ChargeSession)

    @Query("SELECT * FROM charge_sessions ORDER BY startTime DESC LIMIT 100")
    fun recent(): Flow<List<ChargeSession>>

    @Query("SELECT * FROM charge_sessions WHERE endTime IS NULL")
    suspend fun open(): List<ChargeSession>

    @Query("DELETE FROM charge_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM charge_sessions")
    suspend fun clear()
}

@Dao
interface ChargerTestDao {
    @Insert
    suspend fun insert(test: ChargerTest)

    @Query("SELECT * FROM charger_tests ORDER BY avgCurrentMa DESC")
    fun all(): Flow<List<ChargerTest>>

    @Query("DELETE FROM charger_tests WHERE id = :id")
    suspend fun delete(id: Long)
}
