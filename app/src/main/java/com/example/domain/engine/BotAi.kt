package com.example.domain.engine

import com.example.domain.model.Card
import com.example.domain.model.PenaltyType
import com.example.domain.model.Rank
import com.example.domain.model.Suit

sealed class BotDecision {
    data class PlayCards(val cards: List<Card>, val chosenSuit: Suit? = null) : BotDecision()
    data object DrawOrTakePenalty : BotDecision()
    data object Pass : BotDecision()
}

object BotAi {

    fun decideMove(
        hand: List<Card>,
        topCard: Card?,
        orderedSuit: Suit?,
        penaltyType: PenaltyType,
        penaltySuit: Suit?,
        drawnCardThisTurnId: String?,
        kingOfSpadesEnabled: Boolean,
    ): BotDecision {
        // If player already drew a card this turn
        if (drawnCardThisTurnId != null) {
            val drawn = hand.firstOrNull { it.id == drawnCardThisTurnId }
            if (drawn != null && Card108Rules.isDrawnCardPlayableImmediately(drawn, topCard, orderedSuit, penaltyType, penaltySuit)) {
                val sameRank = hand.filter { it.rank == drawn.rank && !it.isQueen && it.id != drawn.id }
                val preferredSuit = Card108Rules.pickBestSuit(hand.filter { it.rank != drawn.rank })
                val combo = (listOf(drawn) + sameRank).sortedBy { if (it.suit == preferredSuit) 1 else 0 }
                return BotDecision.PlayCards(combo, null)
            }
            return BotDecision.Pass
        }

        val playable = hand.filter {
            Card108Rules.isSingleCardPlayable(it, topCard, orderedSuit, penaltyType, penaltySuit)
        }
        if (playable.isEmpty()) {
            return BotDecision.DrawOrTakePenalty
        }

        // Winning immediately with a Queen (-30 bonus) is highest priority!
        val queens = playable.filter { it.isQueen }
        if (hand.size == 1 && queens.isNotEmpty()) {
            return BotDecision.PlayCards(listOf(queens.first()), null)
        }

        // Group playable non-queens by rank to support multi-discard
        val nonQueenPlayable = playable.filter { !it.isQueen }
        if (nonQueenPlayable.isNotEmpty()) {
            val groups = nonQueenPlayable.map { starter ->
                val sameRank = hand.filter { !it.isQueen && it.rank == starter.rank && it.id != starter.id }
                // Order cards: starter first, then rest ordered so the final top card matches our strongest suit
                val preferredSuit = Card108Rules.pickBestSuit(hand.filter { it.rank != starter.rank })
                val tail = sameRank.sortedBy { if (it.suit == preferredSuit) 1 else 0 }
                listOf(starter) + tail
            }

            val bestGroup = groups.maxByOrNull { move ->
                val last = move.last()
                val remaining = hand.size - move.size
                var score = move.sumOf { it.rank.points } * 2 + move.size * 18
                if (remaining == 0) score += 1000
                if (remaining == 1 && hand.any { it.isQueen && it.id !in move.map { c -> c.id } }) {
                    score += 500 // Set up Queen finish!
                }
                if (kingOfSpadesEnabled && move.any { it.isKingOfSpades }) score += 28
                if (last.isSeven) score += 20
                if (last.isSix) score += 10
                if (last.isAce) score += 15
                // Slight preference to leave preferred suit on top
                val remHand = hand.filter { c -> move.none { it.id == c.id } }
                score += remHand.count { it.suit == last.suit } * 5
                score
            }

            if (bestGroup != null) {
                return BotDecision.PlayCards(bestGroup, null)
            }
        }

        // Otherwise play a Queen if available
        if (queens.isNotEmpty()) {
            val queen = queens.first()
            val remaining = hand.filter { it.id != queen.id }
            return BotDecision.PlayCards(listOf(queen), Card108Rules.pickBestSuit(remaining))
        }

        return BotDecision.DrawOrTakePenalty
    }

    fun chooseSuit(hand: List<Card>): Suit = Card108Rules.pickBestSuit(hand)

    val botNames = listOf("Алексей", "Марина", "Дмитрий", "София", "Максим", "Елена")
    fun pickBotName(existingNames: Set<String>): String =
        botNames.firstOrNull { it !in existingNames } ?: "Бот ${(existingNames.size + 1)}"

    fun isHighRiskCard(card: Card): Boolean = card.rank == Rank.QUEEN || card.rank == Rank.ACE || card.isSeven
}
