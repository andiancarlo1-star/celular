package com.chargelink.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChargingSessionDao {

    @Query("SELECT * FROM charging_sessions ORDER BY startTime DESC")
    fun observeAll(): Flow<List<ChargingSessionEntity>>

    @Query("SELECT * FROM charging_sessions WHERE endTime IS NULL LIMIT 1")
    suspend fun getActive(): ChargingSessionEntity?

    @Insert
    suspend fun insert(session: ChargingSessionEntity): Long

    @Update
    suspend fun update(session: ChargingSessionEntity)

    @Query("UPDATE charging_sessions SET thresholdReached = 1 WHERE id = :id")
    suspend fun markThresholdReached(id: Long)

    @Delete
    suspend fun delete(session: ChargingSessionEntity)

    @Query("DELETE FROM charging_sessions")
    suspend fun clear()
}
