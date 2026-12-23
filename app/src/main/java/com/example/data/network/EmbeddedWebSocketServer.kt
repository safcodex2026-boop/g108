package com.example.data.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import android.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, zero-dependency RFC 6455 WebSocket server running inside the Android Host app
 * for real-time LAN / Wi-Fi / Hotspot multiplayer with zero Ktor/Netty packaging bloat.
 */
class EmbeddedWebSocketServer(
    private val scope: CoroutineScope,
    private val port: Int = NetworkConstants.LAN_WS_PORT,
    private val onClientConnected: (connId: String) -> Unit = {},
    private val onMessage: suspend (connId: String, text: String) -> Unit,
    private val onClientDisconnected: suspend (connId: String) -> Unit,
) {
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val sessions = ConcurrentHashMap<String, ClientSession>()

    private class ClientSession(
        val id: String,
        val socket: Socket,
        val out: BufferedOutputStream,
    ) {
        private val writeLock = Any()

        fun sendFrame(opcode: Int, payload: ByteArray): Boolean {
            return try {
                synchronized(writeLock) {
                    val header = mutableListOf<Byte>()
                    header.add((0x80 or (opcode and 0x0F)).toByte())
                    when {
                        payload.size < 126 -> header.add(payload.size.toByte())
                        payload.size <= 65535 -> {
                            header.add(126.toByte())
                            header.add(((payload.size shr 8) and 0xFF).toByte())
                            header.add((payload.size and 0xFF).toByte())
                        }
                        else -> {
                            header.add(127.toByte())
                            val len = payload.size.toLong()
                            for (i in 7 downTo 0) {
                                header.add(((len shr (8 * i)) and 0xFF).toByte())
                            }
                        }
                    }
                    out.write(header.toByteArray())
                    out.write(payload)
                    out.flush()
                }
                true
            } catch (_: Exception) {
                false
            }
        }

        fun close() {
            runCatching { socket.close() }
        }
    }

    fun start(): Boolean {
        return try {
            stop()
            val ss = ServerSocket()
            ss.reuseAddress = true
            ss.bind(InetSocketAddress("0.0.0.0", port))
            serverSocket = ss
            acceptJob = scope.launch(Dispatchers.IO) {
                while (isActive && !ss.isClosed) {
                    val client = try {
                        ss.accept()
                    } catch (_: Exception) {
                        break
                    }
                    launch(Dispatchers.IO) { handleClient(client) }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun sendText(connId: String, text: String) {
        val session = sessions[connId] ?: return
        scope.launch(Dispatchers.IO) {
            val ok = session.sendFrame(0x1, text.toByteArray(Charsets.UTF_8))
            if (!ok) {
                sessions.remove(connId)
                session.close()
            }
        }
    }

    fun broadcastText(text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        sessions.values.toList().forEach { session ->
            scope.launch(Dispatchers.IO) {
                val ok = session.sendFrame(0x1, bytes)
                if (!ok) {
                    sessions.remove(session.id)
                    session.close()
                }
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        sessions.values.forEach { it.close() }
        sessions.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private suspend fun handleClient(socket: Socket) {
        val connId = "ws_${UUID.randomUUID().toString().take(8)}"
        try {
            socket.tcpNoDelay = true
            val input = BufferedInputStream(socket.getInputStream())
            val output = BufferedOutputStream(socket.getOutputStream())

            val key = performHandshake(input, output) ?: run {
                socket.close()
                return
            }
            if (key.isEmpty()) {
                socket.close()
                return
            }

            val session = ClientSession(connId, socket, output)
            sessions[connId] = session
            onClientConnected(connId)

            while (!socket.isClosed) {
                val frame = readFrame(input) ?: break
                when (frame.opcode) {
                    0x1 -> onMessage(connId, String(frame.payload, Charsets.UTF_8))
                    0x8 -> {
                        session.sendFrame(0x8, ByteArray(0))
                        break
                    }
                    0x9 -> session.sendFrame(0xA, frame.payload) // Ping -> Pong
                    else -> Unit
                }
            }
        } catch (_: Exception) {
            // Normal disconnect
        } finally {
            sessions.remove(connId)?.close()
            runCatching { socket.close() }
            onClientDisconnected(connId)
        }
    }

    private fun performHandshake(input: BufferedInputStream, output: BufferedOutputStream): String? {
        val request = StringBuilder()
        val lineBuf = ByteArray(1)
        var prevEndsWith = ""
        while (request.length < 8192) {
            val read = input.read(lineBuf)
            if (read == -1) return null
            val ch = lineBuf[0].toInt().toChar()
            request.append(ch)
            prevEndsWith = (prevEndsWith + ch).takeLast(4)
            if (prevEndsWith == "\r\n\r\n") break
        }
        val headers = request.toString()
            .split("\r\n")
            .drop(1)
            .filter { it.contains(":") }
            .associate {
                val idx = it.indexOf(':')
                it.substring(0, idx).trim().lowercase() to it.substring(idx + 1).trim()
            }
        val wsKey = headers["sec-websocket-key"] ?: return null
        val acceptSeed = wsKey + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        val sha1 = MessageDigest.getInstance("SHA-1").digest(acceptSeed.toByteArray(Charsets.ISO_8859_1))
        val accept = Base64.encodeToString(sha1, Base64.NO_WRAP)

        val response = buildString {
            append("HTTP/1.1 101 Switching Protocols\r\n")
            append("Upgrade: websocket\r\n")
            append("Connection: Upgrade\r\n")
            append("Sec-WebSocket-Accept: $accept\r\n")
            append("\r\n")
        }
        output.write(response.toByteArray(Charsets.ISO_8859_1))
        output.flush()
        return wsKey
    }

    private data class WsFrame(val opcode: Int, val payload: ByteArray)

    private fun readFrame(input: BufferedInputStream): WsFrame? {
        val b1 = input.read()
        val b2 = input.read()
        if (b1 == -1 || b2 == -1) return null

        val opcode = b1 and 0x0F
        val masked = (b2 and 0x80) != 0
        var length = (b2 and 0x7F).toLong()

        when (length) {
            126L -> {
                val hi = input.read()
                val lo = input.read()
                if (hi == -1 || lo == -1) return null
                length = ((hi shl 8) or lo).toLong()
            }
            127L -> {
                length = 0L
                repeat(8) {
                    val b = input.read()
                    if (b == -1) return null
                    length = (length shl 8) or b.toLong()
                }
            }
        }
        if (length > 1024 * 1024) return null // 1 MB safety limit

        val maskKey = if (masked) readExact(input, 4) else null
        val payload = readExact(input, length.toInt())
        if (maskKey != null) {
            for (i in payload.indices) {
                payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
            }
        }
        return WsFrame(opcode, payload)
    }

    private fun readExact(input: BufferedInputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buf, offset, count - offset)
            if (read == -1) throw EOFException()
            offset += read
        }
        return buf
    }
}
