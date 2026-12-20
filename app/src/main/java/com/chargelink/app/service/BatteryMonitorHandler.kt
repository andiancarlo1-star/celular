package com.chargelink.app.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.chargelink.app.domain.logic.ChargeRateEstimator
import com.chargelink.app.domain.logic.ChargeSample
import com.chargelink.app.domain.logic.ChargingEvent
import com.chargelink.app.domain.logic.ChargingStateMachine
import com.chargelink.app.domain.logic.LowBatteryTracker
import com.chargelink.app.domain.logic.QuietHours
import com.chargelink.app.domain.model.AppSettings
import com.chargelink.app.domain.repository.BatteryRepository
import com.chargelink.app.domain.repository.ChargingRepository
import com.chargelink.app.domain.repository.SettingsRepository
import com.chargelink.app.notification.NotificationHelper
import com.chargelink.app.pc.PcDiscovery
import com.chargelink.app.pc.PcLinkClient
import com.chargelink.app.pc.PcLinkState
import com.chargelink.app.pc.PcMessages
import com.chargelink.app.util.BatteryIntentParser
import com.chargelink.app.util.ChargeController
import com.chargelink.app.util.ChargeLog
import com.chargelink.app.util.DeviceInfo
import com.chargelink.app.widget.BatteryWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Orquesta toda la lógica de monitorización de batería. Lo usan tanto
 * [BatteryReceiver] (cuando la app está cerrada) como [BatteryMonitorService].
 *
 * Es la única pieza que muta la máquina de estados y la base de datos, por lo
 * que las notificaciones duplicadas se evitan de forma centralizada.
 */
class BatteryMonitorHandler(
    private val batteryRepository: BatteryRepository,
    private val chargingRepository: ChargingRepository,
    private val settingsRepository: SettingsRepository,
    private val notificationHelper: NotificationHelper
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val machine = ChargingStateMachine()
    private val initialized = AtomicBoolean(false)

    private val pcLink = PcLinkClient(
        scope = scope,
        onConnectedStatus = {
            PcMessages.status(batteryRepository.batteryStatus.value, DeviceInfo.deviceName)
        }
    )

    @Volatile
    private var appContext: Context? = null

    private var pcDiscovery: PcDiscovery? = null

    @Volatile
    private var pcHost: String = ""

    @Volatile
    private var pcPort: Int = PcLinkClient.DEFAULT_PORT

    @Volatile
    private var pcToken: String = ""

    val pcLinkState: StateFlow<PcLinkState> = pcLink.state

    /** Versión de ChargeLink Desktop informada por la PC al conectar (null si no la envía). */
    val pcVersion: StateFlow<String?> = pcLink.pcVersion

    private val _chargeEstimateMinutes = MutableStateFlow<Int?>(null)
    val chargeEstimateMinutes: StateFlow<Int?> = _chargeEstimateMinutes.asStateFlow()

    private val chargeSamples = mutableListOf<ChargeSample>()

    @Volatile
    private var thresholdPercent: Int = 100

    @Volatile
    private var alertsEnabled: Boolean = true

    @Volatile
    private var soundEnabled: Boolean = true

    @Volatile
    private var vibrationEnabled: Boolean = true

    @Volatile
    private var progressNotificationsEnabled: Boolean = true

    @Volatile
    private var showNotification: Boolean = true

    @Volatile
    private var autoStopEnabled: Boolean = false

    @Volatile
    private var quietHoursEnabled: Boolean = false

    @Volatile
    private var quietStartMinute: Int = 1320

    @Volatile
    private var quietEndMinute: Int = 420

    @Volatile
    private var lowBatteryEnabled: Boolean = true

    @Volatile
    private var lowBatteryPercent: Int = 20

    fun initialize(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        appContext = context.applicationContext
        scope.launch {
            try {
                val settings = settingsRepository.settings.first()
                applySettings(settings)
                val active = chargingRepository.getActiveSession()
                machine.restore(
                    chargingActive = active != null,
                    thresholdNotified = active?.thresholdReached ?: false,
                    session = active
                )
                if (active != null) {
                    ChargeLog.i("Charging session restored (id=${active.id})")
                }
            } catch (t: Throwable) {
                ChargeLog.e("init failed", t)
            }
        }
        refresh(context)
    }

    fun refresh(context: Context) {
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (sticky != null) {
            handleBatteryChanged(sticky)
        }
    }

    fun onSettingsChanged(settings: AppSettings) {
        applySettings(settings)
    }

    private fun applySettings(settings: AppSettings) {
        thresholdPercent = settings.thresholdPercent
        alertsEnabled = settings.alertsEnabled
        soundEnabled = settings.soundEnabled
        vibrationEnabled = settings.vibrationEnabled
        progressNotificationsEnabled = settings.progressNotificationsEnabled
        showNotification = settings.showNotification
        autoStopEnabled = settings.autoStopEnabled
        quietHoursEnabled = settings.quietHoursEnabled
        quietStartMinute = settings.quietStartMinute
        quietEndMinute = settings.quietEndMinute
        lowBatteryEnabled = settings.lowBatteryEnabled
        lowBatteryPercent = settings.lowBatteryPercent
        pcHost = settings.pcHost
        pcPort = settings.pcPort
        pcToken = settings.pcToken
        pcLink.updateSettings(
            settings.pcLinkEnabled,
            settings.pcHost,
            settings.pcPort,
            settings.pcToken
        )
        if (settings.pcLinkEnabled) {
            startDiscovery()
        } else {
            stopDiscovery()
        }
    }

    private fun startDiscovery() {
        if (pcDiscovery == null) {
            val ctx = appContext ?: return
            pcDiscovery = PcDiscovery(ctx) { host, port, token ->
                if (host != pcHost || port != pcPort || token != pcToken) {
                    pcHost = host
                    pcPort = port
                    pcToken = token
                    scope.launch {
                        try {
                            settingsRepository.setPcHost(host)
                            settingsRepository.setPcPort(port)
                            settingsRepository.setPcToken(token)
                            settingsRepository.setPcLinkEnabled(true)
                            ChargeLog.i("PC auto-detectada guardada: $host:$port")
                        } catch (t: Throwable) {
                            ChargeLog.w("no se pudo guardar PC detectada", t)
                        }
                    }
                    pcLink.updateSettings(true, host, port, token)
                }
            }
        }
        pcDiscovery?.start()
    }

    private fun stopDiscovery() {
        pcDiscovery?.stop()
    }

    private val quietActive: Boolean
        get() = QuietHours.shouldSuppress(
            nowMillis = System.currentTimeMillis(),
            enabled = quietHoursEnabled,
            startMinute = quietStartMinute,
            endMinute = quietEndMinute
        )

    private fun recordChargeSamples(status: com.chargelink.app.domain.model.BatteryStatus) {
        if (!status.isCharging) {
            chargeSamples.clear()
            _chargeEstimateMinutes.value = null
            return
        }
        val last = chargeSamples.lastOrNull()
        if (last != null && status.timestamp - last.timestamp < SAMPLE_MIN_GAP_MS) return
        chargeSamples.add(ChargeSample(status.timestamp, status.percentage))
        if (chargeSamples.size > MAX_SAMPLES) {
            chargeSamples.removeAt(0)
        }
        val rate = ChargeRateEstimator.ratePercentPerMinute(chargeSamples)
        val estimate = rate?.let {
            ChargeRateEstimator.minutesToTarget(status.percentage, thresholdPercent, it)
        }
        _chargeEstimateMinutes.value = estimate
    }

    fun handleBatteryChanged(intent: Intent) {
        scope.launch {
            try {
                process(intent)
            } catch (t: Throwable) {
                ChargeLog.e("process battery event failed", t)
            }
        }
    }

    private suspend fun process(intent: Intent) {
        val status = BatteryIntentParser.parse(intent) ?: return
        batteryRepository.updateStatus(status)
        appContext?.let { BatteryWidgetProvider.pushUpdate(it, status) }

        mutex.withLock {
            checkLowBattery(status)
            recordChargeSamples(status)
            val events = machine.onBatteryChanged(status, thresholdPercent)
            for (event in events) {
                when (event) {
                    is ChargingEvent.SessionStarted -> {
                        ChargeLog.i("Battery changed: ${status.percentage}%")
                        ChargeLog.i("Charging: true")
                        ChargeLog.i("Charger: ${status.chargingType.name}")
                        ChargeLog.i("Charging session started")
                        resumeChargingAfterCut()
                        if (!quietActive) {
                            pcLink.send(PcMessages.sessionStarted(status.percentage))
                        }
                        val id = chargingRepository.insertSession(event.session)
                        machine.attachSessionId(id)
                    }

                    is ChargingEvent.ThresholdReached -> {
                        ChargeLog.i("Battery changed: ${status.percentage}%")
                        ChargeLog.i("Threshold: ${thresholdPercent}%")
                        ChargeLog.i("Notification sent")
                        if (alertsEnabled && showNotification && !quietActive) {
                            notificationHelper.sendThresholdNotification(
                                deviceName = DeviceInfo.deviceName,
                                percent = event.battery,
                                sound = soundEnabled,
                                vibration = vibrationEnabled
                            )
                            pcLink.send(
                                if (event.battery >= 100) {
                                    PcMessages.full(event.battery)
                                } else {
                                    PcMessages.threshold(event.battery)
                                }
                            )
                        }
                        event.session.id.takeIf { it > 0 }?.let { id ->
                            chargingRepository.markThresholdReached(id)
                        }
                        if (autoStopEnabled) {
                            performAutoStop(event.battery)
                        }
                    }

                    is ChargingEvent.ProgressReached -> {
                        ChargeLog.i("Battery changed: ${status.percentage}%")
                        ChargeLog.i("Progress milestone: ${event.battery}%")
                        if (alertsEnabled && showNotification && progressNotificationsEnabled && !quietActive) {
                            notificationHelper.sendProgressNotification(
                                deviceName = DeviceInfo.deviceName,
                                percent = event.battery
                            )
                            pcLink.send(PcMessages.progress(event.battery))
                        }
                    }

                    is ChargingEvent.SessionEnded -> {
                        ChargeLog.i("Battery changed: ${status.percentage}%")
                        ChargeLog.i("Charging: false")
                        ChargeLog.i("Charging session ended")
                        if (!quietActive) {
                            pcLink.send(PcMessages.sessionEnded(status.percentage))
                        }
                        chargingRepository.endSession(event.session)
                    }
                }
            }
        }
    }

    /**
     * Aviso de batería baja (umbral configurable + crítico al 10 %), en el
     * teléfono y en la PC. El último nivel avisado se guarda en
     * SharedPreferences para no repetir el aviso si el sistema reinicia el
     * proceso. En horario silencioso no se avisa ni se marca como avisado, así
     * que el aviso llega al terminar la franja si la batería sigue baja.
     */
    private fun checkLowBattery(status: com.chargelink.app.domain.model.BatteryStatus) {
        val ctx = appContext ?: return
        val prefs = ctx.getSharedPreferences(LOW_BATTERY_PREFS, Context.MODE_PRIVATE)
        val stored = prefs.getInt(KEY_LOW_NOTIFIED, -1).takeIf { it >= 0 }
        val result = LowBatteryTracker.evaluate(
            percent = status.percentage,
            charging = status.isCharging,
            threshold = lowBatteryPercent,
            notifiedLevel = stored
        )
        val alert = result.alert
        if (alert != null) {
            if (!lowBatteryEnabled || !alertsEnabled || !showNotification || quietActive) return
            ChargeLog.i("Batería baja: ${alert.percent}% (nivel ${alert.level}, crítico=${alert.critical})")
            notificationHelper.sendLowBatteryNotification(
                deviceName = DeviceInfo.deviceName,
                percent = alert.percent,
                critical = alert.critical,
                sound = soundEnabled,
                vibration = vibrationEnabled
            )
            pcLink.send(PcMessages.lowBattery(alert.percent, alert.critical))
        }
        if (result.notifiedLevel != stored) {
            prefs.edit().putInt(KEY_LOW_NOTIFIED, result.notifiedLevel ?: -1).apply()
        }
    }

    /**
     * Intenta cortar la corriente vía root (sysfs). Si falla, avisa al usuario
     * para que desconecte el cargador y siempre avisa a la PC (que puede cortar
     * un enchufe externo en el futuro).
     */
    private suspend fun performAutoStop(percent: Int) {
        val result = withContext(Dispatchers.IO) { ChargeController.stopCharging() }
        val actuallyStopped = result == ChargeController.CutResult.Cut
        ChargeLog.i("ChargeController: resultado auto-stop = $result")
        pcLink.send(PcMessages.cutPower(percent, actuallyStopped))
        if (alertsEnabled && showNotification && !quietActive) {
            notificationHelper.sendAutoStopNotification(
                deviceName = DeviceInfo.deviceName,
                percent = percent,
                actuallyStopped = actuallyStopped
            )
        }
    }

    /**
     * Al conectar un cargador, restaura el nodo sysfs si antes se había cortado
     * la carga, para que el dispositivo vuelva a cargar correctamente.
     */
    private suspend fun resumeChargingAfterCut() {
        if (!ChargeController.isCutActive()) return
        withContext(Dispatchers.IO) { ChargeController.resumeCharging() }
    }

    private companion object {
        const val SAMPLE_MIN_GAP_MS = 15_000L
        const val MAX_SAMPLES = 20
        const val LOW_BATTERY_PREFS = "chargelink_low_battery"
        const val KEY_LOW_NOTIFIED = "notified_level"
    }
}
