package com.example

import com.example.domain.engine.Card108Rules
import com.example.domain.model.Card
import com.example.domain.model.DeckSize
import com.example.domain.model.GameSettings
import com.example.domain.model.PenaltyType
import com.example.domain.model.Rank
import com.example.domain.model.Suit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Card108RulesTest {

    private fun c(suit: Suit, rank: Rank) = Card("${suit.name}_${rank.name}", suit, rank)

    @Test
    fun deckSizesMatchSpecification() {
        val d36 = Card108Rules.createDeck(DeckSize.DECK_36)
        val d54 = Card108Rules.createDeck(DeckSize.DECK_54)
        assertEquals(36, d36.size)
        assertEquals(54, d54.size)
        assertEquals(2, d54.count { it.isJoker })
    }

    @Test
    fun emptyTableAcceptsAnyCard() {
        val hand = listOf(c(Suit.CLUBS, Rank.NINE), c(Suit.HEARTS, Rank.QUEEN))
        assertTrue(Card108Rules.isSingleCardPlayable(hand[0], null, null, PenaltyType.NONE, null))
        assertTrue(Card108Rules.isSingleCardPlayable(hand[1], null, null, PenaltyType.NONE, null))
    }

    @Test
    fun queenCanOnlyBePlayedOneAtATime() {
        val q1 = c(Suit.HEARTS, Rank.QUEEN)
        val q2 = c(Suit.SPADES, Rank.QUEEN)
        val top = c(Suit.DIAMONDS, Rank.EIGHT)
        assertTrue(Card108Rules.isMoveValid(listOf(q1), listOf(q1, q2), top, null, PenaltyType.NONE, null))
        assertFalse(Card108Rules.isMoveValid(listOf(q1, q2), listOf(q1, q2), top, null, PenaltyType.NONE, null))
    }

    @Test
    fun nonQueenMultiDiscardIsAllowedAndRespectsOrder() {
        val nineClubs = c(Suit.CLUBS, Rank.NINE)
        val nineHearts = c(Suit.HEARTS, Rank.NINE)
        val top = c(Suit.CLUBS, Rank.TEN)
        assertTrue(
            Card108Rules.isMoveValid(
                selected = listOf(nineClubs, nineHearts),
                hand = listOf(nineClubs, nineHearts),
                topCard = top,
                orderedSuit = null,
                penaltyType = PenaltyType.NONE,
                penaltySuit = null,
            ),
        )
        // Wrong starter suit/rank first should fail
        assertFalse(
            Card108Rules.isMoveValid(
                selected = listOf(nineHearts, nineClubs),
                hand = listOf(nineClubs, nineHearts),
                topCard = top,
                orderedSuit = null,
                penaltyType = PenaltyType.NONE,
                penaltySuit = null,
            ),
        )
    }

    @Test
    fun sixCanBeCounteredByAnySixOrSameSuitSeven() {
        val topSix = c(Suit.HEARTS, Rank.SIX)
        val sixSpades = c(Suit.SPADES, Rank.SIX)
        val sevenHearts = c(Suit.HEARTS, Rank.SEVEN)
        val sevenClubs = c(Suit.CLUBS, Rank.SEVEN)
        assertTrue(Card108Rules.isSingleCardPlayable(sixSpades, topSix, null, PenaltyType.DRAW_SIX, Suit.HEARTS))
        assertTrue(Card108Rules.isSingleCardPlayable(sevenHearts, topSix, null, PenaltyType.DRAW_SIX, Suit.HEARTS))
        assertFalse(Card108Rules.isSingleCardPlayable(sevenClubs, topSix, null, PenaltyType.DRAW_SIX, Suit.HEARTS))
    }

    @Test
    fun sevenEscalatesSixPenaltyByThreePerCard() {
        val eff = Card108Rules.calculateMoveEffect(
            playedCards = listOf(c(Suit.HEARTS, Rank.SEVEN), c(Suit.SPADES, Rank.SEVEN)),
            remainingHandSize = 2,
            previousPenaltyType = PenaltyType.DRAW_SIX,
            previousPenaltyDrawCount = 2,
            settings = GameSettings(),
        )
        assertEquals(PenaltyType.DRAW_SEVEN, eff.nextPenaltyType)
        assertEquals(8, eff.nextPenaltyDrawCount)
    }

    @Test
    fun kingOfSpadesIsUnblockable() {
        val top = c(Suit.SPADES, Rank.KING)
        assertFalse(Card108Rules.isSingleCardPlayable(c(Suit.SPADES, Rank.SEVEN), top, null, PenaltyType.DRAW_KING_SPADES, Suit.SPADES))
        assertFalse(Card108Rules.isSingleCardPlayable(c(Suit.HEARTS, Rank.QUEEN), top, null, PenaltyType.DRAW_KING_SPADES, Suit.SPADES))
    }

    @Test
    fun scoringAnd108RuleWorkCorrectly() {
        val hand = listOf(
            c(Suit.SPADES, Rank.ACE),    // 11
            c(Suit.HEARTS, Rank.KING),   // 4
            c(Suit.CLUBS, Rank.JACK),    // 2
            c(Suit.DIAMONDS, Rank.TEN),  // 10
            c(Suit.SPADES, Rank.QUEEN),  // 30
        )
        assertEquals(57, Card108Rules.calculateHandScore(hand))

        val hit108 = Card108Rules.applyScoreRule(previousScore = 100, delta = 8)
        assertEquals(54, hit108.finalScore)
        assertTrue(hit108.halvedBy108)
        assertFalse(hit108.eliminatedNow)

        val hitNeg108 = Card108Rules.applyScoreRule(previousScore = -78, delta = -30)
        assertEquals(-54, hitNeg108.finalScore)
        assertTrue(hitNeg108.halvedBy108)

        val bust = Card108Rules.applyScoreRule(previousScore = 100, delta = 9)
        assertEquals(109, bust.finalScore)
        assertTrue(bust.eliminatedNow)
    }

    @Test
    fun postDrawForbidsAceQueenSixSevenEvenWithMatchingSuit() {
        val top = c(Suit.HEARTS, Rank.NINE)
        assertFalse(Card108Rules.isDrawnCardPlayableImmediately(c(Suit.HEARTS, Rank.ACE), top, null, PenaltyType.NONE, null))
        assertFalse(Card108Rules.isDrawnCardPlayableImmediately(c(Suit.HEARTS, Rank.QUEEN), top, null, PenaltyType.NONE, null))
        assertFalse(Card108Rules.isDrawnCardPlayableImmediately(c(Suit.HEARTS, Rank.SIX), top, null, PenaltyType.NONE, null))
        assertFalse(Card108Rules.isDrawnCardPlayableImmediately(c(Suit.HEARTS, Rank.SEVEN), top, null, PenaltyType.NONE, null))
        // Matching rank but wrong suit is not allowed immediately after draw
        assertFalse(Card108Rules.isDrawnCardPlayableImmediately(c(Suit.CLUBS, Rank.NINE), top, null, PenaltyType.NONE, null))
        // Regular matching-suit card IS allowed
        assertTrue(Card108Rules.isDrawnCardPlayableImmediately(c(Suit.HEARTS, Rank.EIGHT), top, null, PenaltyType.NONE, null))
    }

    @Test
    fun postDrawAllowsAddingSameRankCardsFromHandInEitherOrder() {
        val top = c(Suit.HEARTS, Rank.NINE)
        val drawnEightHearts = c(Suit.HEARTS, Rank.EIGHT)
        val handEightClubs = c(Suit.CLUBS, Rank.EIGHT)
        val handTenHearts = c(Suit.HEARTS, Rank.TEN)
        val hand = listOf(drawnEightHearts, handEightClubs, handTenHearts)

        val playableIds = Card108Rules.getPlayableCardIds(
            hand = hand,
            topCard = top,
            orderedSuit = null,
            penaltyType = PenaltyType.NONE,
            penaltySuit = null,
            drawnCardThisTurnId = drawnEightHearts.id,
        )
        assertEquals(setOf(drawnEightHearts.id, handEightClubs.id), playableIds)

        // Both orders allowed: drawn first or sibling first (order chooses top suit)
        assertTrue(Card108Rules.isMoveValid(listOf(drawnEightHearts, handEightClubs), hand, top, null, PenaltyType.NONE, null, drawnEightHearts.id))
        assertTrue(Card108Rules.isMoveValid(listOf(handEightClubs, drawnEightHearts), hand, top, null, PenaltyType.NONE, null, drawnEightHearts.id))
        // Must include the drawn card itself
        assertFalse(Card108Rules.isMoveValid(listOf(handEightClubs), hand, top, null, PenaltyType.NONE, null, drawnEightHearts.id))
        // Different rank rejected
        assertFalse(Card108Rules.isMoveValid(listOf(drawnEightHearts, handTenHearts), hand, top, null, PenaltyType.NONE, null, drawnEightHearts.id))
    }
}
