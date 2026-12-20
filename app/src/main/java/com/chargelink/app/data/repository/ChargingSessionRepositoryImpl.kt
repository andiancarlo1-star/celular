package com.chargelink.app.data.repository

import com.chargelink.app.data.local.ChargingSessionDao
import com.chargelink.app.data.local.ChargingSessionEntity
import com.chargelink.app.domain.model.ChargingSession
import com.chargelink.app.domain.repository.ChargingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChargingSessionRepositoryImpl(
    private val dao: ChargingSessionDao
) : ChargingRepository {

    override val sessions: Flow<List<ChargingSession>> = dao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun getActiveSession(): ChargingSession? = dao.getActive()?.toDomain()

    override suspend fun insertSession(session: ChargingSession): Long =
        dao.insert(session.toEntity())

    override suspend fun markThresholdReached(sessionId: Long) {
        dao.markThresholdReached(sessionId)
    }

    override suspend fun endSession(session: ChargingSession) {
        dao.update(session.toEntity())
    }

    override suspend fun deleteSession(session: ChargingSession) {
        dao.delete(session.toEntity())
    }

    override suspend fun clearHistory() {
        dao.clear()
    }

    private fun ChargingSessionEntity.toDomain(): ChargingSession = ChargingSession(
        id = id,
        startTime = startTime,
        endTime = endTime,
        startBattery = startBattery,
        endBattery = endBattery,
        thresholdReached = thresholdReached,
        chargerType = chargerType
    )

    private fun ChargingSession.toEntity(): ChargingSessionEntity = ChargingSessionEntity(
        id = id,
        startTime = startTime,
        endTime = endTime,
        startBattery = startBattery,
        endBattery = endBattery,
        thresholdReached = thresholdReached,
        chargerType = chargerType
    )
}
