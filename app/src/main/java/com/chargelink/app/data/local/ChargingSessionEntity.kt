package com.chargelink.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "charging_sessions")
data class ChargingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startTime: Long,
    val endTime: Long? = null,
    val startBattery: Int,
    val endBattery: Int? = null,
    val thresholdReached: Boolean = false,
    val chargerType: String = "UNKNOWN"
)
