package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.network.NetworkConstants
import com.example.domain.model.LanRoomInfo
import com.example.ui.theme.EmeraldCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.IvorySubtext
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessGreen

@Composable
fun LanBrowserScreen(
    localIp: String,
    rooms: List<LanRoomInfo>,
    onBack: () -> Unit,
    onHostRoom: () -> Unit,
    onRefresh: () -> Unit,
    onJoinRoom: (ip: String, port: Int) -> Unit,
) {
    var manualIp by remember { mutableStateOf("") }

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
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("lan_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = IvoryText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Локальная сеть (Wi-Fi)", style = MaterialTheme.typography.headlineLarge, color = GoldBright)
                    if (localIp.isNotBlank()) {
                        Text(
                            text = "Ваш IP: $localIp",
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            color = IvorySubtext,
                        )
                    }
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("lan_refresh_button")) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Обновить список", tint = GoldBright)
                }
            }

            Spacer(Modifier.height(14.dp))

            // Host CTA
            Button(
                onClick = onHostRoom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("lan_host_button"),
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = EmeraldDeep),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Filled.AddCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Создать игру (Хост)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(18.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.WifiFind, contentDescription = null, tint = GoldBright, modifier = Modifier.size(18.dp))
                Text(
                    text = "Найденные комнаты (NSD + UDP)",
                    style = MaterialTheme.typography.titleMedium,
                    color = IvoryText,
                )
                Spacer(Modifier.weight(1f))
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = GoldBright,
                    strokeWidth = 2.dp,
                )
            }

            Spacer(Modifier.height(10.dp))

            // Room list
            if (rooms.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = EmeraldCard.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.22f)),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            Icons.Filled.Wifi,
                            contentDescription = null,
                            tint = GoldPrimary.copy(alpha = 0.55f),
                            modifier = Modifier.size(46.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Поиск комнат в сети…",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Подключитесь к одному Wi-Fi или точке доступа. Нажмите «Создать игру (Хост)» на одном из устройств.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IvorySubtext,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(rooms, key = { it.id }) { room ->
                        LanRoomRow(room = room) {
                            onJoinRoom(room.hostIp, room.port)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Manual IP connect fallback
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EmeraldCard.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.28f)),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Прямое подключение по IP",
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldBright,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = { manualIp = it },
                            placeholder = { Text("192.168.43.1", color = IvorySubtext.copy(alpha = 0.6f)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("lan_manual_ip_input"),
                        )
                        Button(
                            onClick = { onJoinRoom(manualIp, NetworkConstants.LAN_WS_PORT) },
                            modifier = Modifier.height(52.dp).testTag("lan_manual_join_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = EmeraldDeep),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Войти", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LanRoomRow(
    room: LanRoomInfo,
    onJoin: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !room.inProgress && room.playerCount < room.maxPlayers, onClick = onJoin),
        shape = RoundedCornerShape(16.dp),
        color = EmeraldCard.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, if (room.inProgress) IvorySubtext.copy(alpha = 0.25f) else GoldPrimary.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(GoldPrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Wifi, contentDescription = null, tint = GoldBright)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Стол ${room.hostName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = IvoryText,
                )
                Text(
                    text = "${room.deckSize.labelRu} • ${room.hostIp} • Код ${room.roomCode}",
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    color = IvorySubtext,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${room.playerCount}/${room.maxPlayers}",
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    color = GoldBright,
                )
                Text(
                    text = if (room.inProgress) "Идёт игра" else "Войти",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (room.inProgress) IvorySubtext else SuccessGreen,
                )
            }
        }
    }
}
