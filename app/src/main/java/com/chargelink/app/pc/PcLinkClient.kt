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
 * Cliente WebSocket que conecta con el puente de la PC (chargelink_bridge.py).
 *
 * Al abrir la conexión envía una autenticación con el token compartido; si el
 * puente lo rechaza (close 1008) pasa a [PcLinkState.UNAUTHORIZED] y deja de
 * reconectar hasta que cambie el token. Mientras está conectado envía un ping
 * periódico para mantener viva la conexión y reenvía el estado actual de la
 * batería para que la PC lo muestre de inmediato.
 */
class PcLinkClient(
    private val scope: CoroutineScope,
    private val onConnectedStatus: () -> JSONObject?
) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    private val enabled = AtomicBoolean(false)
    private val connected = AtomicBoolean(false)
    private val authFailed = AtomicBoolean(false)
    private var webSocket: WebSocket? = null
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

    fun updateSettings(enabled: Boolean, host: String, port: Int, token: String) {
        val targetHost = host.trim()
        val targetToken = token.trim()
        val tokenChanged = targetToken != this.token
        val configChanged = targetHost != this.host ||
            port != this.port ||
            tokenChanged

        this.enabled.set(enabled)
        this.host = targetHost
        this.port = port
        this.token = targetToken

        if (tokenChanged) {
            authFailed.set(false)
        }

        reconnectJob?.cancel()
        reconnectJob = null
        statusJob?.cancel()
        statusJob = null

        if (!enabled || targetHost.isBlank()) {
            disconnect()
            _state.value = if (enabled) PcLinkState.SEARCHING else PcLinkState.DISCONNECTED
            return
        }

        if (configChanged) {
            disconnect()
        }

        _state.value = PcLinkState.SEARCHING
        reconnectJob = scope.launch { connectionLoop() }
        statusJob = scope.launch { statusLoop() }
    }

    fun send(message: JSONObject) {
        if (!enabled.get() || !connected.get()) return
        webSocket?.send(message.toString())
    }

    private suspend fun connectionLoop() {
        while (coroutineContext.isActive && enabled.get() && !authFailed.get()) {
            if (!connected.get()) {
                connect(host, port)
            }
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
                onConnectedStatus()?.let { msg ->
                    webSocket?.let { ws -> ws.send(msg.toString()) }
                }
            }
            delay(STATUS_INTERVAL_MS)
        }
    }

    private fun connect(host: String, port: Int) {
        if (host.isBlank()) return
        val request = Request.Builder()
            .url("ws://$host:$port/")
            .build()
        webSocket = httpClient.newWebSocket(request, listener)
    }

    private fun disconnect() {
        connected.set(false)
        webSocket?.close(1000, "bye")
        webSocket = null
    }

    private fun sendAuth(webSocket: WebSocket) {
        if (token.isBlank()) {
            ChargeLog.w("PC link sin token")
        }
        webSocket.send(PcMessages.auth(token, BuildConfig.VERSION_NAME).toString())
        onConnectedStatus()?.let { msg ->
            webSocket.send(msg.toString())
        }
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            connected.set(true)
            ChargeLog.i("PC link abierto: $host:$port")
            sendAuth(webSocket)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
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
            connected.set(false)
            if (code == AUTH_REJECTED_CODE) {
                authFailed.set(true)
                _state.value = PcLinkState.UNAUTHORIZED
            } else if (enabled.get()) {
                _state.value = PcLinkState.SEARCHING
            } else {
                _state.value = PcLinkState.DISCONNECTED
            }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            connected.set(false)
            if (code == AUTH_REJECTED_CODE) {
                authFailed.set(true)
                _state.value = PcLinkState.UNAUTHORIZED
            } else if (enabled.get()) {
                _state.value = PcLinkState.SEARCHING
            } else {
                _state.value = PcLinkState.DISCONNECTED
            }
            ChargeLog.i("PC link cerrado ($code): $reason")
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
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
