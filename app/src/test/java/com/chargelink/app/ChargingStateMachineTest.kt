package com.chargelink.app

import com.chargelink.app.domain.logic.ChargingEvent
import com.chargelink.app.domain.logic.ChargingStateMachine
import com.chargelink.app.domain.model.BatteryStatus
import com.chargelink.app.domain.model.ChargerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargingStateMachineTest {

    private var t = 0L
    private val machine = ChargingStateMachine()

    private fun charging(pct: Int): BatteryStatus = BatteryStatus(
        percentage = pct,
        isCharging = true,
        chargingType = ChargerType.AC,
        batteryTemperature = null,
        batteryVoltage = null,
        timestamp = ++t,
        isFull = pct >= 100
    )

    private fun disconnected(pct: Int): BatteryStatus = BatteryStatus(
        percentage = pct,
        isCharging = false,
        chargingType = ChargerType.UNKNOWN,
        batteryTemperature = null,
        batteryVoltage = null,
        timestamp = ++t,
        isFull = false
    )

    private fun feed(pct: Int, threshold: Int): List<ChargingEvent> =
        machine.onBatteryChanged(charging(pct), threshold)

    private fun countThresholds(events: List<ChargingEvent>): Int =
        events.count { it is ChargingEvent.ThresholdReached }

    private fun countProgress(events: List<ChargingEvent>): Int =
        events.count { it is ChargingEvent.ProgressReached }

    private fun progressMilestones(events: List<ChargingEvent>): List<Int> =
        events.filterIsInstance<ChargingEvent.ProgressReached>().map { it.battery }

    @Test
    fun `inicia sesion al conectar`() {
        val events = feed(25, 100)
        assertEquals(1, events.size)
        assertTrue(events[0] is ChargingEvent.SessionStarted)
        val started = events[0] as ChargingEvent.SessionStarted
        assertEquals(25, started.session.startBattery)
        assertTrue(machine.chargingActive)
    }

    @Test
    fun `25 a 80 notifica una sola vez`() {
        var total = 0
        for (pct in intArrayOf(25, 50, 70, 79, 80, 80, 80)) {
            total += countThresholds(feed(pct, 80))
        }
        assertEquals(1, total)
        assertTrue(machine.thresholdNotified)
    }

    @Test
    fun `79 a 80 notifica al cruzar el umbral`() {
        assertEquals(0, countThresholds(feed(79, 80)))
        assertEquals(1, countThresholds(feed(80, 80)))
    }

    @Test
    fun `99 a 100 notifica y 100 repetido no duplica`() {
        assertEquals(0, countThresholds(feed(99, 100)))
        assertEquals(1, countThresholds(feed(100, 100)))
        assertEquals(0, countThresholds(feed(100, 100)))
        assertEquals(0, countThresholds(feed(100, 100)))
    }

    @Test
    fun `quedarse en 100 no vuelve a notificar`() {
        feed(80, 100)
        assertEquals(0, countThresholds(feed(99, 100)))
        assertEquals(1, countThresholds(feed(100, 100)))
        assertEquals(0, countThresholds(feed(100, 100)))
        assertEquals(0, countThresholds(feed(100, 100)))
    }

    @Test
    fun `desconectar cierra sesion y reconectar permite notificar de nuevo`() {
        var thresholds = countThresholds(feed(100, 100))
        assertEquals(1, thresholds)

        val endEvents = machine.onBatteryChanged(disconnected(100), 100)
        assertEquals(1, endEvents.size)
        assertTrue(endEvents[0] is ChargingEvent.SessionEnded)
        val ended = endEvents[0] as ChargingEvent.SessionEnded
        assertEquals(100, ended.session.endBattery)
        assertTrue(ended.session.thresholdReached)
        assertFalse(machine.chargingActive)

        val newThresholds = countThresholds(feed(100, 100))
        assertEquals(1, newThresholds)
    }

    @Test
    fun `reconexion crea una nueva sesion`() {
        feed(30, 100)
        machine.onBatteryChanged(disconnected(45), 100)
        val events = feed(46, 100)
        assertTrue(events[0] is ChargingEvent.SessionStarted)
        val started = events[0] as ChargingEvent.SessionStarted
        assertEquals(46, started.session.startBattery)
        assertFalse(started.session.thresholdReached)
    }

    @Test
    fun `restaurar estado no reintroduce umbral notificado`() {
        machine.restore(chargingActive = true, thresholdNotified = true, session = null)
        assertEquals(0, countThresholds(feed(100, 100)))
    }

    @Test
    fun `si la sesion continua y no se reinicia no hay doble sesion`() {
        val first = feed(10, 100)
        val second = feed(20, 100)
        assertEquals(1, first.size)
        assertTrue(first[0] is ChargingEvent.SessionStarted)
        assertTrue(second.none { it is ChargingEvent.SessionStarted })
    }

    @Test
    fun `avance cada 10 por ciento emite un hito por cada decena`() {
        val all = mutableListOf<ChargingEvent>()
        for (pct in intArrayOf(25, 35, 45, 55, 65, 75, 85, 95, 100)) {
            all += feed(pct, 100)
        }
        assertEquals(listOf(30, 40, 50, 60, 70, 80, 90, 100), progressMilestones(all))
    }

    @Test
    fun `no notifica un hito repetido al volver a pasar por la misma decena`() {
        feed(45, 100)
        val firstHit = progressMilestones(feed(50, 100))
        val repeated = progressMilestones(feed(48, 100))
        assertEquals(listOf(50), firstHit)
        assertTrue(repeated.isEmpty())
        assertEquals(listOf(60), progressMilestones(feed(60, 100)))
    }

    @Test
    fun `emite varios hitos de golpe si la bateria sube varios 10 por ciento`() {
        feed(35, 100)
        assertEquals(listOf(40, 50, 60), progressMilestones(feed(63, 100)))
    }

    @Test
    fun `al desconectar se reinicia el progreso y al reconectar vuelve a avisar`() {
        feed(45, 100)
        assertEquals(listOf(50), progressMilestones(feed(52, 100)))
        machine.onBatteryChanged(disconnected(52), 100)
        feed(53, 100)
        assertEquals(listOf(60), progressMilestones(feed(61, 100)))
    }
}
