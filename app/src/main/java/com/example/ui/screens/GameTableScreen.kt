package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.Card
import com.example.domain.model.ClientGameState
import com.example.domain.model.GameMode
import com.example.domain.model.GamePhase
import com.example.domain.model.PenaltyType
import com.example.domain.model.ReactionEvent
import com.example.domain.model.Suit
import com.example.ui.components.MatchOverDialog
import com.example.ui.components.MoveAnimationOverlay
import com.example.ui.components.OpponentSeatBadge
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.PlayingCardBack
import com.example.ui.components.PlayingCardFront
import com.example.ui.components.RoundResultsDialog
import com.example.ui.components.SuitGlyph
import com.example.ui.components.SuitPickerDialog
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.IvorySubtext
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessGreen

private val QuickEmojis = listOf("👍", "🔥", "😂", "😮", "😭", "🎯")

@Composable
fun GameTableScreen(
    mode: GameMode,
    gameState: ClientGameState,
    selectedCardIds: List<String>,
    activeReactions: List<ReactionEvent>,
    onBack: () -> Unit,
    onOpenRules: () -> Unit,
    onCardTapped: (Card) -> Unit,
    onPlaySelected: () -> Unit,
    onDrawOrPenalty: () -> Unit,
    onPassTurn: () -> Unit,
    onChooseSuit: (Suit) -> Unit,
    onNextRound: () -> Unit,
    onRestartMatch: () -> Unit,
    onSendReaction: (String) -> Unit,
) {
    var showEmojiPicker by remember { mutableStateOf(false) }

    val me = gameState.me
    val opponents = remember(gameState.players, gameState.myPlayerId) {
        val all = gameState.players
        val myIdx = all.indexOfFirst { it.id == gameState.myPlayerId }
        if (myIdx == -1) all.filter { it.id != gameState.myPlayerId }
        else {
            buildList {
                for (offset in 1 until all.size) {
                    add(all[(myIdx + offset) % all.size])
                }
            }
        }
    }

    val isHost = mode == GameMode.OFFLINE || mode == GameMode.LAN_HOST || (me?.isHost == true)
    val turnProgress = if (gameState.turnTotalSeconds > 0) {
        gameState.turnSecondsLeft.toFloat() / gameState.turnTotalSeconds.toFloat()
    } else 1f

    Box(modifier = Modifier.fillMaxSize().background(EmeraldDeep)) {
        // Luxury emerald baize felt surface
        Image(
            painter = painterResource(id = R.drawable.img_table_felt),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // Top HUD bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("table_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Выйти", tint = IvoryText)
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = EmeraldDeep.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Раунд ${gameState.roundNumber.coerceAtLeast(1)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldBright,
                        )
                        if (gameState.roomCode.isNotBlank() && mode != GameMode.OFFLINE) {
                            Text(
                                text = "#${gameState.roomCode}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = IvorySubtext,
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { showEmojiPicker = !showEmojiPicker },
                    modifier = Modifier.testTag("emoji_picker_button"),
                ) {
                    Icon(Icons.Filled.EmojiEmotions, contentDescription = "Эмодзи", tint = GoldBright)
                }
                IconButton(onClick = onOpenRules, modifier = Modifier.testTag("table_rules_button")) {
                    Icon(Icons.Filled.MenuBook, contentDescription = "Правила", tint = IvoryText)
                }
            }

            // Opponents row (arranged clockwise across top)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top,
            ) {
                opponents.forEach { opp ->
                    val oppReaction = activeReactions.lastOrNull { it.playerId == opp.id }?.emoji
                    OpponentSeatBadge(
                        player = opp,
                        isActiveTurn = gameState.phase == GamePhase.PLAYING && gameState.currentTurnPlayerId == opp.id,
                        isFirstNextRound = gameState.firstPlayerId == opp.id && gameState.roundNumber > 0,
                        turnProgress = turnProgress,
                        turnSecondsLeft = gameState.turnSecondsLeft,
                        reactionEmoji = oppReaction,
                    )
                }
            }

            // Center Table Area (Draw Deck + Discard Pile OR Draw-for-First Ceremony)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                if (gameState.phase == GamePhase.DRAW_FOR_FIRST) {
                    DrawForFirstOverlay(gameState = gameState)
                } else {
                    CenterTablePiles(
                        gameState = gameState,
                        onDeckClick = {
                            if (gameState.isMyTurn && !gameState.awaitingSuitChoice && gameState.drawnCardThisTurnId == null) {
                                onDrawOrPenalty()
                            }
                        },
                    )
                }

                // Floating Emoji Picker Bar
                this@Column.AnimatedVisibility(
                    visible = showEmojiPicker,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = EmeraldDeep.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, GoldBright),
                        shadowElevation = 8.dp,
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            QuickEmojis.forEach { emoji ->
                                IconButton(
                                    onClick = {
                                        onSendReaction(emoji)
                                        showEmojiPicker = false
                                    },
                                ) {
                                    Text(emoji, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Status Banner (last move + my reaction)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val myReaction = activeReactions.lastOrNull { it.playerId == gameState.myPlayerId }?.emoji
                if (myReaction != null) {
                    Text(myReaction, fontSize = 20.sp, modifier = Modifier.padding(end = 8.dp))
                }
                val bannerText = when {
                    gameState.phase == GamePhase.DRAW_FOR_FIRST -> "Жеребьёвка: кто первым вытянет Туза — ходит первым!"
                    gameState.awaitingSuitChoice -> "Выберите масть для заказа…"
                    gameState.isMyTurn && gameState.isEmptyTableOpening -> "Ваш свободный ход — положите любую карту"
                    gameState.isMyTurn && gameState.penaltyType == PenaltyType.DRAW_KING_SPADES -> "Король пик! Возьмите 4 штрафные карты"
                    gameState.isMyTurn && gameState.penaltyType == PenaltyType.DRAW_SEVEN -> "Штраф +${gameState.penaltyDrawCount}: положите 7 или возьмите"
                    gameState.isMyTurn && gameState.penaltyType == PenaltyType.DRAW_SIX -> "Штраф +${gameState.penaltyDrawCount}: 6, 7 той же масти или возьмите"
                    gameState.isMyTurn && gameState.penaltyType == PenaltyType.SKIP_ACE -> "Пропуск хода: положите Туза или пропустите"
                    gameState.isMyTurn && gameState.drawnCardThisTurnId != null && gameState.drawnCardPlayable -> "Подходит по масти — сбросьте (можно добавить парные) или пасуйте"
                    gameState.isMyTurn && gameState.drawnCardThisTurnId != null && !gameState.drawnCardPlayable -> {
                        val drawn = gameState.myHand.firstOrNull { it.id == gameState.drawnCardThisTurnId }
                        if (drawn != null && (drawn.isAce || drawn.isQueen || drawn.isSix || drawn.isSeven)) {
                            "Т, Д, 6 и 7 нельзя сбрасывать сразу после добора — нажмите «Пас»"
                        } else {
                            "Карта не подходит по масти — нажмите «Пас»"
                        }
                    }
                    gameState.isMyTurn -> "Ваш ход (${gameState.turnSecondsLeft}с)"
                    else -> gameState.lastMove?.message?.ifBlank { "Ожидание хода…" } ?: "Ожидание хода…"
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (gameState.isMyTurn) GoldPrimary.copy(alpha = 0.22f) else EmeraldDeep.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, if (gameState.isMyTurn) GoldBright else GoldPrimary.copy(alpha = 0.2f)),
                ) {
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (gameState.isMyTurn) GoldBright else IvoryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            // Action Buttons Bar (Play / Draw / Take Penalty / Pass)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // My Score Pill
                me?.let { mySummary ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldDeep.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PlayerAvatar(
                                name = mySummary.name,
                                avatarIndex = mySummary.avatarIndex,
                                size = 32.dp,
                                isActive = gameState.isMyTurn,
                                progress = turnProgress,
                            )
                            Column {
                                Text(
                                    text = "${mySummary.score} очк.",
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (mySummary.score < 0) SuccessGreen else GoldBright,
                                )
                                Text(
                                    text = "${gameState.myHand.size} карт",
                                    fontSize = 10.sp,
                                    color = IvorySubtext,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                if (gameState.isMyTurn && !gameState.awaitingSuitChoice) {
                    if (selectedCardIds.isNotEmpty()) {
                        Button(
                            onClick = onPlaySelected,
                            modifier = Modifier.height(48.dp).testTag("play_selected_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = EmeraldDeep),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(
                                text = if (selectedCardIds.size > 1) "Сбросить (${selectedCardIds.size})" else "Сбросить",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else if (gameState.drawnCardThisTurnId != null) {
                        OutlinedButton(
                            onClick = onPassTurn,
                            modifier = Modifier.height(48.dp).testTag("pass_turn_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.4.dp, GoldBright),
                        ) {
                            Text("Пас", color = GoldBright, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        val btnLabel = when (gameState.penaltyType) {
                            PenaltyType.DRAW_SIX, PenaltyType.DRAW_SEVEN, PenaltyType.DRAW_KING_SPADES ->
                                "Взять +${gameState.penaltyDrawCount}"
                            PenaltyType.SKIP_ACE -> "Пропустить"
                            PenaltyType.NONE -> "Взять карту"
                        }
                        val isPenalty = gameState.penaltyType != PenaltyType.NONE
                        Button(
                            onClick = onDrawOrPenalty,
                            modifier = Modifier.height(48.dp).testTag("draw_or_penalty_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPenalty) DangerRed else EmeraldCard,
                                contentColor = IvoryText,
                            ),
                            border = BorderStroke(1.dp, if (isPenalty) Color(0xFFFFAAAA) else GoldBright),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(btnLabel, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Player Hand Fan — dynamically calculates overlap so ALL cards fit cleanly on screen
            PlayerHandFan(
                cards = gameState.myHand,
                playableCardIds = gameState.playableCardIds,
                selectedCardIds = selectedCardIds,
                isMyTurn = gameState.isMyTurn,
                awaitingSuitChoice = gameState.awaitingSuitChoice,
                onCardTapped = onCardTapped,
            )
        }

        // Real-time flying card & suit burst move animations over the table
        if (gameState.phase == GamePhase.PLAYING) {
            MoveAnimationOverlay(
                lastMove = gameState.lastMove,
                myPlayerId = gameState.myPlayerId,
                opponents = opponents,
            )
        }

        // Suit Picker Dialog when playing Queen
        if (gameState.awaitingSuitChoice) {
            SuitPickerDialog(onSelect = onChooseSuit)
        }

        // Round Results Dialog
        if (gameState.phase == GamePhase.ROUND_OVER && gameState.roundSummary != null) {
            RoundResultsDialog(
                summary = gameState.roundSummary,
                canAdvance = isHost,
                onNextRound = onNextRound,
                onExitToMenu = onBack,
            )
        }

        // Match Over Dialog
        if (gameState.phase == GamePhase.MATCH_OVER) {
            MatchOverDialog(
                players = gameState.players,
                winnerId = gameState.matchWinnerId,
                canRestart = isHost,
                onRestart = onRestartMatch,
                onExitToMenu = onBack,
            )
        }
    }
}

@Composable
private fun CenterTablePiles(
    gameState: ClientGameState,
    onDeckClick: () -> Unit,
) {
    val canTapDeck = gameState.isMyTurn && !gameState.awaitingSuitChoice && gameState.drawnCardThisTurnId == null
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Active penalty or ordered-suit floating badge
        AnimatedVisibility(
            visible = gameState.penaltyType != PenaltyType.NONE || gameState.orderedSuit != null,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (gameState.penaltyType != PenaltyType.NONE) {
                    val label = when (gameState.penaltyType) {
                        PenaltyType.DRAW_SIX -> "ШТРАФ +${gameState.penaltyDrawCount}"
                        PenaltyType.DRAW_SEVEN -> "ШТРАФ +${gameState.penaltyDrawCount}"
                        PenaltyType.DRAW_KING_SPADES -> "КОРОЛЬ ПИК +4"
                        PenaltyType.SKIP_ACE -> "ПРОПУСК ХОДА"
                        PenaltyType.NONE -> ""
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DangerRed,
                        border = BorderStroke(1.5.dp, Color(0xFFFFC9C9)),
                        shadowElevation = 6.dp,
                    ) {
                        Text(
                            text = label,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
                gameState.orderedSuit?.let { suit ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFAF6EE),
                        border = BorderStroke(2.dp, GoldBright),
                        shadowElevation = 6.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SuitGlyph(suit = suit, size = 18.dp)
                            Text(
                                text = "Заказано: ${suit.labelRu}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF1B1F24),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Draw Deck Stack with draw pulse
            val deckPulse = remember { Animatable(1f) }
            LaunchedEffect(gameState.lastMove?.seq) {
                val act = gameState.lastMove?.action
                if (act == "DRAW" || act == "PENALTY_DRAW" || act == "SHUFFLE") {
                    deckPulse.snapTo(0.92f)
                    deckPulse.animateTo(1f, animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.graphicsLayer {
                        scaleX = deckPulse.value
                        scaleY = deckPulse.value
                    },
                ) {
                    if (gameState.deckCount > 2) {
                        PlayingCardBack(
                            width = 82.dp,
                            modifier = Modifier.offset(x = (-4).dp, y = 4.dp),
                        )
                    }
                    PlayingCardBack(
                        width = 82.dp,
                        glow = canTapDeck && gameState.playableCardIds.isEmpty(),
                        onClick = if (canTapDeck) onDeckClick else null,
                    )
                    // Deck count badge
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldDeep.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, GoldPrimary),
                        modifier = Modifier.align(Alignment.BottomCenter).offset(y = 10.dp),
                    ) {
                        Text(
                            text = "${gameState.deckCount}",
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = GoldBright,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Колода", style = MaterialTheme.typography.labelMedium, color = IvorySubtext)
            }

            // Discard Pile (EMPTY at start of each round!) with arrival bounce pop
            val topDiscardId = gameState.discardTop.lastOrNull()?.id
            val discardPop = remember { Animatable(1f) }
            LaunchedEffect(topDiscardId) {
                if (topDiscardId != null) {
                    discardPop.snapTo(0.82f)
                    discardPop.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(width = 96.dp, height = 122.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (gameState.discardTop.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(width = 82.dp, height = 118.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.8.dp, GoldPrimary.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .background(EmeraldDeep.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Свободный\nход",
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldBright.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        gameState.discardTop.forEachIndexed { idx, card ->
                            val isTop = idx == gameState.discardTop.lastIndex
                            val angle = when (gameState.discardTop.size) {
                                1 -> 0f
                                2 -> if (idx == 0) -8f else 5f
                                else -> listOf(-12f, -3f, 7f)[idx]
                            }
                            PlayingCardFront(
                                card = card,
                                width = 82.dp,
                                modifier = Modifier
                                    .rotate(angle)
                                    .offset(x = (idx * 3 - 3).dp)
                                    .graphicsLayer {
                                        if (isTop) {
                                            scaleX = discardPop.value
                                            scaleY = discardPop.value
                                        }
                                    },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Сброс", style = MaterialTheme.typography.labelMedium, color = IvorySubtext)
            }
        }
    }
}

@Composable
private fun PlayerHandFan(
    cards: List<Card>,
    playableCardIds: Set<String>,
    selectedCardIds: List<String>,
    isMyTurn: Boolean,
    awaitingSuitChoice: Boolean,
    onCardTapped: (Card) -> Unit,
) {
    val count = cards.size
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(166.dp)
            .padding(bottom = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (count == 0) return@BoxWithConstraints

        val sidePadding = 12.dp
        val availableWidth = (maxWidth - sidePadding * 2).coerceAtLeast(180.dp)
        // Adaptive card width guarantees 5 cards fit with generous breathing room and zero clipping
        val cardWidth = when {
            count <= 4 -> (availableWidth * 0.22f).coerceIn(66.dp, 86.dp)
            count == 5 -> (availableWidth * 0.205f).coerceIn(62.dp, 82.dp)
            count <= 8 -> (availableWidth * 0.195f).coerceIn(58.dp, 76.dp)
            else -> 64.dp
        }
        val maxGapStep = cardWidth + 6.dp
        val needsScroll = count > 10

        if (!needsScroll) {
            // Exact step fits ALL 1..10 cards completely inside screen width!
            val step = if (count == 1) 0.dp else ((availableWidth - cardWidth) / (count - 1)).coerceAtMost(maxGapStep)
            val totalFanWidth = cardWidth + step * (count - 1)
            val startX = (maxWidth - totalFanWidth) / 2

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(158.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                cards.forEachIndexed { index, card ->
                    key(card.id) {
                        val isPlayable = card.id in playableCardIds
                        val selIdx = selectedCardIds.indexOf(card.id)
                        val isSelected = selIdx >= 0

                        val norm = if (count <= 1) 0f else (index.toFloat() / (count - 1)) * 2f - 1f
                        val targetRotation = if (isSelected || count <= 2) 0f else norm * (count.coerceAtMost(7) * 0.85f)
                        val targetArcY = if (isSelected || count <= 2) 0.dp else ((norm * norm) * 6f).dp
                        val targetX = startX + step * index

                        val animatedX by animateDpAsState(
                            targetValue = targetX,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                            label = "hand_x",
                        )
                        val animatedArcY by animateDpAsState(
                            targetValue = targetArcY,
                            animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
                            label = "hand_arc_y",
                        )
                        val animatedRot by animateFloatAsState(
                            targetValue = targetRotation,
                            animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
                            label = "hand_rot",
                        )

                        PlayingCardFront(
                            card = card,
                            width = cardWidth,
                            isPlayable = isPlayable,
                            isSelected = isSelected,
                            selectionOrder = if (isSelected && selectedCardIds.size > 1) selIdx + 1 else null,
                            dimWhenUnplayable = isMyTurn && selectedCardIds.isEmpty() && !awaitingSuitChoice,
                            onClick = { onCardTapped(card) },
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = animatedX, y = (-14).dp + animatedArcY)
                                .zIndex(if (isSelected) 20f + selIdx else index.toFloat())
                                .graphicsLayer { rotationZ = animatedRot },
                        )
                    }
                }
            }
        } else {
            // Very large hand (11+ cards): scrollable strip with compact visible overlap + swipe hint
            val scrollState = rememberScrollState()
            val minStep = 36.dp
            val stripWidth = cardWidth + minStep * (count - 1) + sidePadding * 2
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "← листайте карты (${count}) →",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldBright.copy(alpha = 0.85f),
                    modifier = Modifier.padding(bottom = 2.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                        .horizontalScroll(scrollState),
                ) {
                    Box(modifier = Modifier.width(stripWidth).height(142.dp)) {
                        cards.forEachIndexed { index, card ->
                            key(card.id) {
                                val isPlayable = card.id in playableCardIds
                                val selIdx = selectedCardIds.indexOf(card.id)
                                val isSelected = selIdx >= 0
                                PlayingCardFront(
                                    card = card,
                                    width = cardWidth,
                                    isPlayable = isPlayable,
                                    isSelected = isSelected,
                                    selectionOrder = if (isSelected && selectedCardIds.size > 1) selIdx + 1 else null,
                                    dimWhenUnplayable = isMyTurn && selectedCardIds.isEmpty() && !awaitingSuitChoice,
                                    onClick = { onCardTapped(card) },
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .offset(x = sidePadding + minStep * index, y = (-10).dp)
                                        .zIndex(if (isSelected) 30f + selIdx else index.toFloat()),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawForFirstOverlay(gameState: ClientGameState) {
    val latest = gameState.drawForFirstHistory.lastOrNull()
    val winner = gameState.players.firstOrNull { it.id == gameState.drawForFirstWinnerId }
    val scale by animateFloatAsState(
        targetValue = if (latest?.isWinnerAce == true) 1.1f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "ace_scale",
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = EmeraldDeep.copy(alpha = 0.90f),
        border = BorderStroke(if (winner != null) 2.5.dp else 1.5.dp, if (winner != null) GoldBright else GoldPrimary),
        shadowElevation = 14.dp,
        modifier = Modifier.padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (winner != null) "Первый ход определён!" else "Жеребьёвка до Туза",
                style = MaterialTheme.typography.headlineLarge,
                color = GoldBright,
                textAlign = TextAlign.Center,
            )

            if (latest != null) {
                AnimatedContent(
                    targetState = latest,
                    transitionSpec = {
                        (slideInVertically(animationSpec = tween(260)) { -it / 2 } + fadeIn(tween(220)) + scaleIn(initialScale = 0.8f))
                            .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.85f))
                    },
                    label = "draw_ceremony_card",
                ) { reveal ->
                    Box(modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale)) {
                        PlayingCardFront(
                            card = reveal.card,
                            width = 104.dp,
                            isPlayable = reveal.isWinnerAce,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (latest.isWinnerAce) {
                        Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = GoldBright, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = if (latest.isWinnerAce) {
                            "${latest.playerName} вытянул(а) Туза!"
                        } else {
                            "${latest.playerName}: ${latest.card.displayName}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (latest.isWinnerAce) GoldBright else IvoryText,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                PlayingCardBack(width = 96.dp, glow = true)
            }

            // Recent small trail of drawn cards
            if (gameState.drawForFirstHistory.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    gameState.drawForFirstHistory.takeLast(6).dropLast(1).forEach { reveal ->
                        PlayingCardFront(card = reveal.card, width = 34.dp)
                    }
                }
            }
        }
    }
}
