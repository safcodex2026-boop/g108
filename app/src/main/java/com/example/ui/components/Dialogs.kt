package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.PlayerSummary
import com.example.domain.model.RoundSummary
import com.example.domain.model.Suit
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldElevated
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.IvoryStock
import com.example.ui.theme.IvorySubtext
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PlayfairDisplay
import com.example.ui.theme.SuccessGreen

@Composable
fun SuitPickerDialog(
    onSelect: (Suit) -> Unit,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.5.dp, GoldPrimary),
            tonalElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Закажите масть",
                    style = MaterialTheme.typography.headlineLarge,
                    color = GoldBright,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Вы сыграли Даму — выберите масть для следующего хода",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvorySubtext,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SuitChoiceButton(Suit.SPADES, Modifier.weight(1f)) { onSelect(Suit.SPADES) }
                        SuitChoiceButton(Suit.CLUBS, Modifier.weight(1f)) { onSelect(Suit.CLUBS) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SuitChoiceButton(Suit.DIAMONDS, Modifier.weight(1f)) { onSelect(Suit.DIAMONDS) }
                        SuitChoiceButton(Suit.HEARTS, Modifier.weight(1f)) { onSelect(Suit.HEARTS) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuitChoiceButton(
    suit: Suit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .height(92.dp)
            .testTag("suit_choice_${suit.name.lowercase()}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = IvoryStock,
        border = BorderStroke(2.dp, GoldPrimary.copy(alpha = 0.7f)),
        shadowElevation = 6.dp,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SuitGlyph(suit = suit, size = 38.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = suit.labelRu,
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF1B1F24),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun RoundResultsDialog(
    summary: RoundSummary,
    canAdvance: Boolean,
    onNextRound: () -> Unit,
    onExitToMenu: () -> Unit,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.5.dp, GoldPrimary),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Итоги раунда ${summary.roundNumber}",
                    style = MaterialTheme.typography.headlineLarge,
                    color = GoldBright,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = GoldBright, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Победитель: ${summary.winnerName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText,
                    )
                }
                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    summary.rows.sortedBy { it.newScore }.forEach { row ->
                        val isNextFirst = row.playerId == summary.nextFirstPlayerId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (row.isRoundWinner) Color(0xFF174A38) else EmeraldCard,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    row.eliminatedNow || row.isEliminated -> DangerRed.copy(alpha = 0.6f)
                                    isNextFirst -> GoldBright
                                    else -> GoldPrimary.copy(alpha = 0.2f)
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PlayerAvatar(
                                    name = row.playerName,
                                    avatarIndex = row.avatarIndex,
                                    size = 38.dp,
                                    isBot = row.isBot,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = row.playerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (row.isEliminated) IvorySubtext else IvoryText,
                                        )
                                        if (isNextFirst && !row.isEliminated) {
                                            Text(
                                                text = "1-й ход",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldDeep,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(GoldBright)
                                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                    val notes = buildList {
                                        if (row.queenFinishBonusCount > 0) add("Бонус Дамы -${row.queenFinishBonusCount * 30}")
                                        if (row.penaltyCardsDrawnAtEnd > 0) add("Штраф +${row.penaltyCardsDrawnAtEnd} к.")
                                        if (row.halvedBy108) add("Правило 108 → ${row.newScore}!")
                                        if (row.eliminatedNow) add("Выбывает (>108)")
                                        else if (row.isEliminated) add("Выбыл")
                                        else if (!row.isRoundWinner) add("На руках: ${row.cardsLeft} к.")
                                    }
                                    if (notes.isNotEmpty()) {
                                        Text(
                                            text = notes.joinToString(" • "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 11.sp,
                                            color = when {
                                                row.halvedBy108 -> GoldBright
                                                row.eliminatedNow || row.isEliminated -> DangerRed
                                                row.queenFinishBonusCount > 0 -> SuccessGreen
                                                else -> IvorySubtext
                                            },
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = when {
                                            row.roundDelta > 0 -> "+${row.roundDelta}"
                                            else -> "${row.roundDelta}"
                                        },
                                        fontFamily = JetBrainsMono,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            row.roundDelta < 0 -> SuccessGreen
                                            row.roundDelta == 0 -> IvorySubtext
                                            else -> Color(0xFFFFB4B4)
                                        },
                                    )
                                    Text(
                                        text = "${row.newScore}",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (row.isEliminated) DangerRed else GoldBright,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                if (canAdvance) {
                    Button(
                        onClick = onNextRound,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("next_round_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = EmeraldDeep),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Следующий раунд", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "Ожидание хоста для следующего раунда…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IvorySubtext,
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onExitToMenu,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)),
                ) {
                    Text("Выйти в меню", color = IvoryText)
                }
            }
        }
    }
}

@Composable
fun MatchOverDialog(
    players: List<PlayerSummary>,
    winnerId: String?,
    canRestart: Boolean,
    onRestart: () -> Unit,
    onExitToMenu: () -> Unit,
) {
    val winner = players.firstOrNull { it.id == winnerId }
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = EmeraldDeep,
            border = BorderStroke(2.dp, GoldBright),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(GoldPrimary.copy(alpha = 0.18f))
                        .border(2.dp, GoldBright, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.EmojiEvents,
                        contentDescription = "Победитель",
                        tint = GoldBright,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("Партия завершена", style = MaterialTheme.typography.headlineLarge, color = GoldBright)
                if (winner != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Чемпион: ${winner.name}",
                        style = MaterialTheme.typography.titleLarge,
                        color = IvoryText,
                    )
                }
                Spacer(Modifier.height(16.dp))
                players.sortedWith(compareBy({ it.isEliminated }, { it.score })).forEachIndexed { index, p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${index + 1}.",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (index == 0) GoldBright else IvorySubtext,
                            modifier = Modifier.width(26.dp),
                        )
                        PlayerAvatar(name = p.name, avatarIndex = p.avatarIndex, size = 34.dp, isBot = p.isBot)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (p.isEliminated) IvorySubtext else IvoryText,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${p.score} очк.",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            color = if (p.isEliminated) DangerRed else GoldBright,
                        )
                    }
                    HorizontalDivider(color = GoldPrimary.copy(alpha = 0.14f))
                }
                Spacer(Modifier.height(18.dp))
                if (canRestart) {
                    Button(
                        onClick = onRestart,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("rematch_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = EmeraldDeep),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Сыграть снова", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedButton(
                    onClick = onExitToMenu,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                ) {
                    Text("В главное меню", color = IvoryText)
                }
            }
        }
    }
}

@Composable
fun RulesDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 580.dp),
            shape = RoundedCornerShape(24.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.5.dp, GoldPrimary),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Правила «108»",
                        style = MaterialTheme.typography.headlineLarge,
                        color = GoldBright,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Закрыть", tint = IvoryText)
                    }
                }
                HorizontalDivider(color = GoldPrimary.copy(alpha = 0.25f))
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RuleBlock("Начало и жеребьёвка", "Перед первым раундом игрокам по очереди открывается по одной карте до первого Туза. Получивший Туза ходит первым в 1-м раунде. Все карты возвращаются в колоду и тасуются.")
                    RuleBlock("Пустой стол и раздача", "Сдаётся по 5 карт каждому. Стопка сброса пуста — первый игрок в раунде ходит абсолютно любой картой (или группой одинаковых карт, кроме Дам), задавая стартовую масть и номинал. В следующих раундах первым ходит победитель прошлого раунда.")
                    RuleBlock("Ход и мультисброс", "Кладите карту той же масти или номинала. Можно выделить сразу несколько карт одного номинала — порядок выбора определяет верхнюю карту и масть. Даму можно сбрасывать ТОЛЬКО по одной!")
                    RuleBlock("Добор", "Если ходить нечем, нажмите на колоду и возьмите 1 карту. Если масть подходит — можно сразу сбросить её (и добавить карты того же номинала с руки) или нажать «Пас». Туз (Т), Даму (Д), 6 и 7 НЕЛЬЗЯ сбрасывать сразу после добора! Когда колода кончается, сброс (кроме верхней) перетасовывается.")
                    RuleBlock("Спецкарты", "• Дама (Д): кладётся на любую карту (кроме активного штрафа 6/7/К♠/Т) и заказывает масть.\n• Семёрка (7): следующий берёт +3 карты и пропускает ход (переводится другой 7).\n• Шестёрка (6): +1 карта и пропуск хода (переводится другой 6 или 7 той же масти!).\n• Туз (Т): пропуск хода (переводится другим Тузом).\n• Король пик (опция): +4 карты без перевода.")
                    RuleBlock("Подсчёт очков и правило 108", "Т=11, К=4, В=2, 2–10=по номиналу, Дама на руках = +30, Джокер (в колоде 54) = 15.\n• Финиш последней Дамой вычитает -30 очков (счёт может уйти в минус).\n• Финиш на 6, 7 или К♠ заставляет следующего добрать штраф до подсчёта.\n• Ровно 108 или -108 → счёт делится пополам (54 или -54). Более 108 → выбывание!")
                }
            }
        }
    }
}

@Composable
private fun RuleBlock(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EmeraldCard.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.2f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = GoldBright)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = IvoryText)
        }
    }
}

@Composable
fun NicknameDialog(
    currentName: String,
    currentAvatar: Int,
    onSave: (String, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(currentName) }
    var avatar by remember { mutableIntStateOf(currentAvatar) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.5.dp, GoldPrimary),
        ) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Профиль игрока", style = MaterialTheme.typography.headlineLarge, color = GoldBright)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(18) },
                    label = { Text("Ваше имя") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("nickname_input"),
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    (0..5).forEach { idx ->
                        val selected = idx == avatar
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 2.5.dp else 0.dp,
                                    color = if (selected) GoldBright else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { avatar = idx }
                                .padding(3.dp),
                        ) {
                            PlayerAvatar(name = name, avatarIndex = idx, size = 40.dp)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Отмена", color = IvoryText)
                    }
                    Button(
                        onClick = { onSave(name, avatar) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("save_nickname_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = EmeraldDeep),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Сохранить", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
