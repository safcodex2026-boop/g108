package com.example.data.network

import com.example.domain.model.ClientGameState
import com.example.domain.model.DeckSize
import com.example.domain.model.GameSettings
import com.example.domain.model.ReactionEvent
import com.example.domain.model.Suit
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = false)
data class ClientEnvelope(
    val type: String,
    // Auth / Lobby join
    val name: String? = null,
    val avatarIndex: Int? = null,
    val roomCode: String? = null,
    val reconnectToken: String? = null,
    // Room settings
    val deckSize: DeckSize? = null,
    val kingOfSpadesEnabled: Boolean? = null,
    val turnTimeoutSeconds: Int? = null,
    val targetPlayerId: String? = null,
    // Gameplay
    val cardIds: List<String>? = null,
    val chosenSuit: Suit? = null,
    val emoji: String? = null,
)

@JsonClass(generateAdapter = false)
data class ServerEnvelope(
    val type: String,
    val playerId: String? = null,
    val reconnectToken: String? = null,
    val roomCode: String? = null,
    val state: ClientGameState? = null,
    val reaction: ReactionEvent? = null,
    val message: String? = null,
    val queuePosition: Int? = null,
)

object ProtocolJson {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val clientAdapter = moshi.adapter(ClientEnvelope::class.java)
    private val serverAdapter = moshi.adapter(ServerEnvelope::class.java)

    fun encodeClient(msg: ClientEnvelope): String = clientAdapter.toJson(msg)
    fun decodeClient(json: String): ClientEnvelope? = runCatching { clientAdapter.fromJson(json) }.getOrNull()

    fun encodeServer(msg: ServerEnvelope): String = serverAdapter.toJson(msg)
    fun decodeServer(json: String): ServerEnvelope? = runCatching { serverAdapter.fromJson(json) }.getOrNull()

    fun toSettings(msg: ClientEnvelope, fallback: GameSettings): GameSettings = GameSettings(
        deckSize = msg.deckSize ?: fallback.deckSize,
        kingOfSpadesEnabled = msg.kingOfSpadesEnabled ?: fallback.kingOfSpadesEnabled,
        turnTimeoutSeconds = msg.turnTimeoutSeconds ?: fallback.turnTimeoutSeconds,
    )
}

object NetworkConstants {
    const val LAN_WS_PORT = 10808
    const val LAN_UDP_PORT = 10809
    const val NSD_SERVICE_TYPE = "_card108._tcp."
    const val DEFAULT_ONLINE_HOST = "104.128.128.103"
    const val DEFAULT_ONLINE_SERVER_URL = "ws://104.128.128.103:10808/ws"
    const val DEFAULT_DOWNLOAD_PAGE_URL = "http://104.128.128.103:10808/"
}
