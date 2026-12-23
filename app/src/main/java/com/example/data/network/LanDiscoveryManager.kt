package com.example.data.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.example.domain.model.DeckSize
import com.example.domain.model.LanRoomInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap

/**
 * Dual-mode LAN room discovery using BOTH Android NSD (_card108._tcp.) AND UDP Broadcast
 * so players discover rooms reliably across Wi-Fi routers AND mobile hotspots without internet.
 */
class LanDiscoveryManager(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private var multicastLock: WifiManager.MulticastLock? = null

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var udpBeaconJob: Job? = null
    private var udpListenJob: Job? = null
    private var pruneJob: Job? = null

    private val roomsMap = ConcurrentHashMap<String, LanRoomInfo>()
    private val _discoveredRooms = MutableStateFlow<List<LanRoomInfo>>(emptyList())
    val discoveredRooms: StateFlow<List<LanRoomInfo>> = _discoveredRooms.asStateFlow()

    @Volatile
    private var hostedRoom: LanRoomInfo? = null

    fun getLocalIpAddress(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            var candidate = ""
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            if (nif.name.startsWith("wlan") || nif.name.startsWith("ap") || nif.name.startsWith("swlan")) {
                                return ip
                            }
                            candidate = ip
                        }
                    }
                }
            }
            candidate.ifEmpty { "127.0.0.1" }
        } catch (_: Exception) {
            "127.0.0.1"
        }
    }

    fun startAdvertising(info: LanRoomInfo) {
        hostedRoom = info
        stopAdvertising()
        hostedRoom = info
        acquireMulticastLock()

        // 1. NSD registration
        try {
            val serviceInfo = NsdServiceInfo().apply {
                serviceName = "Card108_${info.roomCode}"
                serviceType = NetworkConstants.NSD_SERVICE_TYPE
                port = info.port
                setAttribute("code", info.roomCode)
                setAttribute("host", info.hostName)
                setAttribute("players", info.playerCount.toString())
                setAttribute("deck", info.deckSize.count.toString())
                setAttribute("ip", info.hostIp)
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {}
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            }
            registrationListener = listener
            nsdManager?.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Exception) {
            // Fallback UDP beacon still works
        }

        // 2. UDP broadcast beacon every 1.2s (reliable on hotspots)
        udpBeaconJob = scope.launch(Dispatchers.IO) {
            val socket = runCatching { DatagramSocket().apply { broadcast = true } }.getOrNull() ?: return@launch
            try {
                while (isActive) {
                    val room = hostedRoom ?: break
                    val payload = "CARD108|${room.roomCode}|${room.hostIp}|${room.port}|${sanitize(room.hostName)}|${room.playerCount}|${room.maxPlayers}|${room.deckSize.count}|${if (room.inProgress) 1 else 0}"
                    val bytes = payload.toByteArray(Charsets.UTF_8)
                    val targets = buildSet {
                        add("255.255.255.255")
                        val ip = room.hostIp
                        val parts = ip.split(".")
                        if (parts.size == 4) {
                            add("${parts[0]}.${parts[1]}.${parts[2]}.255")
                        }
                    }
                    targets.forEach { target ->
                        runCatching {
                            val packet = DatagramPacket(bytes, bytes.size, InetAddress.getByName(target), NetworkConstants.LAN_UDP_PORT)
                            socket.send(packet)
                        }
                    }
                    delay(1200L)
                }
            } finally {
                runCatching { socket.close() }
            }
        }
    }

    fun updateHostedRoom(playerCount: Int, deckSize: DeckSize, inProgress: Boolean) {
        hostedRoom = hostedRoom?.copy(
            playerCount = playerCount,
            deckSize = deckSize,
            inProgress = inProgress,
        )
    }

    fun stopAdvertising() {
        udpBeaconJob?.cancel()
        udpBeaconJob = null
        registrationListener?.let { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        registrationListener = null
        hostedRoom = null
        releaseMulticastLockIfIdle()
    }

    fun startDiscovery() {
        stopDiscovery()
        roomsMap.clear()
        _discoveredRooms.value = emptyList()
        acquireMulticastLock()

        // 1. NSD discovery
        try {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}
                override fun onServiceFound(service: NsdServiceInfo) {
                    if (service.serviceType.contains("card108")) {
                        resolveNsdService(service)
                    }
                }
                override fun onServiceLost(service: NsdServiceInfo) {
                    val code = service.serviceName.removePrefix("Card108_")
                    roomsMap.remove(code)
                    emitRooms()
                }
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }
            discoveryListener = listener
            nsdManager?.discoverServices(NetworkConstants.NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Exception) {}

        // 2. UDP broadcast listener
        udpListenJob = scope.launch(Dispatchers.IO) {
            val socket = runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(NetworkConstants.LAN_UDP_PORT))
                    soTimeout = 1500
                }
            }.getOrNull() ?: return@launch
            try {
                val buf = ByteArray(1024)
                while (isActive) {
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        parseUdpBeacon(msg, packet.address?.hostAddress)?.let { info ->
                            roomsMap[info.roomCode] = info
                            emitRooms()
                        }
                    } catch (_: Exception) {
                        // Timeout or socket closed
                    }
                }
            } finally {
                runCatching { socket.close() }
            }
        }

        // 3. Prune stale rooms every 2s
        pruneJob = scope.launch {
            while (isActive) {
                delay(2000L)
                val cutoff = System.currentTimeMillis() - 5500L
                val removed = roomsMap.entries.removeIf { it.value.lastSeenMs < cutoff }
                if (removed) emitRooms()
            }
        }
    }

    fun stopDiscovery() {
        udpListenJob?.cancel()
        udpListenJob = null
        pruneJob?.cancel()
        pruneJob = null
        discoveryListener?.let { listener ->
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
        releaseMulticastLockIfIdle()
    }

    @Suppress("DEPRECATION")
    private fun resolveNsdService(service: NsdServiceInfo) {
        try {
            nsdManager?.resolveService(
                service,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        val attrs = serviceInfo.attributes
                        val code = attrs["code"]?.toString(Charsets.UTF_8)
                            ?: serviceInfo.serviceName.removePrefix("Card108_")
                        val hostName = attrs["host"]?.toString(Charsets.UTF_8) ?: "Хост"
                        val players = attrs["players"]?.toString(Charsets.UTF_8)?.toIntOrNull() ?: 1
                        val deck = attrs["deck"]?.toString(Charsets.UTF_8)?.toIntOrNull() ?: 36
                        val ipAttr = attrs["ip"]?.toString(Charsets.UTF_8)
                        val hostIp = serviceInfo.host?.hostAddress ?: ipAttr ?: return
                        roomsMap[code] = LanRoomInfo(
                            id = code,
                            hostName = hostName,
                            hostIp = hostIp,
                            port = serviceInfo.port,
                            roomCode = code,
                            playerCount = players,
                            maxPlayers = 4,
                            deckSize = if (deck == 54) DeckSize.DECK_54 else DeckSize.DECK_36,
                            inProgress = false,
                        )
                        emitRooms()
                    }
                },
            )
        } catch (_: Exception) {}
    }

    private fun parseUdpBeacon(raw: String, fallbackIp: String?): LanRoomInfo? {
        val parts = raw.split("|")
        if (parts.size < 9 || parts[0] != "CARD108") return null
        val code = parts[1]
        val ip = parts[2].ifBlank { fallbackIp ?: return null }
        val port = parts[3].toIntOrNull() ?: NetworkConstants.LAN_WS_PORT
        val hostName = parts[4]
        val players = parts[5].toIntOrNull() ?: 1
        val maxPlayers = parts[6].toIntOrNull() ?: 4
        val deckCount = parts[7].toIntOrNull() ?: 36
        val inProgress = parts[8] == "1"
        return LanRoomInfo(
            id = code,
            hostName = hostName,
            hostIp = ip,
            port = port,
            roomCode = code,
            playerCount = players,
            maxPlayers = maxPlayers,
            deckSize = if (deckCount == 54) DeckSize.DECK_54 else DeckSize.DECK_36,
            inProgress = inProgress,
        )
    }

    private fun emitRooms() {
        _discoveredRooms.value = roomsMap.values.sortedByDescending { it.lastSeenMs }
    }

    private fun acquireMulticastLock() {
        try {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("Card108Discovery")?.apply {
                    setReferenceCounted(false)
                }
            }
            multicastLock?.takeIf { !it.isHeld }?.acquire()
        } catch (_: Exception) {}
    }

    private fun releaseMulticastLockIfIdle() {
        if (udpBeaconJob == null && udpListenJob == null) {
            runCatching { multicastLock?.takeIf { it.isHeld }?.release() }
        }
    }

    private fun sanitize(input: String): String = input.replace("|", " ").trim().take(24)

    fun releaseAll() {
        stopAdvertising()
        stopDiscovery()
    }
}
