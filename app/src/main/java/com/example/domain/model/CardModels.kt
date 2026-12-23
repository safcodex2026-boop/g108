package com.example.domain.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = false)
enum class Suit(val symbol: String, val labelRu: String, val isRed: Boolean) {
    SPADES("♠", "Пики", false),
    CLUBS("♣", "Трефы", false),
    DIAMONDS("♦", "Бубны", true),
    HEARTS("♥", "Черви", true),
}

@JsonClass(generateAdapter = false)
enum class Rank(val label: String, val points: Int) {
    TWO("2", 2),
    THREE("3", 3),
    FOUR("4", 4),
    FIVE("5", 5),
    SIX("6", 6),
    SEVEN("7", 7),
    EIGHT("8", 8),
    NINE("9", 9),
    TEN("10", 10),
    JACK("В", 2),
    QUEEN("Д", 30),
    KING("К", 4),
    ACE("Т", 11),
    JOKER("Дж", 15),
}

@JsonClass(generateAdapter = false)
data class Card(
    val id: String,
    val suit: Suit,
    val rank: Rank,
) {
    val isJoker: Boolean get() = rank == Rank.JOKER
    val isQueen: Boolean get() = rank == Rank.QUEEN
    val isAce: Boolean get() = rank == Rank.ACE
    val isSix: Boolean get() = rank == Rank.SIX
    val isSeven: Boolean get() = rank == Rank.SEVEN
    val isKingOfSpades: Boolean get() = rank == Rank.KING && suit == Suit.SPADES

    val displayName: String
        get() = if (isJoker) "Джокер" else "${rank.label}${suit.symbol}"
}

@JsonClass(generateAdapter = false)
enum class DeckSize(val count: Int, val labelRu: String) {
    DECK_36(36, "36 карт"),
    DECK_54(54, "54 карты"),
}

@JsonClass(generateAdapter = false)
data class GameSettings(
    val deckSize: DeckSize = DeckSize.DECK_36,
    val kingOfSpadesEnabled: Boolean = true,
    val turnTimeoutSeconds: Int = 30,
)
