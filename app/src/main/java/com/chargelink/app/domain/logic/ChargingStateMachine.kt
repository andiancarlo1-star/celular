package com.chargelink.app.domain.logic

import com.chargelink.app.domain.model.BatteryStatus
import com.chargelink.app.domain.model.ChargingSession
import com.chargelink.app.domain.model.ChargerType

/**
 * Máquina de estados pura que detecta inicio/fin de sesión de carga y evita
 * notificaciones duplicadas dentro del mismo ciclo de carga.
 *
 * Reglas:
 *  - Al conectar: inicia sesión.
 *  - Mientras carga: si alcanza el umbral, emite [ChargingEvent.ThresholdReached]
 *    una sola vez por sesión.
 *  - Mientras carga: al cruzar cada 10 % (10, 20, … 100) emite
 *    [ChargingEvent.ProgressReached] para ir avisando el avance.
 *  - Al desconectar: cierra la sesión. Una nueva conexión inicia una nueva sesión
 *    (permitiendo volver a notificar).
 */
class ChargingStateMachine {

    var chargingActive: Boolean = false
        private set

    var thresholdNotified: Boolean = false
        private set

    var lastProgressMilestone: Int? = null
        private set

    var session: ChargingSession? = null
        private set

    fun restore(chargingActive: Boolean, thresholdNotified: Boolean, session: ChargingSession?) {
        this.chargingActive = chargingActive
        this.thresholdNotified = thresholdNotified
        this.session = session
        this.lastProgressMilestone = session?.let { (it.startBattery / 10) * 10 }
    }

    fun attachSessionId(id: Long) {
        session = session?.copy(id = id)
    }

    fun onBatteryChanged(status: BatteryStatus, thresholdPercent: Int): List<ChargingEvent> {
        val events = mutableListOf<ChargingEvent>()
        val nowCharging = status.isCharging

        when {
            // Conectado -> inicia una nueva sesión de carga
            nowCharging && !chargingActive -> {
                chargingActive = true
                thresholdNotified = false
                val newSession = ChargingSession(
                    startTime = status.timestamp,
                    startBattery = status.percentage,
                    chargerType = status.chargingType.name
                )
                session = newSession
                lastProgressMilestone = (newSession.startBattery / 10) * 10
                events += ChargingEvent.SessionStarted(newSession)
                // Si ya está en/sobre el umbral al conectar, notificar de inmediato
                if (status.percentage >= thresholdPercent) {
                    thresholdNotified = true
                    events += ChargingEvent.ThresholdReached(newSession, status.percentage)
                }
            }

            // Ya cargando -> comprobar umbral
            nowCharging && chargingActive -> {
                val current = session ?: ChargingSession(
                    startTime = status.timestamp,
                    startBattery = status.percentage,
                    chargerType = status.chargingType.name
                ).also {
                    session = it
                    lastProgressMilestone = (it.startBattery / 10) * 10
                    events += ChargingEvent.SessionStarted(it)
                }
                if (!thresholdNotified && status.percentage >= thresholdPercent) {
                    thresholdNotified = true
                    events += ChargingEvent.ThresholdReached(current, status.percentage)
                }
            }

            // Desconectado con sesión abierta -> cerrar sesión
            !nowCharging && chargingActive -> {
                chargingActive = false
                val ended = (session ?: ChargingSession(
                    startTime = status.timestamp,
                    startBattery = status.percentage,
                    chargerType = ChargerType.UNKNOWN.name
                )).copy(
                    endTime = status.timestamp,
                    endBattery = status.percentage,
                    thresholdReached = thresholdNotified
                )
                session = null
                lastProgressMilestone = null
                events += ChargingEvent.SessionEnded(ended)
            }
        }

        if (nowCharging) {
            val activeSession = session
            if (activeSession != null) {
                emitProgressMilestones(events, activeSession, status.percentage)
            }
        }

        return events
    }

    private fun emitProgressMilestones(
        events: MutableList<ChargingEvent>,
        session: ChargingSession,
        percentage: Int
    ) {
        if (lastProgressMilestone == null) {
            lastProgressMilestone = (session.startBattery / 10) * 10
        }
        var next = lastProgressMilestone!! + 10
        val max = percentage.coerceIn(0, 100)
        while (next <= max) {
            events += ChargingEvent.ProgressReached(session, next)
            lastProgressMilestone = next
            next += 10
        }
    }
}
