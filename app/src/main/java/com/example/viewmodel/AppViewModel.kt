package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.network.ClientEnvelope
import com.example.data.network.ConnectionStatus
import com.example.data.network.EmbeddedWebSocketServer
import com.example.data.network.LanDiscoveryManager
import com.example.data.network.NetworkConstants
import com.example.data.network.PreferencesStore
import com.example.data.network.ProtocolJson
import com.example.data.network.ServerEnvelope
import com.example.data.network.WebSocketGameClient
import com.example.domain.engine.AuthoritativeGameServer
import com.example.domain.engine.Card108Rules
import com.example.domain.model.Card
import com.example.domain.model.ClientGameState
import com.example.domain.model.DeckSize
import com.example.domain.model.GameMode
import com.example.domain.model.GamePhase
import com.example.domain.model.GameSettings
import com.example.domain.model.LanRoomInfo
import com.example.domain.model.ReactionEvent
import com.example.domain.model.Suit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

enum class AppScreen {
    MENU,
    LAN_BROWSER,
    ONLINE_HUB,
    LOBBY,
    GAME_TABLE,
}

data class AppUiState(
    val screen: AppScreen = AppScreen.MENU,
    val mode: GameMode = GameMode.OFFLINE,
    val playerName: String = "Игрок",
    val avatarIndex: Int = 0,
    val onlineServerUrl: String = NetworkConstants.DEFAULT_ONLINE_SERVER_URL,
    val soundEnabled: Boolean = true,
    val gameState: ClientGameState = ClientGameState(),
    val selectedCardIds: List<String> = emptyList(),
    val discoveredRooms: List<LanRoomInfo> = emptyList(),
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val isMatchmaking: Boolean = false,
    val toastMessage: String? = null,
    val activeReactions: List<ReactionEvent> = emptyList(),
    val showRulesDialog: Boolean = false,
    val showNicknameDialog: Boolean = false,
    val lastRoomCode: String = "",
    val hasReconnectSession: Boolean = false,
    val hostLocalIp: String = "",
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesStore(application)
    private val lanDiscovery = LanDiscoveryManager(application, viewModelScope)
    private val wsClient = WebSocketGameClient()

    private var localServer: AuthoritativeGameServer? = null
    private var embeddedWsServer: EmbeddedWebSocketServer? = null
    private val connToPlayerId = ConcurrentHashMap<String, String>()
    private val playerIdToConn = ConcurrentHashMap<String, String>()
    private var hostPlayerId: String = ""

    private val _uiState = MutableStateFlow(
        AppUiState(
            playerName = prefs.playerName,
            avatarIndex = prefs.avatarIndex,
            onlineServerUrl = prefs.onlineServerUrl,
            soundEnabled = prefs.soundEnabled,
            lastRoomCode = prefs.lastRoomCode,
            hasReconnectSession = prefs.lastRoomCode.isNotBlank() && prefs.lastReconnectToken.isNotBlank(),
        ),
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            lanDiscovery.discoveredRooms.collect { rooms ->
                _uiState.update { it.copy(discoveredRooms = rooms) }
            }
        }
        viewModelScope.launch {
            wsClient.status.collect { status ->
                _uiState.update { it.copy(connectionStatus = status) }
            }
        }
        viewModelScope.launch {
            wsClient.errorMessage.collect { err ->
                if (!err.isNullOrBlank()) {
                    showToast(err)
                    _uiState.update { it.copy(isMatchmaking = false) }
                }
            }
        }
        viewModelScope.launch {
            wsClient.messages.collect { envelope -> handleServerEnvelope(envelope) }
        }
    }

    // ---- Navigation & Profile ----

    fun openRules(show: Boolean) {
        _uiState.update { it.copy(showRulesDialog = show) }
    }

    fun openNicknameDialog(show: Boolean) {
        _uiState.update { it.copy(showNicknameDialog = show) }
    }

    fun updateProfile(name: String, avatarIndex: Int) {
        val clean = name.trim().ifBlank { "Игрок" }.take(18)
        prefs.playerName = clean
        prefs.avatarIndex = avatarIndex
        _uiState.update { it.copy(playerName = clean, avatarIndex = avatarIndex, showNicknameDialog = false) }
    }

    fun updateOnlineServerUrl(url: String) {
        val cleaned = url.trim().ifEmpty { NetworkConstants.DEFAULT_ONLINE_SERVER_URL }
        prefs.onlineServerUrl = cleaned
        _uiState.update { it.copy(onlineServerUrl = cleaned) }
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        prefs.soundEnabled = next
        _uiState.update { it.copy(soundEnabled = next) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun navigateBack() {
        when (_uiState.value.screen) {
            AppScreen.MENU -> Unit
            AppScreen.LAN_BROWSER -> {
                lanDiscovery.stopDiscovery()
                _uiState.update { it.copy(screen = AppScreen.MENU) }
            }
            AppScreen.ONLINE_HUB -> {
                wsClient.disconnect()
                _uiState.update { it.copy(screen = AppScreen.MENU, isMatchmaking = false) }
            }
            AppScreen.LOBBY, AppScreen.GAME_TABLE -> leaveSessionToMenu()
        }
    }

    fun leaveSessionToMenu() {
        teardownSession()
        _uiState.update {
            it.copy(
                screen = AppScreen.MENU,
                selectedCardIds = emptyList(),
                activeReactions = emptyList(),
                isMatchmaking = false,
                gameState = ClientGameState(),
            )
        }
    }

    // ---- Mode Entry Points ----

    fun startOfflineLobby() {
        teardownSession()
        val code = generateRoomCode()
        val server = createAuthoritativeServer(roomCode = code, hostIp = "", isLanHost = false)
        localServer = server
        viewModelScope.launch {
            val join = server.addHost(_uiState.value.playerName, _uiState.value.avatarIndex)
            hostPlayerId = join.playerId
            // Pre-populate 1 AI bot so offline lobby is ready to launch immediately
            server.addBot(hostPlayerId)
            _uiState.update {
                it.copy(
                    mode = GameMode.OFFLINE,
                    screen = AppScreen.LOBBY,
                    selectedCardIds = emptyList(),
                )
            }
        }
    }

    fun openLanBrowser() {
        teardownSession()
        val ip = lanDiscovery.getLocalIpAddress()
        _uiState.update {
            it.copy(
                screen = AppScreen.LAN_BROWSER,
                hostLocalIp = ip,
            )
        }
        lanDiscovery.startDiscovery()
    }

    fun refreshLanDiscovery() {
        lanDiscovery.startDiscovery()
    }

    fun hostLanRoom() {
        teardownSession()
        lanDiscovery.stopDiscovery()
        val ip = lanDiscovery.getLocalIpAddress()
        val code = generateRoomCode()
        val server = createAuthoritativeServer(roomCode = code, hostIp = ip, isLanHost = true)
        localServer = server

        val ws = EmbeddedWebSocketServer(
            scope = viewModelScope,
            port = NetworkConstants.LAN_WS_PORT,
            onMessage = { connId, text -> handleLanClientMessage(connId, text) },
            onClientDisconnected = { connId ->
                val pid = connToPlayerId.remove(connId)
                if (pid != null) {
                    playerIdToConn.remove(pid)
                    localServer?.disconnectPlayer(pid)
                }
            },
        )
        val started = ws.start()
        if (!started) {
            showToast("Не удалось открыть порт ${NetworkConstants.LAN_WS_PORT}")
            server.stop()
            localServer = null
            return
        }
        embeddedWsServer = ws

        viewModelScope.launch {
            val join = server.addHost(_uiState.value.playerName, _uiState.value.avatarIndex)
            hostPlayerId = join.playerId
            lanDiscovery.startAdvertising(
                LanRoomInfo(
                    id = code,
                    hostName = _uiState.value.playerName,
                    hostIp = ip,
                    port = NetworkConstants.LAN_WS_PORT,
                    roomCode = code,
                    playerCount = 1,
                    maxPlayers = Card108Rules.MAX_PLAYERS,
                    deckSize = DeckSize.DECK_36,
                    inProgress = false,
                ),
            )
            _uiState.update {
                it.copy(
                    mode = GameMode.LAN_HOST,
                    screen = AppScreen.LOBBY,
                    hostLocalIp = ip,
                    selectedCardIds = emptyList(),
                )
            }
            showToast("Комната создана! IP: $ip")
        }
    }

    fun joinLanRoom(hostIp: String, port: Int = NetworkConstants.LAN_WS_PORT) {
        val cleanIp = hostIp.trim()
        if (cleanIp.isEmpty()) {
            showToast("Введите IP-адрес хоста")
            return
        }
        lanDiscovery.stopDiscovery()
        teardownSession()
        val url = "ws://$cleanIp:$port/ws"
        _uiState.update { it.copy(mode = GameMode.LAN_CLIENT, isMatchmaking = false) }
        wsClient.connect(url) {
            wsClient.send(
                ClientEnvelope(
                    type = "JOIN_ROOM",
                    name = _uiState.value.playerName,
                    avatarIndex = _uiState.value.avatarIndex,
                    reconnectToken = null,
                ),
            )
        }
    }

    fun openOnlineHub() {
        teardownSession()
        _uiState.update { it.copy(screen = AppScreen.ONLINE_HUB, isMatchmaking = false) }
    }

    fun createOnlineRoom(serverUrl: String) {
        connectOnline(serverUrl) {
            wsClient.send(
                ClientEnvelope(
                    type = "CREATE_ROOM",
                    name = _uiState.value.playerName,
                    avatarIndex = _uiState.value.avatarIndex,
                ),
            )
        }
    }

    fun joinOnlineRoom(serverUrl: String, code: String, useReconnectToken: Boolean = false) {
        val cleanCode = code.trim()
        if (cleanCode.length != 6 || cleanCode.any { !it.isDigit() }) {
            showToast("Введите 6-значный код комнаты")
            return
        }
        connectOnline(serverUrl) {
            wsClient.send(
                ClientEnvelope(
                    type = "JOIN_ROOM",
                    name = _uiState.value.playerName,
                    avatarIndex = _uiState.value.avatarIndex,
                    roomCode = cleanCode,
                    reconnectToken = if (useReconnectToken) prefs.lastReconnectToken else null,
                ),
            )
        }
    }

    fun startOnlineMatchmaking(serverUrl: String) {
        connectOnline(serverUrl) {
            _uiState.update { it.copy(isMatchmaking = true) }
            wsClient.send(
                ClientEnvelope(
                    type = "MATCHMAKE",
                    name = _uiState.value.playerName,
                    avatarIndex = _uiState.value.avatarIndex,
                ),
            )
        }
    }

    fun cancelMatchmaking() {
        wsClient.send(ClientEnvelope(type = "CANCEL_MATCHMAKE"))
        _uiState.update { it.copy(isMatchmaking = false) }
    }

    private fun connectOnline(rawUrl: String, onConnected: () -> Unit) {
        val cleaned = rawUrl.trim()
        val url = if (cleaned.isEmpty() || cleaned.contains("YOUR_VPS_DOMAIN")) {
            NetworkConstants.DEFAULT_ONLINE_SERVER_URL
        } else {
            cleaned
        }
        updateOnlineServerUrl(url)
        _uiState.update { it.copy(mode = GameMode.ONLINE) }
        wsClient.connect(url, onOpenAction = onConnected)
    }

    // ---- Lobby Actions ----

    fun addBot() {
        val state = _uiState.value
        if (isAuthoritativeLocal(state.mode)) {
            viewModelScope.launch { localServer?.addBot(hostPlayerId) }
        } else {
            wsClient.send(ClientEnvelope(type = "ADD_BOT"))
        }
    }

    fun removeBot(botId: String) {
        val state = _uiState.value
        if (isAuthoritativeLocal(state.mode)) {
            viewModelScope.launch { localServer?.removeBot(hostPlayerId, botId) }
        } else {
            wsClient.send(ClientEnvelope(type = "REMOVE_BOT", targetPlayerId = botId))
        }
    }

    fun updateSettings(deckSize: DeckSize? = null, kingOfSpadesEnabled: Boolean? = null) {
        val current = _uiState.value.gameState.settings
        val updated = current.copy(
            deckSize = deckSize ?: current.deckSize,
            kingOfSpadesEnabled = kingOfSpadesEnabled ?: current.kingOfSpadesEnabled,
        )
        if (isAuthoritativeLocal(_uiState.value.mode)) {
            viewModelScope.launch { localServer?.updateSettings(hostPlayerId, updated) }
        } else {
            wsClient.send(
                ClientEnvelope(
                    type = "UPDATE_SETTINGS",
                    deckSize = updated.deckSize,
                    kingOfSpadesEnabled = updated.kingOfSpadesEnabled,
                    turnTimeoutSeconds = updated.turnTimeoutSeconds,
                ),
            )
        }
    }

    fun startMatch() {
        if (isAuthoritativeLocal(_uiState.value.mode)) {
            viewModelScope.launch { localServer?.startMatch(hostPlayerId) }
        } else {
            wsClient.send(ClientEnvelope(type = "START_MATCH"))
        }
    }

    fun startNextRound() {
        _uiState.update { it.copy(selectedCardIds = emptyList()) }
        if (isAuthoritativeLocal(_uiState.value.mode)) {
            viewModelScope.launch { localServer?.startNextRound(hostPlayerId) }
        } else {
            wsClient.send(ClientEnvelope(type = "NEXT_ROUND"))
        }
    }

    fun restartMatch() {
        _uiState.update { it.copy(selectedCardIds = emptyList()) }
        if (isAuthoritativeLocal(_uiState.value.mode)) {
            viewModelScope.launch { localServer?.restartMatch(hostPlayerId) }
        } else {
            wsClient.send(ClientEnvelope(type = "RESTART_MATCH"))
        }
    }

    // ---- In-Game Actions ----

    fun onCardTapped(card: Card) {
        val state = _uiState.value
        val gs = state.gameState
        if (!gs.isMyTurn || gs.awaitingSuitChoice) return

        val currentIds = state.selectedCardIds.toMutableList()
        if (card.id in currentIds) {
            currentIds.remove(card.id)
            _uiState.update { it.copy(selectedCardIds = currentIds) }
            return
        }

        val currentCards = currentIds.mapNotNull { id -> gs.myHand.firstOrNull { it.id == id } }
        // Post-draw selection: allow drawn card (matching suit, not A/Q/6/7) + same-rank cards from hand
        if (gs.drawnCardThisTurnId != null) {
            val drawnCard = gs.myHand.firstOrNull { it.id == gs.drawnCardThisTurnId }
            if (drawnCard == null || !gs.drawnCardPlayable) {
                if (drawnCard != null && Card108Rules.isForbiddenAfterDraw(drawnCard)) {
                    showToast("Туз, Даму, 6 и 7 нельзя сбрасывать сразу после добора")
                } else {
                    showToast("Взятая карта не подходит по масти — нажмите «Пас»")
                }
                return
            }
            if (card.rank != drawnCard.rank || card.isQueen) {
                showToast("После добора можно сбросить только ${drawnCard.rank.label} и карты того же номинала")
                return
            }
            currentIds.add(card.id)
            _uiState.update { it.copy(selectedCardIds = currentIds) }
            return
        }

        if (currentCards.isEmpty()) {
            if (Card108Rules.isSingleCardPlayable(card, gs.topCard, gs.orderedSuit, gs.penaltyType, gs.penaltySuit)) {
                currentIds.add(card.id)
                _uiState.update { it.copy(selectedCardIds = currentIds) }
            } else {
                showToast("Эту карту сейчас нельзя положить")
            }
            return
        }

        // Strict Queen single-play rule
        if (currentCards.first().isQueen || card.isQueen) {
            if (Card108Rules.isSingleCardPlayable(card, gs.topCard, gs.orderedSuit, gs.penaltyType, gs.penaltySuit)) {
                // Switch selection to this single card instead of mixing with Queen
                _uiState.update { it.copy(selectedCardIds = listOf(card.id)) }
                showToast("Даму можно сбрасывать только по одной")
            }
            return
        }

        if (Card108Rules.canSelectTogether(currentCards, card, gs.topCard, gs.orderedSuit, gs.penaltyType, gs.penaltySuit)) {
            currentIds.add(card.id)
            _uiState.update { it.copy(selectedCardIds = currentIds) }
        } else {
            // Convenience: if tapped card is a different playable rank, switch selection cleanly
            if (Card108Rules.isSingleCardPlayable(card, gs.topCard, gs.orderedSuit, gs.penaltyType, gs.penaltySuit)) {
                _uiState.update { it.copy(selectedCardIds = listOf(card.id)) }
            } else {
                showToast("Можно выбрать несколько карт только одного номинала")
            }
        }
    }

    fun playSelectedCards() {
        val state = _uiState.value
        val gs = state.gameState
        val ids = state.selectedCardIds
        if (ids.isEmpty()) return
        if (gs.drawnCardThisTurnId != null && gs.drawnCardThisTurnId !in ids) {
            showToast("Включите взятую карту в сброс")
            return
        }
        _uiState.update { it.copy(selectedCardIds = emptyList()) }
        if (isAuthoritativeLocal(state.mode)) {
            viewModelScope.launch { localServer?.playCards(hostPlayerId, ids) }
        } else {
            wsClient.send(ClientEnvelope(type = "PLAY_CARDS", cardIds = ids))
        }
    }

    fun chooseQueenSuit(suit: Suit) {
        if (isAuthoritativeLocal(_uiState.value.mode)) {
            viewModelScope.launch { localServer?.chooseSuit(hostPlayerId, suit) }
        } else {
            wsClient.send(ClientEnvelope(type = "CHOOSE_SUIT", chosenSuit = suit))
        }
    }

    fun drawOrTakePenalty() {
        _uiState.update { it.copy(selectedCardIds = emptyList()) }
        if (isAuthoritativeLocal(_uiState.value.mode)) {
            viewModelScope.launch { localServer?.drawOrTakePenalty(hostPlayerId) }
        } else {
            wsClient.send(ClientEnvelope(type = "DRAW"))
        }
    }

    fun passTurn() {
        _uiState.update { it.copy(selectedCardIds = emptyList()) }
        if (isAuthoritativeLocal(_uiState.value.mode)) {
            viewModelScope.launch { localServer?.passTurn(hostPlayerId) }
        } else {
            wsClient.send(ClientEnvelope(type = "PASS"))
        }
    }

    fun sendReaction(emoji: String) {
        if (isAuthoritativeLocal(_uiState.value.mode)) {
            viewModelScope.launch { localServer?.sendReaction(hostPlayerId, emoji) }
        } else {
            wsClient.send(ClientEnvelope(type = "REACTION", emoji = emoji))
        }
    }

    // ---- Internal Authoritative Server & LAN Bridge ----

    private fun createAuthoritativeServer(roomCode: String, hostIp: String, isLanHost: Boolean): AuthoritativeGameServer {
        return AuthoritativeGameServer(
            scope = viewModelScope,
            roomCode = roomCode,
            hostIp = hostIp,
            onStateChanged = { perPlayerStates ->
                // Update host's own UI state
                perPlayerStates[hostPlayerId]?.let { hostState ->
                    applyGameState(hostState)
                }
                // Push sanitized per-player state over WebSockets to remote LAN clients
                if (isLanHost) {
                    val ws = embeddedWsServer
                    if (ws != null) {
                        perPlayerStates.forEach { (pid, state) ->
                            val connId = playerIdToConn[pid] ?: return@forEach
                            val payload = ProtocolJson.encodeServer(
                                ServerEnvelope(type = "STATE", playerId = pid, roomCode = roomCode, state = state),
                            )
                            ws.sendText(connId, payload)
                        }
                    }
                }
            },
            onReaction = { reaction ->
                pushReaction(reaction)
                if (isLanHost) {
                    val payload = ProtocolJson.encodeServer(ServerEnvelope(type = "REACTION", reaction = reaction))
                    embeddedWsServer?.broadcastText(payload)
                }
            },
            onErrorForPlayer = { pid, msg ->
                if (pid == hostPlayerId) {
                    showToast(msg)
                } else if (isLanHost) {
                    val connId = playerIdToConn[pid] ?: return@AuthoritativeGameServer
                    val payload = ProtocolJson.encodeServer(ServerEnvelope(type = "ERROR", message = msg))
                    embeddedWsServer?.sendText(connId, payload)
                }
            },
            onLobbyUpdated = { count, deckSize, inProgress ->
                if (isLanHost) {
                    lanDiscovery.updateHostedRoom(count, deckSize, inProgress)
                }
            },
        )
    }

    private suspend fun handleLanClientMessage(connId: String, raw: String) {
        val msg = ProtocolJson.decodeClient(raw) ?: return
        val server = localServer ?: return
        val ws = embeddedWsServer ?: return

        when (msg.type) {
            "JOIN_ROOM" -> {
                val res = server.joinHuman(
                    name = msg.name ?: "Игрок",
                    avatarIndex = msg.avatarIndex ?: 1,
                    reconnectToken = msg.reconnectToken,
                )
                if (res.success) {
                    connToPlayerId[connId] = res.playerId
                    playerIdToConn[res.playerId] = connId
                    ws.sendText(
                        connId,
                        ProtocolJson.encodeServer(
                            ServerEnvelope(
                                type = "JOINED",
                                playerId = res.playerId,
                                reconnectToken = res.reconnectToken,
                                roomCode = server.roomCode,
                                state = server.getCurrentStateFor(res.playerId),
                            ),
                        ),
                    )
                } else {
                    ws.sendText(
                        connId,
                        ProtocolJson.encodeServer(ServerEnvelope(type = "ERROR", message = res.error)),
                    )
                }
            }
            "PLAY_CARDS" -> {
                val pid = connToPlayerId[connId] ?: return
                server.playCards(pid, msg.cardIds.orEmpty(), msg.chosenSuit)
            }
            "CHOOSE_SUIT" -> {
                val pid = connToPlayerId[connId] ?: return
                msg.chosenSuit?.let { server.chooseSuit(pid, it) }
            }
            "DRAW" -> {
                val pid = connToPlayerId[connId] ?: return
                server.drawOrTakePenalty(pid)
            }
            "PASS" -> {
                val pid = connToPlayerId[connId] ?: return
                server.passTurn(pid)
            }
            "NEXT_ROUND" -> {
                val pid = connToPlayerId[connId] ?: return
                server.startNextRound(pid)
            }
            "REACTION" -> {
                val pid = connToPlayerId[connId] ?: return
                msg.emoji?.let { server.sendReaction(pid, it) }
            }
        }
    }

    private fun handleServerEnvelope(envelope: ServerEnvelope) {
        when (envelope.type) {
            "JOINED" -> {
                val code = envelope.roomCode ?: ""
                val token = envelope.reconnectToken ?: ""
                if (_uiState.value.mode == GameMode.ONLINE && code.isNotBlank() && token.isNotBlank()) {
                    prefs.lastRoomCode = code
                    prefs.lastReconnectToken = token
                    _uiState.update { it.copy(lastRoomCode = code, hasReconnectSession = true) }
                }
                _uiState.update { it.copy(isMatchmaking = false) }
                envelope.state?.let { applyGameState(it) }
            }
            "STATE" -> {
                _uiState.update { it.copy(isMatchmaking = false) }
                envelope.state?.let { applyGameState(it) }
            }
            "MATCHMAKING" -> {
                _uiState.update { it.copy(isMatchmaking = true) }
            }
            "REACTION" -> envelope.reaction?.let { pushReaction(it) }
            "ERROR" -> envelope.message?.let { showToast(it) }
        }
    }

    private fun applyGameState(newState: ClientGameState) {
        val targetScreen = if (newState.phase == GamePhase.LOBBY) AppScreen.LOBBY else AppScreen.GAME_TABLE
        val handIds = newState.myHand.mapTo(mutableSetOf()) { it.id }
        _uiState.update { current ->
            val filteredSelected = if (newState.isMyTurn) {
                current.selectedCardIds.filter { it in handIds }
            } else {
                emptyList()
            }
            current.copy(
                gameState = newState,
                screen = if (current.screen == AppScreen.MENU) current.screen else targetScreen,
                selectedCardIds = filteredSelected,
            )
        }
    }

    private fun pushReaction(reaction: ReactionEvent) {
        _uiState.update { it.copy(activeReactions = (it.activeReactions + reaction).takeLast(6)) }
        viewModelScope.launch {
            delay(2800L)
            _uiState.update { state ->
                state.copy(activeReactions = state.activeReactions.filter { it.id != reaction.id })
            }
        }
    }

    private fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(2600L)
            _uiState.update { if (it.toastMessage == msg) it.copy(toastMessage = null) else it }
        }
    }

    private fun isAuthoritativeLocal(mode: GameMode): Boolean =
        mode == GameMode.OFFLINE || mode == GameMode.LAN_HOST

    private fun generateRoomCode(): String = Random.nextInt(100000, 999999).toString()

    private fun teardownSession() {
        lanDiscovery.stopAdvertising()
        embeddedWsServer?.stop()
        embeddedWsServer = null
        localServer?.stop()
        localServer = null
        connToPlayerId.clear()
        playerIdToConn.clear()
        wsClient.disconnect()
    }

    override fun onCleared() {
        super.onCleared()
        teardownSession()
        lanDiscovery.releaseAll()
    }
}
