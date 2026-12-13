package com.findx9pro.telemetry.core.export

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight optional LAN HTTP JSON telemetry server (port 8765, disabled by default).
 * Allows inspecting live PLG110 hardware telemetry from a PC browser on the same Wi-Fi network.
 */
@Singleton
class LanTelemetryServer @Inject constructor() {

    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null

    @Volatile
    var latestJsonPayload: String = "{\"status\":\"waiting\"}"

    fun start(scope: CoroutineScope, port: Int = 8765): String? {
        if (serverJob?.isActive == true) return localUrl(port)
        return try {
            val socket = ServerSocket(port)
            serverSocket = socket
            serverJob = scope.launch(Dispatchers.IO) {
                while (isActive && !socket.isClosed) {
                    try {
                        val client = socket.accept()
                        client.soTimeout = 2000
                        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                        val reqLine = reader.readLine() ?: ""
                        val isJson = reqLine.contains("/api/telemetry")
                        val body = if (isJson) {
                            latestJsonPayload
                        } else {
                            """
                            <!DOCTYPE html>
                            <html><head><meta charset="utf-8"><title>Find X9 Pro LAN Telemetry</title>
                            <style>body{font-family:-apple-system,sans-serif;background:#F2F2F7;padding:24px;}pre{background:#fff;padding:18px;border-radius:16px;font-variant-numeric:tabular-nums;}</style>
                            </head><body><h2>Find X9 Pro (PLG110) 局域网实时遥测</h2><pre id="out">Loading...</pre>
                            <script>setInterval(()=>fetch('/api/telemetry').then(r=>r.text()).then(t=>document.getElementById('out').textContent=t),1000);</script>
                            </body></html>
                            """.trimIndent()
                        }
                        val contentType = if (isJson) "application/json; charset=utf-8" else "text/html; charset=utf-8"
                        val bytes = body.toByteArray(Charsets.UTF_8)
                        val header = "HTTP/1.1 200 OK\r\nContent-Type: $contentType\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                        client.getOutputStream().apply {
                            write(header.toByteArray(Charsets.UTF_8))
                            write(bytes)
                            flush()
                        }
                        client.close()
                    } catch (_: Throwable) { }
                }
            }
            localUrl(port)
        } catch (_: Throwable) {
            null
        }
    }

    fun stop() {
        serverJob?.cancel()
        serverJob = null
        try {
            serverSocket?.close()
        } catch (_: Throwable) { }
        serverSocket = null
    }

    private fun localUrl(port: Int): String {
        val ip = getLocalIpv4() ?: "127.0.0.1"
        return "http://$ip:$port"
    }

    private fun getLocalIpv4(): String? {
        return try {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val ni = ifaces.nextElement()
                if (!ni.isUp || ni.isLoopback) continue
                val addrs = ni.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }
}
