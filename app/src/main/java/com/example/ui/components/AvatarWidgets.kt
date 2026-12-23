package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.PlayerSummary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.InfoAmber
import com.example.ui.theme.IvorySubtext
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PlayfairDisplay

private val AvatarGradients = listOf(
    listOf(Color(0xFF1F6E58), Color(0xFF0E392D)),
    listOf(Color(0xFF8C3B3B), Color(0xFF471A1A)),
    listOf(Color(0xFF33558C), Color(0xFF1A2D4D)),
    listOf(Color(0xFF8A6826), Color(0xFF46320F)),
    listOf(Color(0xFF5A3F7B), Color(0xFF2D1E42)),
    listOf(Color(0xFF2F6B7A), Color(0xFF163A42)),
)

@Composable
fun PlayerAvatar(
    name: String,
    avatarIndex: Int,
    size: Dp = 44.dp,
    isActive: Boolean = false,
    progress: Float = 1f,
    isBot: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val gradient = AvatarGradients[avatarIndex.mod(AvatarGradients.size)]
    val animatedProgress by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), label = "timer_arc")
    val ringColor = when {
        !isActive -> GoldPrimary.copy(alpha = 0.45f)
        progress < 0.25f -> DangerRed
        progress < 0.5f -> InfoAmber
        else -> GoldBright
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        if (isActive) {
            Canvas(modifier = Modifier.size(size)) {
                drawArc(
                    color = Color.White.copy(alpha = 0.14f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(size - 6.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(gradient))
                .border(1.2.dp, if (isActive) ringColor else GoldPrimary.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isBot) {
                Icon(
                    imageVector = Icons.Filled.SmartToy,
                    contentDescription = "Бот",
                    tint = GoldBright,
                    modifier = Modifier.size(size * 0.46f),
                )
            } else {
                Text(
                    text = name.trim().take(1).uppercase().ifEmpty { "И" },
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.38f).sp,
                    color = IvoryText,
                )
            }
        }
    }
}

@Composable
fun OpponentSeatBadge(
    player: PlayerSummary,
    isActiveTurn: Boolean,
    isFirstNextRound: Boolean,
    turnProgress: Float,
    turnSecondsLeft: Int,
    reactionEmoji: String?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Surface(
            modifier = Modifier.alpha(if (player.isEliminated) 0.48f else 1f),
            shape = RoundedCornerShape(16.dp),
            color = if (isActiveTurn) EmeraldCard.copy(alpha = 0.96f) else EmeraldDeep.copy(alpha = 0.80f),
            border = androidx.compose.foundation.BorderStroke(
                width = if (isActiveTurn) 1.8.dp else 1.dp,
                color = if (isActiveTurn) GoldBright else GoldPrimary.copy(alpha = 0.28f),
            ),
            tonalElevation = if (isActiveTurn) 6.dp else 2.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box {
                    PlayerAvatar(
                        name = player.name,
                        avatarIndex = player.avatarIndex,
                        size = 42.dp,
                        isActive = isActiveTurn,
                        progress = if (isActiveTurn) turnProgress else 1f,
                        isBot = player.isBot,
                    )
                    if (!player.isConnected && !player.isBot) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(DangerRed),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.CloudOff,
                                contentDescription = "Нет сети",
                                tint = Color.White,
                                modifier = Modifier.size(10.dp),
                            )
                        }
                    } else if (isFirstNextRound) {
                        Icon(
                            Icons.Filled.WorkspacePremium,
                            contentDescription = "Первый ход",
                            tint = GoldBright,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-2).dp)
                                .size(16.dp),
                        )
                    }
                }

                Text(
                    text = player.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isActiveTurn) GoldBright else IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Card count chip
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (player.isEliminated) "Выбыл" else "${player.cardCount} к.",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (player.isEliminated) DangerRed else IvoryText,
                        )
                    }
                    // Score chip
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    player.score < 0 -> Color(0xFF1D4D3A)
                                    player.score >= 85 -> Color(0xFF5A2222)
                                    else -> GoldPrimary.copy(alpha = 0.18f)
                                },
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "${player.score}",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                player.score < 0 -> Color(0xFF7BE8B4)
                                player.score >= 85 -> Color(0xFFFFAAAA)
                                else -> GoldBright
                            },
                        )
                    }
                }

                if (isActiveTurn) {
                    Text(
                        text = "${turnSecondsLeft}с",
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = if (turnSecondsLeft <= 7) DangerRed else IvorySubtext,
                    )
                }
            }
        }

        // Floating reaction bubble
        AnimatedVisibility(
            visible = reactionEmoji != null,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 8.dp, y = (-12).dp),
        ) {
            Surface(
                shape = CircleShape,
                color = EmeraldDeep,
                border = androidx.compose.foundation.BorderStroke(1.dp, GoldBright),
                shadowElevation = 6.dp,
            ) {
                Text(
                    text = reactionEmoji ?: "",
                    fontSize = 20.sp,
                    modifier = Modifier.padding(6.dp),
                )
            }
        }
    }
}
