package com.codershubinc.aaxion_music.utils

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket

data class MdnsRouteEntry(
    val interfaceName: String,
    val address: String,
    val priority: Int,
    val type: String
)

data class AaxionServiceInfo(
    val name: String,
    val host: String,
    val port: Int,
    val description: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val version: String = "",
    val routes: List<MdnsRouteEntry> = emptyList(),
    val fullInfo: String = ""
)

/**
 * Pure parser and priority sorter for `_aaxion._tcp.` mDNS `routes` TXT records.
 * Excludes negative-priority interfaces (`-1` Docker/virtual bridges, `-2` loopback)
 * and ranks `0` Ethernet -> `1` Wi-Fi 6GHz -> `2` Wi-Fi 5GHz -> `3` Wi-Fi 2.4GHz.
 */
object MdnsRouteParser {

    fun parseRoutesTxt(rawRoutes: String?): List<MdnsRouteEntry> {
        if (rawRoutes.isNullOrBlank()) return emptyList()
        return rawRoutes.split(',')
            .mapNotNull { entry ->
                val parts = entry.trim().split('|')
                if (parts.size < 4) return@mapNotNull null
                val iface = parts[0].trim()
                val ip = parts[1].trim()
                val priority = parts[2].trim().toIntOrNull() ?: return@mapNotNull null
                val type = parts[3].trim()
                if (ip.isBlank() || priority < 0 || isExcludedAddress(ip, iface)) {
                    null
                } else {
                    MdnsRouteEntry(iface, ip, priority, type)
                }
            }
            .sortedWith(compareBy<MdnsRouteEntry> { it.priority }.thenBy { it.address })
    }

    fun buildRankedCandidates(
        routesTxt: String?,
        fallbackAddresses: List<String>
    ): List<MdnsRouteEntry> {
        val parsed = parseRoutesTxt(routesTxt)
        if (parsed.isNotEmpty()) return parsed

        return fallbackAddresses
            .map { it.trim() }
            .filter { it.isNotBlank() && !isExcludedAddress(it, "") }
            .distinct()
            .mapIndexed { idx, ip ->
                MdnsRouteEntry(interfaceName = "lan$idx", address = ip, priority = 10 + idx, type = "lan")
            }
    }

    fun isExcludedAddress(ip: String, iface: String): Boolean {
        val lowerIface = iface.lowercase()
        if (lowerIface == "lo" ||
            lowerIface.startsWith("docker") ||
            lowerIface.startsWith("br-") ||
            lowerIface.startsWith("veth") ||
            lowerIface.startsWith("tun") ||
            lowerIface.startsWith("tap") ||
            lowerIface.startsWith("wg") ||
            lowerIface.startsWith("tailscale")
        ) {
            return true
        }
        val cleanIp = ip.trim()
        if (cleanIp == "127.0.0.1" || cleanIp == "::1" || cleanIp.startsWith("127.")) return true
        // Exclude standard Docker bridge subnets (172.17.0.0/16 - 172.31.0.0/16)
        if (cleanIp.startsWith("172.")) {
            val secondOctet = cleanIp.split('.').getOrNull(1)?.toIntOrNull()
            if (secondOctet != null && secondOctet in 17..31) return true
        }
        return false
    }
}

class NetworkDiscovery(context: Context) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val SERVICE_TYPE = "_aaxion._tcp."
    private val probeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    fun discoverServices(
        onServiceFound: (AaxionServiceInfo) -> Unit,
        onDiscoveryStarted: () -> Unit = {},
        onDiscoveryStopped: () -> Unit = {},
        onDiscoveryLost: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        stopDiscovery()

        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                Log.d("NSD", "Service discovery started")
                onDiscoveryStarted()
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType.contains(SERVICE_TYPE)) {
                    @Suppress("DEPRECATION")
                    nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                            Log.e("NSD", "Resolve failed: $errorCode")
                            onError("Failed to resolve service: $errorCode")
                        }

                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            val attributes = serviceInfo.attributes
                            val description = attributes["description"]?.let { String(it) } ?: ""
                            val deviceId = attributes["device_id"]?.let { String(it) } ?: ""
                            val deviceName = attributes["device_name"]?.let { String(it) } ?: ""
                            val version = attributes["version"]?.let { String(it) } ?: ""
                            val routesTxt = attributes["routes"]?.let { String(it) }

                            @Suppress("DEPRECATION")
                            val hostCandidates = listOfNotNull(serviceInfo.host)
                                .filterIsInstance<Inet4Address>()
                                .mapNotNull { it.hostAddress }

                            val rankedRoutes = MdnsRouteParser.buildRankedCandidates(routesTxt, hostCandidates)
                            val port = serviceInfo.port
                            val serviceName = serviceInfo.serviceName

                            probeScope.launch {
                                val chosenRoute = rankedRoutes.firstOrNull { route ->
                                    isTcpReachable(route.address, port)
                                } ?: rankedRoutes.firstOrNull()

                                @Suppress("DEPRECATION")
                                val chosenHost = chosenRoute?.address
                                    ?: serviceInfo.host?.hostAddress
                                    ?: "Unknown"

                                val info = AaxionServiceInfo(
                                    name = serviceName,
                                    host = chosenHost,
                                    port = port,
                                    description = description,
                                    deviceId = deviceId,
                                    deviceName = deviceName,
                                    version = version,
                                    routes = rankedRoutes,
                                    fullInfo = serviceInfo.toString()
                                )
                                onServiceFound(info)
                            }
                        }
                    })
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                onDiscoveryLost(service.serviceName)
            }

            override fun onDiscoveryStopped(serviceType: String) {
                onDiscoveryStopped()
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                onError("Discovery failed to start: $errorCode")
                runCatching { nsdManager.stopServiceDiscovery(this) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                onError("Discovery failed to stop: $errorCode")
                runCatching { nsdManager.stopServiceDiscovery(this) }
            }
        }

        nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
    }

    private fun isTcpReachable(host: String, port: Int, timeoutMs: Int = 900): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun stopDiscovery() {
        discoveryListener?.let {
            try {
                nsdManager.stopServiceDiscovery(it)
            } catch (e: Exception) {
                Log.e("NSD", "Error stopping discovery", e)
            }
            discoveryListener = null
        }
    }
}
