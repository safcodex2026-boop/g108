package com.example.data.network

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR,
}

class WebSocketGameClient {
    private val client = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var webSocket: WebSocket? = null

    private val _status = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _messages = MutableSharedFlow<ServerEnvelope>(extraBufferCapacity = 64)
    val messages: SharedFlow<ServerEnvelope> = _messages.asSharedFlow()

    fun connect(url: String, onOpenAction: (() -> Unit)? = null) {
        disconnect()
        _errorMessage.value = null
        _status.value = ConnectionStatus.CONNECTING

        val normalizedUrl = url.trim().let {
            if (it.startsWith("ws://") || it.startsWith("wss://")) it else "ws://$it"
        }

        val request = try {
            Request.Builder().url(normalizedUrl).build()
        } catch (e: Exception) {
            _status.value = ConnectionStatus.ERROR
            _errorMessage.value = "Некорректный адрес сервера"
            return
        }

        webSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _status.value = ConnectionStatus.CONNECTED
                    _errorMessage.value = null
                    onOpenAction?.invoke()
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val decoded = ProtocolJson.decodeServer(text) ?: return
                    _messages.tryEmit(decoded)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                    _status.value = ConnectionStatus.DISCONNECTED
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    _status.value = ConnectionStatus.DISCONNECTED
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    _status.value = ConnectionStatus.ERROR
                    _errorMessage.value = t.localizedMessage ?: "Не удалось подключиться к серверу"
                }
            },
        )
    }

    fun send(envelope: ClientEnvelope): Boolean {
        val json = ProtocolJson.encodeClient(envelope)
        return webSocket?.send(json) ?: false
    }

    fun disconnect() {
        runCatching { webSocket?.close(1000, "bye") }
        webSocket = null
        _status.value = ConnectionStatus.DISCONNECTED
    }
}
