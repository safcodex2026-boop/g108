package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Card
import com.example.domain.model.LastMoveEvent
import com.example.domain.model.PlayerSummary
import com.example.domain.model.Suit
import com.example.ui.theme.GoldBright
import com.example.ui.theme.IvoryStock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

private data class FlyingCardToken(
    val key: String,
    val card: Card?, // null => face-down card back
    val startNormX: Float,
    val startNormY: Float,
    val endNormX: Float,
    val endNormY: Float,
    val startRotation: Float,
    val endRotation: Float,
    val durationMs: Int,
    val startDelayMs: Long,
    val progress: Animatable<Float, *> = Animatable(0f),
)

private data class SuitBurstToken(
    val key: String,
    val suit: Suit,
    val progress: Animatable<Float, *> = Animatable(0f),
)

private fun opponentNormalizedOrigin(playerId: String, opponents: List<PlayerSummary>): Pair<Float, Float> {
    val idx = opponents.indexOfFirst { it.id == playerId }
    if (idx == -1 || opponents.isEmpty()) return 0.5f to 0.16f
    val x = when (opponents.size) {
        1 -> 0.5f
        2 -> if (idx == 0) 0.28f else 0.72f
        else -> when (idx) {
            0 -> 0.20f
            1 -> 0.50f
            else -> 0.80f
        }
    }
    return x to 0.16f
}

@Composable
fun MoveAnimationOverlay(
    lastMove: LastMoveEvent?,
    myPlayerId: String,
    opponents: List<PlayerSummary>,
    modifier: Modifier = Modifier,
) {
    val flyingCards = remember { mutableStateListOf<FlyingCardToken>() }
    val suitBursts = remember { mutableStateListOf<SuitBurstToken>() }
    val density = LocalDensity.current

    // Normalized coordinates matching CenterTablePiles (Draw deck left, Discard pile right)
    val deckX = 0.38f
    val deckY = 0.45f
    val discardX = 0.62f
    val discardY = 0.45f
    val myHandX = 0.50f
    val myHandY = 0.85f

    LaunchedEffect(lastMove?.seq) {
        val move = lastMove ?: return@LaunchedEffect
        val isMine = move.playerId == myPlayerId
        val (seatX, seatY) = if (isMine) myHandX to myHandY else opponentNormalizedOrigin(move.playerId, opponents)

        when (move.action) {
            "PLAY" -> {
                val cardsToAnimate = move.cards.take(4)
                cardsToAnimate.forEachIndexed { idx, card ->
                    val token = FlyingCardToken(
                        key = "play_${move.seq}_$idx",
                        card = card,
                        startNormX = seatX + (idx - cardsToAnimate.size / 2f) * 0.04f,
                        startNormY = seatY,
                        endNormX = discardX + (idx * 0.008f),
                        endNormY = discardY,
                        startRotation = if (isMine) -10f + idx * 5f else 14f - idx * 5f,
                        endRotation = (-8f + idx * 7f),
                        durationMs = 420,
                        startDelayMs = idx * 70L,
                    )
                    flyingCards.add(token)
                    launch {
                        if (token.startDelayMs > 0) delay(token.startDelayMs)
                        token.progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = token.durationMs, easing = FastOutSlowInEasing),
                        )
                        flyingCards.remove(token)
                    }
                }
            }
            "DRAW", "PENALTY_DRAW" -> {
                val count = move.count.coerceIn(1, 5)
                repeat(count) { idx ->
                    val token = FlyingCardToken(
                        key = "draw_${move.seq}_$idx",
                        card = null,
                        startNormX = deckX,
                        startNormY = deckY,
                        endNormX = seatX + (idx - count / 2f) * 0.03f,
                        endNormY = seatY,
                        startRotation = -6f,
                        endRotation = if (isMine) (-8f + idx * 4f) else (6f - idx * 3f),
                        durationMs = 380,
                        startDelayMs = idx * 90L,
                    )
                    flyingCards.add(token)
                    launch {
                        if (token.startDelayMs > 0) delay(token.startDelayMs)
                        token.progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = token.durationMs, easing = FastOutSlowInEasing),
                        )
                        flyingCards.remove(token)
                    }
                }
            }
            "SHUFFLE" -> {
                listOf(-0.10f, 0.10f).forEachIndexed { idx, shiftX ->
                    val token = FlyingCardToken(
                        key = "shuffle_${move.seq}_$idx",
                        card = null,
                        startNormX = discardX,
                        startNormY = discardY,
                        endNormX = deckX + shiftX,
                        endNormY = deckY,
                        startRotation = if (idx == 0) -14f else 14f,
                        endRotation = 0f,
                        durationMs = 460,
                        startDelayMs = idx * 80L,
                    )
                    flyingCards.add(token)
                    launch {
                        if (token.startDelayMs > 0) delay(token.startDelayMs)
                        token.progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = token.durationMs, easing = FastOutSlowInEasing),
                        )
                        flyingCards.remove(token)
                    }
                }
            }
            "SUIT_ORDER" -> {
                val suit = move.suit ?: return@LaunchedEffect
                val burst = SuitBurstToken(key = "suit_${move.seq}", suit = suit)
                suitBursts.add(burst)
                launch {
                    burst.progress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
                    )
                    delay(550L)
                    suitBursts.remove(burst)
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val cardWidthDp = 66.dp
        val cardHalfW = with(density) { (cardWidthDp / 2).toPx() }
        val cardHalfH = with(density) { (cardWidthDp / 0.69f / 2).toPx() }

        // Flying cards
        flyingCards.forEach { token ->
            val t = token.progress.value
            val curX = (token.startNormX + (token.endNormX - token.startNormX) * t) * wPx
            // Subtle parabolic arc lift during flight
            val arcLift = sin(t * Math.PI).toFloat() * with(density) { 44.dp.toPx() }
            val curY = (token.startNormY + (token.endNormY - token.startNormY) * t) * hPx - arcLift
            val rot = token.startRotation + (token.endRotation - token.startRotation) * t
            val scale = 0.85f + sin(t * Math.PI).toFloat() * 0.28f
            val alphaVal = when {
                t < 0.08f -> t / 0.08f
                t > 0.86f -> (1f - t) / 0.14f
                else -> 1f
            }.coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (curX - cardHalfW).roundToInt(),
                            y = (curY - cardHalfH).roundToInt(),
                        )
                    }
                    .graphicsLayer {
                        rotationZ = rot
                        scaleX = scale
                        scaleY = scale
                        alpha = alphaVal
                    },
            ) {
                if (token.card != null) {
                    PlayingCardFront(card = token.card, width = cardWidthDp, isPlayable = true)
                } else {
                    PlayingCardBack(width = cardWidthDp, glow = true)
                }
            }
        }

        // Queen ordered-suit burst medallion
        suitBursts.forEach { burst ->
            val p = burst.progress.value
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = IvoryStock,
                border = BorderStroke(2.dp, GoldBright),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        scaleX = 0.6f + p * 0.5f
                        scaleY = 0.6f + p * 0.5f
                        translationY = -p * with(density) { 36.dp.toPx() }
                    }
                    .alpha((1f - (p - 0.65f).coerceAtLeast(0f) / 0.35f).coerceIn(0f, 1f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SuitGlyph(suit = burst.suit, size = 34.dp)
                    Text(
                        text = burst.suit.labelRu,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1B1F24),
                    )
                }
            }
        }
    }
}
