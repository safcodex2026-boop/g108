package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.engine.Card108Rules
import com.example.domain.model.ClientGameState
import com.example.domain.model.DeckSize
import com.example.domain.model.GameMode
import com.example.ui.components.PlayerAvatar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.IvorySubtext
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessGreen

@Composable
fun LobbyScreen(
    mode: GameMode,
    gameState: ClientGameState,
    hostLocalIp: String,
    onBack: () -> Unit,
    onAddBot: () -> Unit,
    onRemoveBot: (String) -> Unit,
    onUpdateDeckSize: (DeckSize) -> Unit,
    onToggleKingOfSpades: (Boolean) -> Unit,
    onStartMatch: () -> Unit,
) {
    val me = gameState.me
    val isHost = mode == GameMode.OFFLINE || mode == GameMode.LAN_HOST || (me?.isHost == true)
    val canStart = gameState.players.size >= Card108Rules.MIN_PLAYERS && isHost
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    Box(modifier = Modifier.fillMaxSize().background(EmeraldDeep)) {
        Image(
            painter = painterResource(id = R.drawable.img_table_felt),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.55f,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .widthIn(max = 540.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("lobby_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = IvoryText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (mode) {
                            GameMode.OFFLINE -> "Одиночная игра"
                            GameMode.LAN_HOST -> "Локальная комната (Хост)"
                            GameMode.LAN_CLIENT -> "Локальная комната"
                            GameMode.ONLINE -> "Онлайн-лобби"
                        },
                        style = MaterialTheme.typography.headlineLarge,
                        color = GoldBright,
                    )
                }
            }

            // Room Code / IP Banner
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldCard.copy(alpha = 0.94f),
                border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Код комнаты",
                            style = MaterialTheme.typography.labelMedium,
                            color = IvorySubtext,
                        )
                        Text(
                            text = gameState.roomCode.ifBlank { "------" },
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp,
                            color = GoldBright,
                            letterSpacing = 3.sp,
                        )
                        if (mode == GameMode.LAN_HOST && hostLocalIp.isNotBlank()) {
                            Text(
                                text = "IP для ручного входа: $hostLocalIp",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = IvorySubtext,
                            )
                        }
                    }
                    if (gameState.roomCode.isNotBlank()) {
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(gameState.roomCode)) },
                            modifier = Modifier.testTag("copy_room_code_button"),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Скопировать код", tint = GoldBright)
                        }
                    }
                }
            }

            // Rules / Settings Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldCard.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.3f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Настройки партии", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DeckSize.entries.forEach { ds ->
                            val selected = gameState.settings.deckSize == ds
                            FilterChip(
                                selected = selected,
                                enabled = isHost,
                                onClick = { onUpdateDeckSize(ds) },
                                label = {
                                    Text(
                                        text = ds.labelRu,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = EmeraldDeep,
                                ),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("deck_${ds.count}_chip"),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Король пик (+4 карты)", style = MaterialTheme.typography.bodyLarge, color = IvoryText)
                            Text("Без возможности перевода штрафа", style = MaterialTheme.typography.bodyMedium, color = IvorySubtext)
                        }
                        Switch(
                            checked = gameState.settings.kingOfSpadesEnabled,
                            enabled = isHost,
                            onCheckedChange = onToggleKingOfSpades,
                            colors = SwitchDefaults.colors(checkedThumbColor = EmeraldDeep, checkedTrackColor = GoldPrimary),
                            modifier = Modifier.testTag("king_spades_switch"),
                        )
                    }
                }
            }

            // Players List
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldCard.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.3f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Игроки (${gameState.players.size}/4)",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldBright,
                            modifier = Modifier.weight(1f),
                        )
                        if (isHost && gameState.players.size < Card108Rules.MAX_PLAYERS) {
                            OutlinedButton(
                                onClick = onAddBot,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GoldPrimary),
                                modifier = Modifier.height(48.dp).testTag("add_bot_button"),
                            ) {
                                Icon(Icons.Filled.SmartToy, contentDescription = null, tint = GoldBright, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Добавить бота", color = GoldBright, fontSize = 12.sp)
                            }
                        }
                    }

                    gameState.players.forEach { p ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = EmeraldDeep.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.22f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PlayerAvatar(name = p.name, avatarIndex = p.avatarIndex, size = 40.dp, isBot = p.isBot)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(p.name, style = MaterialTheme.typography.titleMedium, color = IvoryText)
                                        if (p.isHost) {
                                            Icon(Icons.Filled.WorkspacePremium, contentDescription = "Хост", tint = GoldBright, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        text = when {
                                            p.isBot -> "ИИ-бот • готов"
                                            p.isConnected -> if (p.id == gameState.myPlayerId) "Вы • в сети" else "В сети • готов"
                                            else -> "Отключён"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (p.isConnected || p.isBot) SuccessGreen else DangerRed,
                                    )
                                }
                                if (isHost && p.isBot) {
                                    IconButton(onClick = { onRemoveBot(p.id) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Удалить бота", tint = IvorySubtext)
                                    }
                                }
                            }
                        }
                    }

                    // Empty slots hint
                    val emptySlots = Card108Rules.MAX_PLAYERS - gameState.players.size
                    if (emptySlots > 0) {
                        Text(
                            text = "Свободно слотов: $emptySlots. Можно пригласить друзей или заполнить ботами.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IvorySubtext,
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            if (isHost) {
                Button(
                    onClick = onStartMatch,
                    enabled = canStart,
                    modifier = Modifier.fillMaxWidth().height(56.dp).testTag("start_match_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = EmeraldDeep),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Начать партию", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCard.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = "Ожидание начала партии от хоста…",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldBright,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}
