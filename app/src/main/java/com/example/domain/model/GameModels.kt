package com.example.domain.model

import com.squareup.moshi.JsonClass

enum class GameMode {
    OFFLINE,
    LAN_HOST,
    LAN_CLIENT,
    ONLINE,
}

@JsonClass(generateAdapter = false)
enum class GamePhase {
    LOBBY,
    DRAW_FOR_FIRST,
    PLAYING,
    ROUND_OVER,
    MATCH_OVER,
}

@JsonClass(generateAdapter = false)
enum class PenaltyType {
    NONE,
    DRAW_SIX,
    DRAW_SEVEN,
    DRAW_KING_SPADES,
    SKIP_ACE,
}

@JsonClass(generateAdapter = false)
data class PlayerSummary(
    val id: String,
    val name: String,
    val avatarIndex: Int = 0,
    val isBot: Boolean = false,
    val isHost: Boolean = false,
    val isConnected: Boolean = true,
    val isEliminated: Boolean = false,
    val score: Int = 0,
    val cardCount: Int = 0,
    val seatOrder: Int = 0,
)

@JsonClass(generateAdapter = false)
data class DrawCardReveal(
    val seq: Int,
    val playerId: String,
    val playerName: String,
    val card: Card,
    val isWinnerAce: Boolean,
)

@JsonClass(generateAdapter = false)
data class RoundResultRow(
    val playerId: String,
    val playerName: String,
    val avatarIndex: Int,
    val isBot: Boolean,
    val cardsLeft: Int,
    val penaltyCardsDrawnAtEnd: Int,
    val roundDelta: Int,
    val queenFinishBonusCount: Int,
    val previousScore: Int,
    val newScoreBeforeRule: Int,
    val newScore: Int,
    val halvedBy108: Boolean,
    val eliminatedNow: Boolean,
    val isEliminated: Boolean,
    val isRoundWinner: Boolean,
)

@JsonClass(generateAdapter = false)
data class RoundSummary(
    val roundNumber: Int,
    val winnerId: String,
    val winnerName: String,
    val nextFirstPlayerId: String,
    val rows: List<RoundResultRow>,
)

@JsonClass(generateAdapter = false)
data class ReactionEvent(
    val id: String,
    val playerId: String,
    val playerName: String,
    val emoji: String,
    val timestampMs: Long,
)

@JsonClass(generateAdapter = false)
data class LastMoveEvent(
    val seq: Int,
    val playerId: String,
    val playerName: String,
    val action: String, // "PLAY", "DRAW", "PASS", "PENALTY_DRAW", "SKIPPED", "SHUFFLE", "SUIT_ORDER"
    val cards: List<Card> = emptyList(),
    val count: Int = 0,
    val suit: Suit? = null,
    val message: String = "",
)

@JsonClass(generateAdapter = false)
data class ClientGameState(
    val roomCode: String = "",
    val phase: GamePhase = GamePhase.LOBBY,
    val settings: GameSettings = GameSettings(),
    val players: List<PlayerSummary> = emptyList(),
    val myPlayerId: String = "",
    val myHand: List<Card> = emptyList(),
    val playableCardIds: Set<String> = emptySet(),
    val discardTop: List<Card> = emptyList(),
    val orderedSuit: Suit? = null,
    val deckCount: Int = 0,
    val roundNumber: Int = 0,
    val currentTurnPlayerId: String = "",
    val firstPlayerId: String = "",
    val penaltyType: PenaltyType = PenaltyType.NONE,
    val penaltyDrawCount: Int = 0,
    val penaltySuit: Suit? = null,
    val drawnCardThisTurnId: String? = null,
    val drawnCardPlayable: Boolean = false,
    val awaitingSuitChoice: Boolean = false,
    val turnSecondsLeft: Int = 30,
    val turnTotalSeconds: Int = 30,
    val drawForFirstHistory: List<DrawCardReveal> = emptyList(),
    val drawForFirstWinnerId: String? = null,
    val roundSummary: RoundSummary? = null,
    val matchWinnerId: String? = null,
    val lastMove: LastMoveEvent? = null,
    val hostIp: String = "",
) {
    val isMyTurn: Boolean get() = phase == GamePhase.PLAYING && currentTurnPlayerId == myPlayerId
    val isEmptyTableOpening: Boolean get() = discardTop.isEmpty()
    val effectiveSuit: Suit? get() = orderedSuit ?: discardTop.lastOrNull()?.suit
    val topCard: Card? get() = discardTop.lastOrNull()
    val me: PlayerSummary? get() = players.firstOrNull { it.id == myPlayerId }
}

data class LanRoomInfo(
    val id: String,
    val hostName: String,
    val hostIp: String,
    val port: Int,
    val roomCode: String,
    val playerCount: Int,
    val maxPlayers: Int,
    val deckSize: DeckSize,
    val inProgress: Boolean,
    val lastSeenMs: Long = System.currentTimeMillis(),
)
