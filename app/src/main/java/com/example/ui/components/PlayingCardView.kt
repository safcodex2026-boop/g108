package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.Card
import com.example.domain.model.Rank
import com.example.domain.model.Suit
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.IvoryMuted
import com.example.ui.theme.IvoryStock
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PlayfairDisplay
import com.example.ui.theme.SuitBlack
import com.example.ui.theme.SuitRed

@Composable
fun SuitGlyph(
    suit: Suit,
    size: Dp,
    tintOverride: Color? = null,
    modifier: Modifier = Modifier,
) {
    val color = tintOverride ?: if (suit.isRed) SuitRed else SuitBlack
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path()
        when (suit) {
            Suit.HEARTS -> {
                path.moveTo(w * 0.5f, h * 0.88f)
                path.cubicTo(w * 0.1f, h * 0.62f, w * 0.02f, h * 0.30f, w * 0.27f, h * 0.18f)
                path.cubicTo(w * 0.40f, h * 0.12f, w * 0.48f, h * 0.23f, w * 0.5f, h * 0.30f)
                path.cubicTo(w * 0.52f, h * 0.23f, w * 0.60f, h * 0.12f, w * 0.73f, h * 0.18f)
                path.cubicTo(w * 0.98f, h * 0.30f, w * 0.90f, h * 0.62f, w * 0.5f, h * 0.88f)
                path.close()
                drawPath(path, color)
            }
            Suit.DIAMONDS -> {
                path.moveTo(w * 0.5f, h * 0.08f)
                path.lineTo(w * 0.86f, h * 0.5f)
                path.lineTo(w * 0.5f, h * 0.92f)
                path.lineTo(w * 0.14f, h * 0.5f)
                path.close()
                drawPath(path, color)
            }
            Suit.SPADES -> {
                path.moveTo(w * 0.5f, h * 0.08f)
                path.cubicTo(w * 0.88f, h * 0.38f, w * 0.94f, h * 0.66f, w * 0.68f, h * 0.72f)
                path.cubicTo(w * 0.58f, h * 0.74f, w * 0.53f, h * 0.68f, w * 0.52f, h * 0.66f)
                path.lineTo(w * 0.62f, h * 0.90f)
                path.lineTo(w * 0.38f, h * 0.90f)
                path.lineTo(w * 0.48f, h * 0.66f)
                path.cubicTo(w * 0.47f, h * 0.68f, w * 0.42f, h * 0.74f, w * 0.32f, h * 0.72f)
                path.cubicTo(w * 0.06f, h * 0.66f, w * 0.12f, h * 0.38f, w * 0.5f, h * 0.08f)
                path.close()
                drawPath(path, color)
            }
            Suit.CLUBS -> {
                drawCircle(color, radius = w * 0.21f, center = Offset(w * 0.5f, h * 0.27f))
                drawCircle(color, radius = w * 0.20f, center = Offset(w * 0.28f, h * 0.53f))
                drawCircle(color, radius = w * 0.20f, center = Offset(w * 0.72f, h * 0.53f))
                drawCircle(color, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.49f))
                path.moveTo(w * 0.47f, h * 0.54f)
                path.lineTo(w * 0.53f, h * 0.54f)
                path.lineTo(w * 0.63f, h * 0.90f)
                path.lineTo(w * 0.37f, h * 0.90f)
                path.close()
                drawPath(path, color)
            }
        }
    }
}

@Composable
fun PlayingCardFront(
    card: Card,
    modifier: Modifier = Modifier,
    width: Dp = 68.dp,
    isPlayable: Boolean = false,
    isSelected: Boolean = false,
    selectionOrder: Int? = null,
    dimWhenUnplayable: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val lift by animateDpAsState(
        targetValue = when {
            isSelected -> (-16).dp
            else -> 0.dp
        },
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
        label = "card_lift",
    )

    val cornerRadius = (width.value * 0.12f).coerceIn(6f, 12f).dp
    val suitColor = if (card.suit.isRed) SuitRed else SuitBlack
    val borderColor = when {
        isSelected -> GoldBright
        isPlayable -> GoldPrimary
        else -> Color(0xFFD5CCB8)
    }
    val borderWidth = if (isSelected) 2.5.dp else if (isPlayable) 1.8.dp else 1.dp
    val alphaValue = if (dimWhenUnplayable && !isPlayable && !isSelected) 0.58f else 1f
    val isSpecial = card.isQueen || card.isSeven || card.isSix || card.isAce || card.isKingOfSpades || card.isJoker

    Box(
        modifier = modifier
            .offset(y = lift)
            .width(width)
            .aspectRatio(0.69f)
            .shadow(
                elevation = if (isSelected) 12.dp else if (isPlayable) 7.dp else 4.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = if (isSelected || isPlayable) GoldPrimary else Color.Black,
                spotColor = if (isSelected || isPlayable) GoldPrimary else Color.Black,
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.verticalGradient(
                    colors = if (card.isQueen) {
                        listOf(Color(0xFFFFFBF0), Color(0xFFF6ECD1))
                    } else {
                        listOf(IvoryStock, IvoryMuted)
                    },
                ),
            )
            .border(borderWidth, borderColor, RoundedCornerShape(cornerRadius))
            .alpha(alphaValue)
            .let { mod -> if (onClick != null) mod.clickable(onClick = onClick) else mod },
    ) {
        // Subtle inner filigree frame on special cards
        if (isSpecial) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding((width.value * 0.06f).dp)
                    .border(
                        width = 0.7.dp,
                        color = if (card.isQueen) GoldPrimary.copy(alpha = 0.7f) else suitColor.copy(alpha = 0.22f),
                        shape = RoundedCornerShape((cornerRadius.value * 0.7f).dp),
                    ),
            )
        }

        // Top-left rank & suit
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = (width.value * 0.08f).dp, top = (width.value * 0.05f).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = card.rank.label,
                fontFamily = PlayfairDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = (width.value * if (card.rank == Rank.TEN || card.isJoker) 0.22f else 0.26f).sp,
                color = suitColor,
                lineHeight = (width.value * 0.24f).sp,
            )
            if (!card.isJoker) {
                SuitGlyph(suit = card.suit, size = (width.value * 0.16f).dp)
            }
        }

        // Center emblem
        Box(modifier = Modifier.align(Alignment.Center)) {
            if (card.isJoker) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🃏", fontSize = (width.value * 0.34f).sp)
                    Text(
                        "15",
                        fontFamily = JetBrainsMono,
                        fontSize = (width.value * 0.14f).sp,
                        fontWeight = FontWeight.Bold,
                        color = suitColor,
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SuitGlyph(suit = card.suit, size = (width.value * 0.38f).dp)
                    if (card.isQueen) {
                        Text(
                            text = "ЗАКАЗ",
                            fontSize = (width.value * 0.10f).coerceAtLeast(7f).sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF8C6B14),
                            letterSpacing = 0.4.sp,
                        )
                    } else if (card.isSeven) {
                        Text(
                            text = "+3",
                            fontFamily = JetBrainsMono,
                            fontSize = (width.value * 0.13f).coerceAtLeast(8f).sp,
                            fontWeight = FontWeight.Bold,
                            color = suitColor,
                        )
                    } else if (card.isSix) {
                        Text(
                            text = "+1",
                            fontFamily = JetBrainsMono,
                            fontSize = (width.value * 0.13f).coerceAtLeast(8f).sp,
                            fontWeight = FontWeight.Bold,
                            color = suitColor,
                        )
                    } else if (card.isKingOfSpades) {
                        Text(
                            text = "+4",
                            fontFamily = JetBrainsMono,
                            fontSize = (width.value * 0.13f).coerceAtLeast(8f).sp,
                            fontWeight = FontWeight.Bold,
                            color = suitColor,
                        )
                    } else if (card.isAce) {
                        Text(
                            text = "СТОП",
                            fontSize = (width.value * 0.10f).coerceAtLeast(6.5f).sp,
                            fontWeight = FontWeight.Bold,
                            color = suitColor.copy(alpha = 0.85f),
                        )
                    }
                }
            }
        }

        // Bottom-right tiny index
        if (!card.isJoker) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = (width.value * 0.08f).dp, bottom = (width.value * 0.05f).dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                SuitGlyph(suit = card.suit, size = (width.value * 0.12f).dp)
                Text(
                    text = card.rank.label,
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = (width.value * 0.16f).sp,
                    color = suitColor.copy(alpha = 0.85f),
                )
            }
        }

        // Multi-discard selection order badge (shows which card lands on top!)
        if (selectionOrder != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(EmeraldDeep)
                    .border(1.5.dp, GoldBright, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = selectionOrder.toString(),
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = GoldBright,
                )
            }
        }
    }
}

@Composable
fun PlayingCardBack(
    modifier: Modifier = Modifier,
    width: Dp = 64.dp,
    glow: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val cornerRadius = (width.value * 0.12f).coerceIn(5f, 11f).dp
    Surface(
        modifier = modifier
            .width(width)
            .aspectRatio(0.69f)
            .shadow(
                elevation = if (glow) 10.dp else 4.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = if (glow) GoldPrimary else Color.Black,
                spotColor = if (glow) GoldPrimary else Color.Black,
            )
            .let { mod -> if (onClick != null) mod.clickable(onClick = onClick) else mod },
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(if (glow) 2.dp else 1.dp, if (glow) GoldBright else IvoryStock.copy(alpha = 0.85f)),
        color = IvoryStock,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_card_back),
            contentDescription = "Рубашка карты",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
