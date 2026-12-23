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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.network.ConnectionStatus
import com.example.data.network.NetworkConstants
import com.example.ui.theme.EmeraldCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.IvorySubtext
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessGreen

@Composable
fun OnlineHubScreen(
    savedServerUrl: String,
    connectionStatus: ConnectionStatus,
    isMatchmaking: Boolean,
    hasReconnectSession: Boolean,
    lastRoomCode: String,
    onBack: () -> Unit,
    onCreateRoom: (serverUrl: String) -> Unit,
    onJoinRoom: (serverUrl: String, code: String, reconnect: Boolean) -> Unit,
    onMatchmake: (serverUrl: String) -> Unit,
    onCancelMatchmaking: () -> Unit,
) {
    var serverUrl by remember(savedServerUrl) {
        mutableStateOf(savedServerUrl.ifBlank { NetworkConstants.DEFAULT_ONLINE_SERVER_URL })
    }
    var showServerSettings by remember { mutableStateOf(false) }
    var roomCode by remember { mutableStateOf("") }
    val displayHost = remember(serverUrl) {
        serverUrl
            .removePrefix("wss://")
            .removePrefix("ws://")
            .substringBefore("/")
            .substringBefore(":")
            .ifBlank { NetworkConstants.DEFAULT_ONLINE_HOST }
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("online_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = IvoryText)
                }
                Text("Игра по интернету", style = MaterialTheme.typography.headlineLarge, color = GoldBright)
            }

            // Built-in VPS Server Status Card (editable under collapsible settings)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldCard.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Dns,
                            contentDescription = null,
                            tint = if (connectionStatus == ConnectionStatus.CONNECTED) SuccessGreen else GoldBright,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Сервер: $displayHost",
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryText,
                            )
                            val statusText = when (connectionStatus) {
                                ConnectionStatus.CONNECTED -> "Подключено"
                                ConnectionStatus.CONNECTING -> "Подключение…"
                                ConnectionStatus.ERROR -> "Ошибка подключения"
                                ConnectionStatus.DISCONNECTED -> "Готов к подключению"
                            }
                            val statusColor = when (connectionStatus) {
                                ConnectionStatus.CONNECTED -> SuccessGreen
                                ConnectionStatus.CONNECTING -> GoldBright
                                ConnectionStatus.ERROR -> MaterialTheme.colorScheme.error
                                ConnectionStatus.DISCONNECTED -> IvorySubtext
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (connectionStatus == ConnectionStatus.CONNECTING) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        color = GoldBright,
                                        strokeWidth = 2.dp,
                                    )
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = statusColor,
                                )
                            }
                        }
                        IconButton(
                            onClick = { showServerSettings = !showServerSettings },
                            modifier = Modifier.testTag("online_server_settings_toggle"),
                        ) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = "Настройки сервера",
                                tint = if (showServerSettings) GoldBright else IvorySubtext,
                            )
                        }
                    }

                    AnimatedVisibility(visible = showServerSettings) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            Text(
                                text = "Адрес WebSocket-сервера уже встроен. Меняйте только если используете свой VPS.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = IvorySubtext,
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = { serverUrl = it },
                                placeholder = {
                                    Text(
                                        NetworkConstants.DEFAULT_ONLINE_SERVER_URL,
                                        color = IvorySubtext.copy(alpha = 0.6f),
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("online_server_url_input"),
                            )
                            if (serverUrl != NetworkConstants.DEFAULT_ONLINE_SERVER_URL) {
                                TextButton(
                                    onClick = { serverUrl = NetworkConstants.DEFAULT_ONLINE_SERVER_URL },
                                    modifier = Modifier.align(Alignment.End).testTag("online_server_reset_button"),
                                ) {
                                    Text("Сбросить по умолчанию", color = GoldBright)
                                }
                            }
                        }
                    }
                }
            }

            // Reconnect Banner
            if (hasReconnectSession && lastRoomCode.length == 6) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GoldPrimary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, GoldBright),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null, tint = GoldBright)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Вернуться в партию", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                            Text("Код: $lastRoomCode", fontFamily = JetBrainsMono, color = IvoryText, fontSize = 12.sp)
                        }
                        Button(
                            onClick = { onJoinRoom(serverUrl, lastRoomCode, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = EmeraldDeep),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Войти", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Create Private Room & Matchmaking
            Button(
                onClick = { onCreateRoom(serverUrl) },
                enabled = !isMatchmaking,
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("online_create_room_button"),
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = EmeraldDeep),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Filled.AddCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Создать приватную комнату", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (isMatchmaking) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldCard,
                    border = BorderStroke(1.dp, GoldBright),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = GoldBright, strokeWidth = 2.5.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Поиск соперников…", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                            Text("Ожидание случайного матча", style = MaterialTheme.typography.bodyMedium, color = IvorySubtext)
                        }
                        OutlinedButton(onClick = onCancelMatchmaking) {
                            Text("Отмена", color = IvoryText)
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { onMatchmake(serverUrl) },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("online_matchmake_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.4.dp, GoldBright),
                ) {
                    Icon(Icons.Filled.Public, contentDescription = null, tint = GoldBright)
                    Spacer(Modifier.width(8.dp))
                    Text("Случайный матч (Matchmaking)", color = GoldBright, fontWeight = FontWeight.Bold)
                }
            }

            // Join by 6-digit Code
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldCard.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Вход по 6-значному коду", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = roomCode,
                            onValueChange = { input -> roomCode = input.filter { it.isDigit() }.take(6) },
                            placeholder = { Text("482910", fontFamily = JetBrainsMono, color = IvorySubtext.copy(alpha = 0.6f)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("online_room_code_input"),
                        )
                        Button(
                            onClick = { onJoinRoom(serverUrl, roomCode, false) },
                            enabled = roomCode.length == 6 && !isMatchmaking,
                            modifier = Modifier.height(54.dp).testTag("online_join_code_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = EmeraldDeep),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Login, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Войти", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Quick info footer
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EmeraldDeep.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.18f)),
            ) {
                Text(
                    text = "Сервер поддерживает таймер хода 30 секунд с авто-ходом ИИ при бездействии, переподключение в партию по токену и заполнение пустых слотов ботами.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvorySubtext,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}
