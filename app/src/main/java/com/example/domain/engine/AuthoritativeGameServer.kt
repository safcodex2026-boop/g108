package com.example.domain.engine

import com.example.domain.model.Card
import com.example.domain.model.ClientGameState
import com.example.domain.model.DeckSize
import com.example.domain.model.DrawCardReveal
import com.example.domain.model.GamePhase
import com.example.domain.model.GameSettings
import com.example.domain.model.LastMoveEvent
import com.example.domain.model.PenaltyType
import com.example.domain.model.PlayerSummary
import com.example.domain.model.ReactionEvent
import com.example.domain.model.RoundResultRow
import com.example.domain.model.RoundSummary
import com.example.domain.model.Suit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import kotlin.random.Random

/**
 * Single source of truth, anti-cheat, server-authoritative game engine for "108".
 * Runs identically in Offline mode (in-process) and LAN Host mode (behind EmbeddedWebSocketServer).
 */
class AuthoritativeGameServer(
    private val scope: CoroutineScope,
    val roomCode: String,
    var hostIp: String = "",
    private val random: Random = Random.Default,
    private val onStateChanged: (playerStates: Map<String, ClientGameState>) -> Unit,
    private val onReaction: (ReactionEvent) -> Unit,
    private val onErrorForPlayer: (playerId: String, message: String) -> Unit = { _, _ -> },
    private val onLobbyUpdated: (playerCount: Int, deckSize: DeckSize, inProgress: Boolean) -> Unit = { _, _, _ -> },
) {
    private data class ServerPlayer(
        val id: String,
        var name: String,
        var avatarIndex: Int,
        val isBot: Boolean,
        val isHost: Boolean,
        var isConnected: Boolean = true,
        var isEliminated: Boolean = false,
        var score: Int = 0,
        var seatOrder: Int = 0,
        val reconnectToken: String = UUID.randomUUID().toString(),
        val hand: MutableList<Card> = mutableListOf(),
    )

    private val mutex = Mutex()
    private val players = mutableListOf<ServerPlayer>()
    private var settings = GameSettings()
    private var phase = GamePhase.LOBBY

    private var deck = mutableListOf<Card>()
    private val discardPile = mutableListOf<Card>()
    private var orderedSuit: Suit? = null

    private var roundNumber = 0
    private var firstPlayerId = ""
    private var currentTurnPlayerId = ""

    private var penaltyType = PenaltyType.NONE
    private var penaltyDrawCount = 0
    private var penaltySuit: Suit? = null

    private var drawnCardThisTurnId: String? = null
    private var awaitingSuitChoice = false
    private var turnSecondsLeft = 30

    private val drawForFirstHistory = mutableListOf<DrawCardReveal>()
    private var drawForFirstWinnerId: String? = null

    private var roundSummary: RoundSummary? = null
    private var matchWinnerId: String? = null
    private var lastMove: LastMoveEvent? = null
    private var moveSeq = 0

    private var turnTimerJob: Job? = null
    private var botActionJob: Job? = null
    private var ceremonyJob: Job? = null

    data class JoinResult(
        val success: Boolean,
        val playerId: String = "",
        val reconnectToken: String = "",
        val error: String = "",
    )

    suspend fun addHost(name: String, avatarIndex: Int): JoinResult = mutex.withLock {
        val id = "p_host_${UUID.randomUUID().toString().take(6)}"
        val player = ServerPlayer(
            id = id,
            name = name.ifBlank { "Игрок" },
            avatarIndex = avatarIndex,
            isBot = false,
            isHost = true,
            seatOrder = players.size,
        )
        players.add(player)
        broadcastLocked()
        return JoinResult(true, player.id, player.reconnectToken)
    }

    suspend fun joinHuman(
        name: String,
        avatarIndex: Int,
        reconnectToken: String? = null,
    ): JoinResult = mutex.withLock {
        // Attempt reconnection by token first
        if (!reconnectToken.isNullOrBlank()) {
            val existing = players.firstOrNull { !it.isBot && it.reconnectToken == reconnectToken }
            if (existing != null) {
                existing.isConnected = true
                existing.name = name.ifBlank { existing.name }
                broadcastLocked()
                return JoinResult(true, existing.id, existing.reconnectToken)
            }
        }
        if (phase != GamePhase.LOBBY) {
            return JoinResult(false, error = "Партия уже началась")
        }
        if (players.size >= Card108Rules.MAX_PLAYERS) {
            return JoinResult(false, error = "Комната заполнена (максимум 4 игрока)")
        }
        val id = "p_${UUID.randomUUID().toString().take(6)}"
        val player = ServerPlayer(
            id = id,
            name = name.ifBlank { "Игрок ${players.size + 1}" },
            avatarIndex = avatarIndex,
            isBot = false,
            isHost = false,
            seatOrder = players.size,
        )
        players.add(player)
        broadcastLocked()
        return JoinResult(true, player.id, player.reconnectToken)
    }

    suspend fun disconnectPlayer(playerId: String) = mutex.withLock {
        val p = players.firstOrNull { it.id == playerId } ?: return
        p.isConnected = false
        if (phase == GamePhase.LOBBY && !p.isHost) {
            players.removeAll { it.id == playerId }
            reindexSeatsLocked()
        }
        broadcastLocked()
    }

    suspend fun addBot(requesterId: String) = mutex.withLock {
        if (phase != GamePhase.LOBBY) return
        val requester = players.firstOrNull { it.id == requesterId }
        if (requester != null && !requester.isHost) return
        if (players.size >= Card108Rules.MAX_PLAYERS) return
        val usedNames = players.mapTo(mutableSetOf()) { it.name }
        val bot = ServerPlayer(
            id = "bot_${UUID.randomUUID().toString().take(6)}",
            name = BotAi.pickBotName(usedNames),
            avatarIndex = (players.size + 1) % 6,
            isBot = true,
            isHost = false,
            seatOrder = players.size,
        )
        players.add(bot)
        broadcastLocked()
    }

    suspend fun removeBot(requesterId: String, botId: String) = mutex.withLock {
        if (phase != GamePhase.LOBBY) return
        val requester = players.firstOrNull { it.id == requesterId }
        if (requester != null && !requester.isHost) return
        players.removeAll { it.id == botId && it.isBot }
        reindexSeatsLocked()
        broadcastLocked()
    }

    suspend fun updateSettings(requesterId: String, newSettings: GameSettings) = mutex.withLock {
        if (phase != GamePhase.LOBBY) return
        val requester = players.firstOrNull { it.id == requesterId }
        if (requester != null && !requester.isHost) return
        settings = newSettings.copy(turnTimeoutSeconds = newSettings.turnTimeoutSeconds.coerceIn(15, 60))
        broadcastLocked()
    }

    suspend fun startMatch(requesterId: String) = mutex.withLock {
        val requester = players.firstOrNull { it.id == requesterId }
        if (requester != null && !requester.isHost) return
        if (players.size < Card108Rules.MIN_PLAYERS) {
            onErrorForPlayer(requesterId, "Нужно минимум 2 игрока")
            return
        }
        resetMatchStateLocked()
        phase = GamePhase.DRAW_FOR_FIRST
        drawForFirstHistory.clear()
        drawForFirstWinnerId = null
        broadcastLocked()
        launchDrawForFirstCeremony()
    }

    suspend fun restartMatch(requesterId: String) = mutex.withLock {
        val requester = players.firstOrNull { it.id == requesterId }
        if (requester != null && !requester.isHost) return
        resetMatchStateLocked()
        phase = GamePhase.DRAW_FOR_FIRST
        drawForFirstHistory.clear()
        drawForFirstWinnerId = null
        broadcastLocked()
        launchDrawForFirstCeremony()
    }

    suspend fun startNextRound(requesterId: String) = mutex.withLock {
        if (phase != GamePhase.ROUND_OVER) return
        val requester = players.firstOrNull { it.id == requesterId }
        if (requester != null && !requester.isHost && !players.firstOrNull { it.isHost }?.let { !it.isConnected }.let { it == true }) {
            // Allow host or any player if host is offline
            if (players.any { it.isHost && it.isConnected }) return
        }
        beginRoundLocked()
    }

    suspend fun playCards(playerId: String, cardIds: List<String>, chosenSuit: Suit? = null) = mutex.withLock {
        if (phase != GamePhase.PLAYING) return
        if (currentTurnPlayerId != playerId) {
            onErrorForPlayer(playerId, "Сейчас не ваш ход")
            return
        }
        if (awaitingSuitChoice) {
            onErrorForPlayer(playerId, "Сначала выберите масть")
            return
        }
        val player = players.firstOrNull { it.id == playerId } ?: return
        val selected = cardIds.mapNotNull { id -> player.hand.firstOrNull { it.id == id } }
        if (selected.size != cardIds.size) {
            onErrorForPlayer(playerId, "Выбранные карты не найдены")
            return
        }
        val valid = Card108Rules.isMoveValid(
            selected = selected,
            hand = player.hand,
            topCard = discardPile.lastOrNull(),
            orderedSuit = orderedSuit,
            penaltyType = penaltyType,
            penaltySuit = penaltySuit,
            drawnCardThisTurnId = drawnCardThisTurnId,
        )
        if (!valid) {
            val errorMsg = if (selected.any { it.isQueen } && selected.size > 1) {
                "Даму можно сбрасывать только по одной"
            } else {
                "Недопустимый ход"
            }
            onErrorForPlayer(playerId, errorMsg)
            return
        }

        applyPlayLocked(player, selected, chosenSuit)
    }

    suspend fun chooseSuit(playerId: String, suit: Suit) = mutex.withLock {
        if (phase != GamePhase.PLAYING) return
        if (currentTurnPlayerId != playerId || !awaitingSuitChoice) return
        val player = players.firstOrNull { it.id == playerId } ?: return
        orderedSuit = suit
        awaitingSuitChoice = false
        recordMoveLocked(
            player = player,
            action = "SUIT_ORDER",
            suit = suit,
            message = "${player.name} заказал(а) ${suit.labelRu}",
        )
        advanceTurnLocked()
    }

    suspend fun drawOrTakePenalty(playerId: String) = mutex.withLock {
        if (phase != GamePhase.PLAYING) return
        if (currentTurnPlayerId != playerId) return
        if (awaitingSuitChoice) return
        val player = players.firstOrNull { it.id == playerId } ?: return

        when (penaltyType) {
            PenaltyType.DRAW_SIX, PenaltyType.DRAW_SEVEN, PenaltyType.DRAW_KING_SPADES -> {
                val count = penaltyDrawCount.coerceAtLeast(1)
                val drawn = drawMultipleCardsLocked(count)
                player.hand.addAll(drawn)
                sortHand(player.hand)
                penaltyType = PenaltyType.NONE
                penaltyDrawCount = 0
                penaltySuit = null
                recordMoveLocked(
                    player = player,
                    action = "PENALTY_DRAW",
                    count = drawn.size,
                    message = "${player.name} берёт штраф: +${drawn.size}",
                )
                advanceTurnLocked()
            }
            PenaltyType.SKIP_ACE -> {
                penaltyType = PenaltyType.NONE
                penaltyDrawCount = 0
                penaltySuit = null
                recordMoveLocked(
                    player = player,
                    action = "SKIPPED",
                    message = "${player.name} пропускает ход",
                )
                advanceTurnLocked()
            }
            PenaltyType.NONE -> {
                if (drawnCardThisTurnId != null) {
                    onErrorForPlayer(playerId, "Вы уже взяли карту в этом ходе")
                    return
                }
                val card = drawSingleCardLocked()
                if (card == null) {
                    recordMoveLocked(
                        player = player,
                        action = "PASS",
                        message = "Колода пуста — пас",
                    )
                    advanceTurnLocked()
                    return
                }
                player.hand.add(card)
                sortHand(player.hand)
                drawnCardThisTurnId = card.id
                val canPlay = Card108Rules.isDrawnCardPlayableImmediately(
                    card = card,
                    topCard = discardPile.lastOrNull(),
                    orderedSuit = orderedSuit,
                    penaltyType = penaltyType,
                    penaltySuit = penaltySuit,
                )
                recordMoveLocked(
                    player = player,
                    action = "DRAW",
                    count = 1,
                    message = "${player.name} взял(а) карту",
                )
                if (!canPlay) {
                    // Wait briefly so player sees the drawn card, then auto-pass if human (or right away for bot)
                    broadcastLocked()
                    if (player.isBot) {
                        advanceTurnLocked()
                    }
                    // Human can press "Пас" or wait a couple seconds — let's reset timer to 6s so game flows briskly
                    else {
                        turnSecondsLeft = minOf(turnSecondsLeft, 6)
                        restartTimersLocked()
                    }
                } else {
                    broadcastLocked()
                }
            }
        }
    }

    suspend fun passTurn(playerId: String) = mutex.withLock {
        if (phase != GamePhase.PLAYING) return
        if (currentTurnPlayerId != playerId) return
        if (awaitingSuitChoice) return
        val player = players.firstOrNull { it.id == playerId } ?: return

        if (penaltyType == PenaltyType.SKIP_ACE) {
            penaltyType = PenaltyType.NONE
            penaltyDrawCount = 0
            penaltySuit = null
            recordMoveLocked(player, "SKIPPED", message = "${player.name} пропускает ход")
            advanceTurnLocked()
            return
        }

        if (drawnCardThisTurnId == null) {
            onErrorForPlayer(playerId, "Сначала возьмите карту из колоды")
            return
        }
        recordMoveLocked(player, "PASS", message = "${player.name} пасует")
        advanceTurnLocked()
    }

    suspend fun sendReaction(playerId: String, emoji: String) = mutex.withLock {
        val player = players.firstOrNull { it.id == playerId } ?: return
        val safeEmoji = emoji.trim().take(8)
        if (safeEmoji.isEmpty()) return
        onReaction(
            ReactionEvent(
                id = UUID.randomUUID().toString(),
                playerId = player.id,
                playerName = player.name,
                emoji = safeEmoji,
                timestampMs = System.currentTimeMillis(),
            ),
        )
    }

    fun getCurrentStateFor(playerId: String): ClientGameState {
        return buildClientStateLocked(playerId)
    }

    fun stop() {
        turnTimerJob?.cancel()
        botActionJob?.cancel()
        ceremonyJob?.cancel()
    }

    private fun resetMatchStateLocked() {
        turnTimerJob?.cancel()
        botActionJob?.cancel()
        ceremonyJob?.cancel()
        roundNumber = 0
        firstPlayerId = ""
        currentTurnPlayerId = ""
        matchWinnerId = null
        roundSummary = null
        discardPile.clear()
        deck.clear()
        orderedSuit = null
        penaltyType = PenaltyType.NONE
        penaltyDrawCount = 0
        penaltySuit = null
        drawnCardThisTurnId = null
        awaitingSuitChoice = false
        for (p in players) {
            p.score = 0
            p.isEliminated = false
            p.hand.clear()
        }
    }

    private fun launchDrawForFirstCeremony() {
        ceremonyJob?.cancel()
        ceremonyJob = scope.launch {
            val ceremonyDeck = Card108Rules.createDeck(settings.deckSize, random)
            var index = 0
            var seq = 0
            var winnerId: String? = null

            while (winnerId == null) {
                if (ceremonyDeck.isEmpty()) {
                    ceremonyDeck.addAll(Card108Rules.createDeck(settings.deckSize, random))
                }
                val card = ceremonyDeck.removeAt(ceremonyDeck.lastIndex)
                val player = mutex.withLock {
                    if (phase != GamePhase.DRAW_FOR_FIRST || players.isEmpty()) return@withLock null
                    val p = players[index % players.size]
                    val isWinner = card.isAce
                    drawForFirstHistory.add(
                        DrawCardReveal(
                            seq = ++seq,
                            playerId = p.id,
                            playerName = p.name,
                            card = card,
                            isWinnerAce = isWinner,
                        ),
                    )
                    if (isWinner) {
                        winnerId = p.id
                        drawForFirstWinnerId = p.id
                        firstPlayerId = p.id
                    }
                    broadcastLocked()
                    p
                } ?: return@launch

                index++
                delay(if (card.isAce) 1500L else 620L)
            }

            mutex.withLock {
                if (phase == GamePhase.DRAW_FOR_FIRST) {
                    beginRoundLocked()
                }
            }
        }
    }

    private fun beginRoundLocked() {
        turnTimerJob?.cancel()
        botActionJob?.cancel()

        roundNumber++
        roundSummary = null
        discardPile.clear()
        orderedSuit = null
        penaltyType = PenaltyType.NONE
        penaltyDrawCount = 0
        penaltySuit = null
        drawnCardThisTurnId = null
        awaitingSuitChoice = false

        deck = Card108Rules.createDeck(settings.deckSize, random)
        val active = activePlayersLocked()
        for (p in players) p.hand.clear()

        // Deal 5 cards to each active player. Discard pile stays EMPTY!
        repeat(Card108Rules.INITIAL_HAND_SIZE) {
            for (p in active) {
                val c = drawSingleCardLocked()
                if (c != null) p.hand.add(c)
            }
        }
        for (p in active) sortHand(p.hand)

        // Ensure firstPlayerId is still active
        if (active.none { it.id == firstPlayerId }) {
            firstPlayerId = active.first().id
        }
        currentTurnPlayerId = firstPlayerId
        phase = GamePhase.PLAYING
        turnSecondsLeft = settings.turnTimeoutSeconds
        recordMoveLocked(
            player = active.first { it.id == firstPlayerId },
            action = "ROUND_START",
            message = "Раунд $roundNumber! Первый ход: ${active.first { it.id == firstPlayerId }.name}",
        )
        broadcastLocked()
        restartTimersLocked()
        maybeScheduleBotTurnLocked()
    }

    private fun applyPlayLocked(player: ServerPlayer, played: List<Card>, chosenSuit: Suit?) {
        val playedIds = played.mapTo(mutableSetOf()) { it.id }
        player.hand.removeAll { it.id in playedIds }
        discardPile.addAll(played)
        drawnCardThisTurnId = null

        val effect = Card108Rules.calculateMoveEffect(
            playedCards = played,
            remainingHandSize = player.hand.size,
            previousPenaltyType = penaltyType,
            previousPenaltyDrawCount = penaltyDrawCount,
            settings = settings,
        )

        if (effect.clearsOrderedSuit) orderedSuit = null
        penaltyType = effect.nextPenaltyType
        penaltyDrawCount = effect.nextPenaltyDrawCount
        penaltySuit = effect.nextPenaltySuit

        val lastCard = played.last()
        val label = if (played.size > 1) {
            "${player.name} сбросил(а) ${played.joinToString(" ") { it.displayName }}"
        } else {
            "${player.name} кладёт ${lastCard.displayName}"
        }
        recordMoveLocked(player, "PLAY", cards = played, count = played.size, message = label)

        // Did the player win the round?
        if (player.hand.isEmpty()) {
            finishRoundLocked(winner = player, lastPlayed = played)
            return
        }

        // Did they play a Queen?
        if (effect.requiresSuitChoice) {
            if (chosenSuit != null) {
                orderedSuit = chosenSuit
                awaitingSuitChoice = false
                recordMoveLocked(
                    player = player,
                    action = "SUIT_ORDER",
                    suit = chosenSuit,
                    message = "${player.name} заказал(а) ${chosenSuit.labelRu}",
                )
                advanceTurnLocked()
            } else {
                awaitingSuitChoice = true
                turnSecondsLeft = settings.turnTimeoutSeconds
                broadcastLocked()
                restartTimersLocked()
                if (player.isBot || !player.isConnected) {
                    scheduleBotActionLocked(delayMs = 500L)
                }
            }
            return
        }

        advanceTurnLocked()
    }

    private fun finishRoundLocked(winner: ServerPlayer, lastPlayed: List<Card>) {
        turnTimerJob?.cancel()
        botActionJob?.cancel()
        awaitingSuitChoice = false
        drawnCardThisTurnId = null

        // Rule: Finishing on 6, 7, or King of Spades forces the next player to draw penalty cards BEFORE scoring!
        var penalizedPlayerId: String? = null
        var penalizedCount = 0
        if (penaltyType == PenaltyType.DRAW_SIX ||
            penaltyType == PenaltyType.DRAW_SEVEN ||
            penaltyType == PenaltyType.DRAW_KING_SPADES
        ) {
            val nextPlayer = nextActivePlayerLocked(winner.id)
            if (nextPlayer != null && nextPlayer.id != winner.id) {
                val drawn = drawMultipleCardsLocked(penaltyDrawCount)
                nextPlayer.hand.addAll(drawn)
                penalizedPlayerId = nextPlayer.id
                penalizedCount = drawn.size
            }
        }

        val queenFinishCount = lastPlayed.count { it.isQueen }
        val rows = mutableListOf<RoundResultRow>()

        for (p in players) {
            if (p.isEliminated) {
                rows.add(
                    RoundResultRow(
                        playerId = p.id,
                        playerName = p.name,
                        avatarIndex = p.avatarIndex,
                        isBot = p.isBot,
                        cardsLeft = 0,
                        penaltyCardsDrawnAtEnd = 0,
                        roundDelta = 0,
                        queenFinishBonusCount = 0,
                        previousScore = p.score,
                        newScoreBeforeRule = p.score,
                        newScore = p.score,
                        halvedBy108 = false,
                        eliminatedNow = false,
                        isEliminated = true,
                        isRoundWinner = false,
                    ),
                )
                continue
            }

            val isWinner = p.id == winner.id
            val delta = if (isWinner) {
                -(queenFinishCount * Card108Rules.QUEEN_BONUS_POINTS)
            } else {
                Card108Rules.calculateHandScore(p.hand)
            }

            val update = Card108Rules.applyScoreRule(p.score, delta)
            val prev = p.score
            p.score = update.finalScore
            if (update.eliminatedNow) p.isEliminated = true

            rows.add(
                RoundResultRow(
                    playerId = p.id,
                    playerName = p.name,
                    avatarIndex = p.avatarIndex,
                    isBot = p.isBot,
                    cardsLeft = p.hand.size,
                    penaltyCardsDrawnAtEnd = if (p.id == penalizedPlayerId) penalizedCount else 0,
                    roundDelta = delta,
                    queenFinishBonusCount = if (isWinner) queenFinishCount else 0,
                    previousScore = prev,
                    newScoreBeforeRule = update.newScoreBeforeRule,
                    newScore = update.finalScore,
                    halvedBy108 = update.halvedBy108,
                    eliminatedNow = update.eliminatedNow,
                    isEliminated = p.isEliminated,
                    isRoundWinner = isWinner,
                ),
            )
        }

        // Determine who starts next round: winner of this round (if not eliminated, else next active)
        val remainingActive = activePlayersLocked()
        val nextFirst = if (!winner.isEliminated) {
            winner.id
        } else {
            nextActivePlayerLocked(winner.id)?.id ?: remainingActive.firstOrNull()?.id ?: winner.id
        }
        firstPlayerId = nextFirst

        roundSummary = RoundSummary(
            roundNumber = roundNumber,
            winnerId = winner.id,
            winnerName = winner.name,
            nextFirstPlayerId = nextFirst,
            rows = rows,
        )

        penaltyType = PenaltyType.NONE
        penaltyDrawCount = 0
        penaltySuit = null

        if (remainingActive.size <= 1) {
            matchWinnerId = remainingActive.firstOrNull()?.id ?: winner.id
            phase = GamePhase.MATCH_OVER
        } else {
            phase = GamePhase.ROUND_OVER
        }
        broadcastLocked()
    }

    private fun advanceTurnLocked() {
        drawnCardThisTurnId = null
        awaitingSuitChoice = false
        val next = nextActivePlayerLocked(currentTurnPlayerId)
        if (next == null) return
        currentTurnPlayerId = next.id
        turnSecondsLeft = settings.turnTimeoutSeconds
        broadcastLocked()
        restartTimersLocked()
        maybeScheduleBotTurnLocked()
    }

    private fun restartTimersLocked() {
        turnTimerJob?.cancel()
        if (phase != GamePhase.PLAYING) return
        turnTimerJob = scope.launch {
            while (true) {
                delay(1000L)
                var shouldAutoAct = false
                mutex.withLock {
                    if (phase != GamePhase.PLAYING) return@launch
                    turnSecondsLeft = (turnSecondsLeft - 1).coerceAtLeast(0)
                    broadcastLocked()
                    if (turnSecondsLeft == 0) {
                        shouldAutoAct = true
                    }
                }
                if (shouldAutoAct) {
                    performAutoMove(currentTurnPlayerId)
                    return@launch
                }
            }
        }
    }

    private fun maybeScheduleBotTurnLocked() {
        botActionJob?.cancel()
        if (phase != GamePhase.PLAYING) return
        val current = players.firstOrNull { it.id == currentTurnPlayerId } ?: return
        if (current.isBot) {
            scheduleBotActionLocked(delayMs = random.nextLong(650L, 1250L))
        } else if (!current.isConnected) {
            // Disconnected human gets faster AI takeover after brief grace period
            scheduleBotActionLocked(delayMs = 2500L)
        }
    }

    private fun scheduleBotActionLocked(delayMs: Long) {
        botActionJob?.cancel()
        val targetId = currentTurnPlayerId
        botActionJob = scope.launch {
            delay(delayMs)
            performAutoMove(targetId)
        }
    }

    private suspend fun performAutoMove(playerId: String) = mutex.withLock {
        if (phase != GamePhase.PLAYING || currentTurnPlayerId != playerId) return
        val player = players.firstOrNull { it.id == playerId } ?: return

        if (awaitingSuitChoice) {
            val suit = BotAi.chooseSuit(player.hand)
            orderedSuit = suit
            awaitingSuitChoice = false
            recordMoveLocked(player, "SUIT_ORDER", suit = suit, message = "${player.name} заказал(а) ${suit.labelRu}")
            advanceTurnLocked()
            return
        }

        val decision = BotAi.decideMove(
            hand = player.hand,
            topCard = discardPile.lastOrNull(),
            orderedSuit = orderedSuit,
            penaltyType = penaltyType,
            penaltySuit = penaltySuit,
            drawnCardThisTurnId = drawnCardThisTurnId,
            kingOfSpadesEnabled = settings.kingOfSpadesEnabled,
        )

        when (decision) {
            is BotDecision.PlayCards -> applyPlayLocked(player, decision.cards, decision.chosenSuit)
            BotDecision.DrawOrTakePenalty -> {
                when (penaltyType) {
                    PenaltyType.DRAW_SIX, PenaltyType.DRAW_SEVEN, PenaltyType.DRAW_KING_SPADES -> {
                        val drawn = drawMultipleCardsLocked(penaltyDrawCount.coerceAtLeast(1))
                        player.hand.addAll(drawn)
                        sortHand(player.hand)
                        penaltyType = PenaltyType.NONE
                        penaltyDrawCount = 0
                        penaltySuit = null
                        recordMoveLocked(player, "PENALTY_DRAW", count = drawn.size, message = "${player.name} берёт штраф: +${drawn.size}")
                        advanceTurnLocked()
                    }
                    PenaltyType.SKIP_ACE -> {
                        penaltyType = PenaltyType.NONE
                        penaltyDrawCount = 0
                        penaltySuit = null
                        recordMoveLocked(player, "SKIPPED", message = "${player.name} пропускает ход")
                        advanceTurnLocked()
                    }
                    PenaltyType.NONE -> {
                        if (drawnCardThisTurnId != null) {
                            recordMoveLocked(player, "PASS", message = "${player.name} пасует")
                            advanceTurnLocked()
                            return
                        }
                        val card = drawSingleCardLocked()
                        if (card == null) {
                            recordMoveLocked(player, "PASS", message = "Колода пуста — пас")
                            advanceTurnLocked()
                            return
                        }
                        player.hand.add(card)
                        sortHand(player.hand)
                        drawnCardThisTurnId = card.id
                        recordMoveLocked(player, "DRAW", count = 1, message = "${player.name} взял(а) карту")
                        val playable = Card108Rules.isDrawnCardPlayableImmediately(
                            card, discardPile.lastOrNull(), orderedSuit, penaltyType, penaltySuit,
                        )
                        if (playable) {
                            broadcastLocked()
                            scheduleBotActionLocked(delayMs = 550L)
                        } else {
                            advanceTurnLocked()
                        }
                    }
                }
            }
            BotDecision.Pass -> {
                recordMoveLocked(player, "PASS", message = "${player.name} пасует")
                advanceTurnLocked()
            }
        }
    }

    private fun drawMultipleCardsLocked(count: Int): List<Card> {
        val result = mutableListOf<Card>()
        repeat(count) {
            val c = drawSingleCardLocked() ?: return result
            result.add(c)
        }
        return result
    }

    private fun drawSingleCardLocked(): Card? {
        if (deck.isEmpty()) {
            if (discardPile.size <= 1) return null
            val top = discardPile.removeAt(discardPile.lastIndex)
            deck.addAll(discardPile)
            discardPile.clear()
            discardPile.add(top)
            deck.shuffle(random)
            lastMove = LastMoveEvent(
                seq = ++moveSeq,
                playerId = "",
                playerName = "Стол",
                action = "SHUFFLE",
                message = "Колода перетасована",
            )
        }
        return deck.removeAt(deck.lastIndex)
    }

    private fun activePlayersLocked(): List<ServerPlayer> = players.filter { !it.isEliminated }

    private fun nextActivePlayerLocked(fromPlayerId: String): ServerPlayer? {
        val active = activePlayersLocked()
        if (active.isEmpty()) return null
        val idx = active.indexOfFirst { it.id == fromPlayerId }
        if (idx == -1) return active.first()
        return active[(idx + 1) % active.size]
    }

    private fun reindexSeatsLocked() {
        players.forEachIndexed { idx, p -> p.seatOrder = idx }
    }

    private fun recordMoveLocked(
        player: ServerPlayer,
        action: String,
        cards: List<Card> = emptyList(),
        count: Int = 0,
        suit: Suit? = null,
        message: String,
    ) {
        lastMove = LastMoveEvent(
            seq = ++moveSeq,
            playerId = player.id,
            playerName = player.name,
            action = action,
            cards = cards,
            count = count,
            suit = suit,
            message = message,
        )
    }

    private fun sortHand(hand: MutableList<Card>) {
        hand.sortWith(compareBy({ it.suit.ordinal }, { it.rank.ordinal }))
    }

    private fun broadcastLocked() {
        onLobbyUpdated(players.size, settings.deckSize, phase != GamePhase.LOBBY)
        val map = players.filter { !it.isBot }.associate { it.id to buildClientStateLocked(it.id) }
        onStateChanged(map)
    }

    private fun buildClientStateLocked(forPlayerId: String): ClientGameState {
        val me = players.firstOrNull { it.id == forPlayerId }
        val isMyTurn = phase == GamePhase.PLAYING && currentTurnPlayerId == forPlayerId
        val playableIds = if (me != null && isMyTurn && !awaitingSuitChoice) {
            Card108Rules.getPlayableCardIds(
                hand = me.hand,
                topCard = discardPile.lastOrNull(),
                orderedSuit = orderedSuit,
                penaltyType = penaltyType,
                penaltySuit = penaltySuit,
                drawnCardThisTurnId = drawnCardThisTurnId,
            )
        } else {
            emptySet()
        }

        val drawnPlayable = if (me != null && isMyTurn && drawnCardThisTurnId != null) {
            val c = me.hand.firstOrNull { it.id == drawnCardThisTurnId }
            c != null && Card108Rules.isDrawnCardPlayableImmediately(
                c, discardPile.lastOrNull(), orderedSuit, penaltyType, penaltySuit,
            )
        } else false

        return ClientGameState(
            roomCode = roomCode,
            phase = phase,
            settings = settings,
            players = players.map {
                PlayerSummary(
                    id = it.id,
                    name = it.name,
                    avatarIndex = it.avatarIndex,
                    isBot = it.isBot,
                    isHost = it.isHost,
                    isConnected = it.isConnected,
                    isEliminated = it.isEliminated,
                    score = it.score,
                    cardCount = it.hand.size,
                    seatOrder = it.seatOrder,
                )
            },
            myPlayerId = forPlayerId,
            myHand = me?.hand?.toList() ?: emptyList(),
            playableCardIds = playableIds,
            discardTop = discardPile.takeLast(3),
            orderedSuit = orderedSuit,
            deckCount = deck.size,
            roundNumber = roundNumber,
            currentTurnPlayerId = currentTurnPlayerId,
            firstPlayerId = firstPlayerId,
            penaltyType = penaltyType,
            penaltyDrawCount = penaltyDrawCount,
            penaltySuit = penaltySuit,
            drawnCardThisTurnId = drawnCardThisTurnId,
            drawnCardPlayable = drawnPlayable,
            awaitingSuitChoice = isMyTurn && awaitingSuitChoice,
            turnSecondsLeft = turnSecondsLeft,
            turnTotalSeconds = settings.turnTimeoutSeconds,
            drawForFirstHistory = drawForFirstHistory.toList(),
            drawForFirstWinnerId = drawForFirstWinnerId,
            roundSummary = roundSummary,
            matchWinnerId = matchWinnerId,
            lastMove = lastMove,
            hostIp = hostIp,
        )
    }
}
