package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import com.example.data.model.SyncProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket

data class DiscoveredDevice(
    val host: String,
    val port: Int,
    val protocol: SyncProtocol,
    val latencyMs: Long
)

/**
 * Real LAN subnet scanner probing ports 502 (Modbus TCP), 8899 (DTU transparent TCP),
 * and 80 (local HTTP/ESPHome JSON bridge) on the device's active Wi-Fi / LAN subnet.
 */
class LanDeviceScanner {

    suspend fun scanLocalSubnet(
        context: Context,
        onProgress: (Float) -> Unit = {}
    ): List<DiscoveredDevice> = withContext(Dispatchers.IO) {
        val localIp = findLocalIpv4(context) ?: return@withContext emptyList()
        val prefix = localIp.substringBeforeLast(".")
        val ports = listOf(
            502 to SyncProtocol.MODBUS_TCP,
            8899 to SyncProtocol.DTU_RTU_OVER_TCP,
            80 to SyncProtocol.HTTP_JSON_API
        )

        val semaphore = Semaphore(28)
        val total = 254
        var completed = 0
        val found = mutableListOf<DiscoveredDevice>()

        coroutineScope {
            (1..total).map { hostOctet ->
                async {
                    val candidate = "$prefix.$hostOctet"
                    if (candidate == localIp) {
                        synchronized(found) { completed++ }
                        return@async
                    }
                    semaphore.withPermit {
                        for ((port, proto) in ports) {
                            val start = System.currentTimeMillis()
                            val open = runCatching {
                                Socket().use { socket ->
                                    socket.connect(InetSocketAddress(candidate, port), 180)
                                    true
                                }
                            }.getOrDefault(false)
                            if (open) {
                                val latency = System.currentTimeMillis() - start
                                synchronized(found) {
                                    found.add(DiscoveredDevice(candidate, port, proto, latency))
                                }
                            }
                        }
                    }
                    val pct = synchronized(found) {
                        completed++
                        completed.toFloat() / total.toFloat()
                    }
                    onProgress(pct)
                }
            }.awaitAll()
        }

        found.sortedWith(compareBy({ it.port }, { it.latencyMs }))
    }

    private fun findLocalIpv4(context: Context): String? {
        runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            val linkProps = cm?.getLinkProperties(cm.activeNetwork)
            val addr = linkProps?.linkAddresses
                ?.mapNotNull { it.address as? Inet4Address }
                ?.firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            if (addr != null) return addr.hostAddress
        }
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            interfaces.filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()
    }
}
