package com.chargelink.app.pc

import com.chargelink.app.BuildConfig
import com.chargelink.app.util.ChargeLog
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

enum class PcLinkState {
    DISCONNECTED,
    SEARCHING,
    CONNECTED,
    UNAUTHORIZED
}

/**
 * Cliente WebSocket que conecta con el puente de la PC (chargelink_desktop.py).
 *
 * Al abrir la conexión envía una autenticación con el token compartido; si el
 * puente lo rechaza (close 1008) pasa a [PcLinkState.UNAUTHORIZED] y deja de
 * reconectar hasta que cambie el token. Mientras está conectado reenvía el
 * estado actual de la batería para que la PC lo muestre de inmediato.
 *
 * Solo hay un socket "actual" a la vez. Cada intento de conexión recibe un
 * número de generación; los eventos de sockets viejos (por ejemplo, uno que
 * se abrió con un token anterior) se ignoran y ese socket se cierra, así un
 * socket obsoleto nunca puede marcar como desconectado o no autorizado al
 * que sí funciona.
 */
class PcLinkClient(
    private val scope: CoroutineScope,
    private val onConnectedStatus: () -> JSONObject?
) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    private val lock = Any()
    private val enabled = AtomicBoolean(false)
    private val connected = AtomicBoolean(false)
    private val authFailed = AtomicBoolean(false)

    /** Socket actual (conectando o abierto); null si no hay ninguno. Protegido por [lock]. */
    private var webSocket: WebSocket? = null

    /** Generación del socket actual. Protegido por [lock]. */
    private var generation = 0L

    private var reconnectJob: Job? = null
    private var statusJob: Job? = null

    private val _state = MutableStateFlow(PcLinkState.DISCONNECTED)
    val state: StateFlow<PcLinkState> = _state.asStateFlow()

    private val _pcVersion = MutableStateFlow<String?>(null)
    val pcVersion: StateFlow<String?> = _pcVersion.asStateFlow()

    @Volatile
    private var host: String = ""

    @Volatile
    private var port: Int = DEFAULT_PORT

    @Volatile
    private var token: String = ""

    @Synchronized
    fun updateSettings(enabled: Boolean, host: String, port: Int, token: String) {
        val targetHost = host.trim()
        val targetToken = token.trim()
        val tokenChanged = targetToken != this.token
        val configChanged = targetHost != this.host || port != this.port || tokenChanged
        val wasEnabled = this.enabled.getAndSet(enabled)

        this.host = targetHost
        this.port = port
        this.token = targetToken

        if (tokenChanged) {
            authFailed.set(false)
        }

        if (!enabled || targetHost.isBlank()) {
            stopLoops()
            disconnect()
            _state.value = if (enabled) PcLinkState.SEARCHING else PcLinkState.DISCONNECTED
            return
        }

        // Misma configuración y ya funcionando: no reiniciar nada. Antes cada
        // cambio de ajustes relanzaba el bucle y abría un segundo socket.
        if (!configChanged && wasEnabled && reconnectJob?.isActive == true) {
            return
        }

        stopLoops()
        if (configChanged) {
            disconnect()
        }
        if (!connected.get()) {
            _state.value = PcLinkState.SEARCHING
        }
        reconnectJob = scope.launch { connectionLoop() }
        statusJob = scope.launch { statusLoop() }
    }

    fun send(message: JSONObject) {
        if (!enabled.get() || !connected.get()) return
        synchronized(lock) { webSocket }?.send(message.toString())
    }

    private fun stopLoops() {
        reconnectJob?.cancel()
        reconnectJob = null
        statusJob?.cancel()
        statusJob = null
    }

    private suspend fun connectionLoop() {
        while (coroutineContext.isActive && enabled.get() && !authFailed.get()) {
            connectIfIdle()
            delay(RECONNECT_DELAY_MS)
        }
    }

    /**
     * Reenvía el estado actual cada 30 s para que la ventana de la PC se
     * mantenga actualizada (porcentaje, temperatura, voltaje) aunque no haya
     * eventos de batería.
     */
    private suspend fun statusLoop() {
        while (coroutineContext.isActive && enabled.get()) {
            if (connected.get()) {
                onConnectedStatus()?.let { send(it) }
            }
            delay(STATUS_INTERVAL_MS)
        }
    }

    /** Abre un socket solo si no hay otro conectando o abierto. */
    private fun connectIfIdle() {
        val targetHost = host
        if (targetHost.isBlank()) return
        synchronized(lock) {
            if (webSocket != null) return
            val gen = ++generation
            val request = Request.Builder().url("ws://$targetHost:$port/").build()
            webSocket = httpClient.newWebSocket(request, SocketListener(gen))
        }
    }

    private fun disconnect() {
        val old = synchronized(lock) {
            generation++ // invalida los eventos del socket anterior
            webSocket.also { webSocket = null }
        }
        connected.set(false)
        old?.close(1000, "bye")
    }

    private fun isCurrent(gen: Long): Boolean = synchronized(lock) { gen == generation }

    /** Si [gen] sigue siendo el socket actual, lo suelta; devuelve si lo era. */
    private fun releaseIfCurrent(gen: Long): Boolean = synchronized(lock) {
        if (gen != generation) return false
        webSocket = null
        true
    }

    private fun sendAuth(webSocket: WebSocket) {
        if (token.isBlank()) {
            ChargeLog.w("PC link sin token")
        }
        webSocket.send(PcMessages.auth(token, BuildConfig.VERSION_NAME).toString())
        onConnectedStatus()?.let { msg -> webSocket.send(msg.toString()) }
    }

    private fun onSocketClosed(gen: Long, code: Int, reason: String) {
        if (!releaseIfCurrent(gen)) return // socket viejo: no toca el estado
        connected.set(false)
        _state.value = when {
            code == AUTH_REJECTED_CODE -> {
                authFailed.set(true)
                PcLinkState.UNAUTHORIZED
            }
            enabled.get() -> PcLinkState.SEARCHING
            else -> PcLinkState.DISCONNECTED
        }
        ChargeLog.i("PC link cerrado ($code): $reason")
    }

    private inner class SocketListener(private val gen: Long) : WebSocketListener() {

        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (!isCurrent(gen)) {
                webSocket.close(1000, "obsoleto")
                return
            }
            connected.set(true)
            ChargeLog.i("PC link abierto: $host:$port")
            sendAuth(webSocket)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (!isCurrent(gen)) return
            val obj = try {
                JSONObject(text)
            } catch (e: Exception) {
                null
            }
            if (obj?.optString("type") == "auth_ok") {
                _pcVersion.value = obj.optString("pc_version").ifBlank { null }
                _state.value = PcLinkState.CONNECTED
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            onSocketClosed(gen, code, reason)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            onSocketClosed(gen, code, reason)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (!releaseIfCurrent(gen)) return
            connected.set(false)
            if (enabled.get() && !authFailed.get()) {
                _state.value = PcLinkState.SEARCHING
            }
            ChargeLog.w("PC link fallo: ${t.message}")
        }
    }

    companion object {
        const val DEFAULT_PORT = 8765
        private const val RECONNECT_DELAY_MS = 5_000L
        private const val STATUS_INTERVAL_MS = 30_000L
        private const val AUTH_REJECTED_CODE = 1008
    }
}
