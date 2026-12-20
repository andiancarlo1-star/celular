package com.chargelink.app.domain.repository

import com.chargelink.app.domain.model.ChargingSession
import kotlinx.coroutines.flow.Flow

interface ChargingRepository {
    val sessions: Flow<List<ChargingSession>>
    suspend fun getActiveSession(): ChargingSession?
    suspend fun insertSession(session: ChargingSession): Long
    suspend fun markThresholdReached(sessionId: Long)
    suspend fun endSession(session: ChargingSession)
    suspend fun deleteSession(session: ChargingSession)
    suspend fun clearHistory()
}
