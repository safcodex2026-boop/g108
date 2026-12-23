package com.example.domain.engine

import com.example.domain.model.Card
import com.example.domain.model.DeckSize
import com.example.domain.model.GameSettings
import com.example.domain.model.PenaltyType
import com.example.domain.model.Rank
import com.example.domain.model.Suit
import kotlin.random.Random

object Card108Rules {

    const val TARGET_SCORE = 108
    const val HALVED_SCORE = 54
    const val INITIAL_HAND_SIZE = 5
    const val QUEEN_BONUS_POINTS = 30
    const val MAX_PLAYERS = 4
    const val MIN_PLAYERS = 2

    fun createDeck(deckSize: DeckSize, random: Random = Random.Default): MutableList<Card> {
        val ranks = when (deckSize) {
            DeckSize.DECK_36 -> listOf(
                Rank.SIX, Rank.SEVEN, Rank.EIGHT, Rank.NINE, Rank.TEN,
                Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE,
            )
            DeckSize.DECK_54 -> listOf(
                Rank.TWO, Rank.THREE, Rank.FOUR, Rank.FIVE, Rank.SIX,
                Rank.SEVEN, Rank.EIGHT, Rank.NINE, Rank.TEN,
                Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE,
            )
        }
        val deck = mutableListOf<Card>()
        for (suit in Suit.entries) {
            for (rank in ranks) {
                deck.add(Card(id = "${suit.name}_${rank.name}", suit = suit, rank = rank))
            }
        }
        if (deckSize == DeckSize.DECK_54) {
            deck.add(Card(id = "JOKER_RED", suit = Suit.HEARTS, rank = Rank.JOKER))
            deck.add(Card(id = "JOKER_BLACK", suit = Suit.SPADES, rank = Rank.JOKER))
        }
        deck.shuffle(random)
        return deck
    }

    fun isSingleCardPlayable(
        card: Card,
        topCard: Card?,
        orderedSuit: Suit?,
        penaltyType: PenaltyType,
        penaltySuit: Suit?,
    ): Boolean {
        // Opening empty table: absolutely any card can be played first
        if (topCard == null) return true

        // Active penalty handling
        when (penaltyType) {
            PenaltyType.DRAW_KING_SPADES -> return false // Unblockable +4
            PenaltyType.DRAW_SEVEN -> return card.isSeven
            PenaltyType.DRAW_SIX -> {
                if (card.isSix) return true
                // Can counter 6 with a 7 of the active 6's suit!
                val requiredSuit = penaltySuit ?: topCard.suit
                return card.isSeven && card.suit == requiredSuit
            }
            PenaltyType.SKIP_ACE -> return card.isAce
            PenaltyType.NONE -> Unit
        }

        // Normal play (no active penalty)
        if (card.isQueen) return true
        if (card.isJoker) return true

        val activeSuit = orderedSuit ?: topCard.suit
        if (card.suit == activeSuit) return true
        if (!topCard.isJoker && card.rank == topCard.rank) return true
        if (topCard.isJoker) return true // Joker accepts any follow-up card
        return false
    }

    fun isForbiddenAfterDraw(card: Card): Boolean =
        card.isAce || card.isQueen || card.isSix || card.isSeven

    /**
     * Checks whether a card just drawn from the deck can be played immediately this turn.
     * Rules:
     * - Ace (Т), Queen (Д), Six (6), and Seven (7) CANNOT be played immediately after draw.
     * - Card must match the active suit (ordered suit if a Queen is on top, else top discard suit),
     *   or involve a Joker in the 54-card deck.
     */
    fun isDrawnCardPlayableImmediately(
        card: Card,
        topCard: Card?,
        orderedSuit: Suit?,
        penaltyType: PenaltyType,
        penaltySuit: Suit?,
    ): Boolean {
        if (isForbiddenAfterDraw(card)) return false
        if (penaltyType != PenaltyType.NONE) return false
        if (topCard == null) return true
        if (card.isJoker || topCard.isJoker) return true
        val activeSuit = orderedSuit ?: topCard.suit
        return card.suit == activeSuit
    }

    /**
     * Validates a sequence of cards selected by the player for a single move.
     * Order matters: the LAST card in [selected] lands on top of the discard pile.
     * Queen may ONLY be played singly!
     */
    fun isMoveValid(
        selected: List<Card>,
        hand: List<Card>,
        topCard: Card?,
        orderedSuit: Suit?,
        penaltyType: PenaltyType,
        penaltySuit: Suit?,
        drawnCardThisTurnId: String? = null,
    ): Boolean {
        if (selected.isEmpty()) return false
        val handIds = hand.mapTo(mutableSetOf()) { it.id }
        if (selected.any { it.id !in handIds }) return false
        if (selected.map { it.id }.toSet().size != selected.size) return false

        // Strict rule: Queen can ONLY be played one at a time
        if (selected.any { it.isQueen } && selected.size > 1) return false

        // All cards in a multi-discard must have the exact same rank
        val baseRank = selected.first().rank
        if (selected.any { it.rank != baseRank }) return false

        // Post-draw move: drawn card must be included, match active suit, not be A/Q/6/7,
        // and any extra selected cards must share its rank (already verified above).
        if (drawnCardThisTurnId != null) {
            val drawn = hand.firstOrNull { it.id == drawnCardThisTurnId } ?: return false
            if (!isDrawnCardPlayableImmediately(drawn, topCard, orderedSuit, penaltyType, penaltySuit)) {
                return false
            }
            if (selected.none { it.id == drawnCardThisTurnId }) {
                return false
            }
            return true
        }

        // Special check when countering active DRAW_SIX with 7(s):
        // The first card placed onto the table must match the active 6's suit.
        val firstCard = selected.first()
        if (!isSingleCardPlayable(firstCard, topCard, orderedSuit, penaltyType, penaltySuit)) {
            return false
        }
        return true
    }

    /**
     * Checks whether [candidate] can be appended to [currentSelection] during multi-select.
     */
    fun canSelectTogether(
        currentSelection: List<Card>,
        candidate: Card,
        topCard: Card?,
        orderedSuit: Suit?,
        penaltyType: PenaltyType,
        penaltySuit: Suit?,
    ): Boolean {
        if (currentSelection.isEmpty()) {
            return isSingleCardPlayable(candidate, topCard, orderedSuit, penaltyType, penaltySuit)
        }
        if (currentSelection.any { it.id == candidate.id }) return true
        // Queens can only be discarded one at a time
        if (currentSelection.first().isQueen || candidate.isQueen) return false
        return candidate.rank == currentSelection.first().rank
    }

    fun getPlayableCardIds(
        hand: List<Card>,
        topCard: Card?,
        orderedSuit: Suit?,
        penaltyType: PenaltyType,
        penaltySuit: Suit?,
        drawnCardThisTurnId: String? = null,
    ): Set<String> {
        if (drawnCardThisTurnId != null) {
            val drawn = hand.firstOrNull { it.id == drawnCardThisTurnId } ?: return emptySet()
            return if (isDrawnCardPlayableImmediately(drawn, topCard, orderedSuit, penaltyType, penaltySuit)) {
                hand.filter { it.rank == drawn.rank && !it.isQueen }.mapTo(mutableSetOf()) { it.id }
            } else {
                emptySet()
            }
        }
        return hand
            .filter { isSingleCardPlayable(it, topCard, orderedSuit, penaltyType, penaltySuit) }
            .mapTo(mutableSetOf()) { it.id }
    }

    data class MoveEffect(
        val nextPenaltyType: PenaltyType,
        val nextPenaltyDrawCount: Int,
        val nextPenaltySuit: Suit?,
        val requiresSuitChoice: Boolean,
        val clearsOrderedSuit: Boolean,
    )

    fun calculateMoveEffect(
        playedCards: List<Card>,
        remainingHandSize: Int,
        previousPenaltyType: PenaltyType,
        previousPenaltyDrawCount: Int,
        settings: GameSettings,
    ): MoveEffect {
        val lastCard = playedCards.last()
        val count = playedCards.size

        if (lastCard.isQueen) {
            // If player emptied their hand on a Queen, round ends immediately (-30 bonus)
            return MoveEffect(
                nextPenaltyType = PenaltyType.NONE,
                nextPenaltyDrawCount = 0,
                nextPenaltySuit = null,
                requiresSuitChoice = remainingHandSize > 0,
                clearsOrderedSuit = true,
            )
        }

        if (lastCard.isSeven) {
            val base = if (previousPenaltyType == PenaltyType.DRAW_SEVEN || previousPenaltyType == PenaltyType.DRAW_SIX) {
                previousPenaltyDrawCount
            } else 0
            return MoveEffect(
                nextPenaltyType = PenaltyType.DRAW_SEVEN,
                nextPenaltyDrawCount = base + count * 3,
                nextPenaltySuit = lastCard.suit,
                requiresSuitChoice = false,
                clearsOrderedSuit = true,
            )
        }

        if (lastCard.isSix) {
            val base = if (previousPenaltyType == PenaltyType.DRAW_SIX) previousPenaltyDrawCount else 0
            return MoveEffect(
                nextPenaltyType = PenaltyType.DRAW_SIX,
                nextPenaltyDrawCount = base + count,
                nextPenaltySuit = lastCard.suit,
                requiresSuitChoice = false,
                clearsOrderedSuit = true,
            )
        }

        if (lastCard.isAce) {
            return MoveEffect(
                nextPenaltyType = PenaltyType.SKIP_ACE,
                nextPenaltyDrawCount = count,
                nextPenaltySuit = null,
                requiresSuitChoice = false,
                clearsOrderedSuit = true,
            )
        }

        if (settings.kingOfSpadesEnabled && playedCards.any { it.isKingOfSpades }) {
            return MoveEffect(
                nextPenaltyType = PenaltyType.DRAW_KING_SPADES,
                nextPenaltyDrawCount = 4,
                nextPenaltySuit = Suit.SPADES,
                requiresSuitChoice = false,
                clearsOrderedSuit = true,
            )
        }

        return MoveEffect(
            nextPenaltyType = PenaltyType.NONE,
            nextPenaltyDrawCount = 0,
            nextPenaltySuit = null,
            requiresSuitChoice = false,
            clearsOrderedSuit = true,
        )
    }

    fun calculateHandScore(hand: List<Card>): Int = hand.sumOf { it.rank.points }

    data class ScoreUpdate(
        val newScoreBeforeRule: Int,
        val finalScore: Int,
        val halvedBy108: Boolean,
        val eliminatedNow: Boolean,
    )

    fun applyScoreRule(previousScore: Int, delta: Int): ScoreUpdate {
        val beforeRule = previousScore + delta
        return when {
            beforeRule == TARGET_SCORE -> ScoreUpdate(
                newScoreBeforeRule = beforeRule,
                finalScore = HALVED_SCORE,
                halvedBy108 = true,
                eliminatedNow = false,
            )
            beforeRule == -TARGET_SCORE -> ScoreUpdate(
                newScoreBeforeRule = beforeRule,
                finalScore = -HALVED_SCORE,
                halvedBy108 = true,
                eliminatedNow = false,
            )
            beforeRule > TARGET_SCORE -> ScoreUpdate(
                newScoreBeforeRule = beforeRule,
                finalScore = beforeRule,
                halvedBy108 = false,
                eliminatedNow = true,
            )
            else -> ScoreUpdate(
                newScoreBeforeRule = beforeRule,
                finalScore = beforeRule,
                halvedBy108 = false,
                eliminatedNow = false,
            )
        }
    }

    fun pickBestSuit(hand: List<Card>): Suit {
        if (hand.isEmpty()) return Suit.SPADES
        return Suit.entries.maxByOrNull { suit ->
            hand.count { it.suit == suit && !it.isQueen } * 10 +
                hand.count { it.suit == suit }
        } ?: Suit.SPADES
    }
}
