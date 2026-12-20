package com.chargelink.app.pc

import android.content.Context
import android.net.wifi.WifiManager
import com.chargelink.app.util.ChargeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.SocketTimeoutException
import kotlin.coroutines.coroutineContext

/**
 * Auto-deteccion de la PC: escucha los anuncios UDP broadcast que emite
 * chargelink_bridge.py ("app": "chargelink") y notifica con su IP y puerto
 * para conectar sin escribir la IP a mano.
 */
class PcDiscovery(
    context: Context,
    private val onDiscovered: (host: String, port: Int, token: String) -> Unit
) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var socket: DatagramSocket? = null
    private var job: Job? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    fun start() {
        if (job != null) return
        val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        multicastLock = wifi?.createMulticastLock("chargelink_discovery")?.apply {
            setReferenceCounted(false)
            acquire()
        }
        job = scope.launch {
            val sock = try {
                DatagramSocket(DISCOVERY_PORT)
            } catch (e: Exception) {
                ChargeLog.w("discovery bind: ${e.message}")
                return@launch
            }
            socket = sock
            val buffer = ByteArray(1024)
            while (coroutineContext.isActive) {
                try {
                    sock.soTimeout = 1500
                    val packet = DatagramPacket(buffer, buffer.size)
                    sock.receive(packet)
                    val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val obj = try {
                        JSONObject(text)
                    } catch (e: Exception) {
                        null
                    } ?: continue
                    if (obj.optString("app") == "chargelink") {
                        val host = obj.optString("ip")
                        val port = obj.optInt("port", PcLinkClient.DEFAULT_PORT)
                        val token = obj.optString("token")
                        if (host.isNotBlank() && host != "127.0.0.1") {
                            ChargeLog.i("PC auto-detectada: $host:$port")
                            onDiscovered(host, port, token)
                        }
                    }
                } catch (e: SocketTimeoutException) {
                    // sin anuncio en esta pasada
                } catch (e: Exception) {
                    if (coroutineContext.isActive) {
                        ChargeLog.w("discovery error: ${e.message}")
                    }
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
        try {
            multicastLock?.release()
        } catch (_: Exception) {
        }
        multicastLock = null
    }

    companion object {
        const val DISCOVERY_PORT = 8766
    }
}
