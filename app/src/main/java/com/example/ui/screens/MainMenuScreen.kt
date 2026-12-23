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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.SuitGlyph
import com.example.domain.model.Suit
import com.example.ui.theme.EmeraldCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldElevated
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.IvorySubtext
import com.example.ui.theme.IvoryText
import com.example.ui.theme.PlayfairDisplay

@Composable
fun MainMenuScreen(
    playerName: String,
    avatarIndex: Int,
    onEditProfile: () -> Unit,
    onOfflineClick: () -> Unit,
    onLanClick: () -> Unit,
    onOnlineClick: () -> Unit,
    onRulesClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EmeraldDeep),
    ) {
        // Subtle felt background texture
        Image(
            painter = painterResource(id = R.drawable.img_table_felt),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.42f,
            modifier = Modifier.fillMaxSize(),
        )
        // Top hero banner image with dark gradient vignette
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_banner),
                contentDescription = "Карточный стол 108",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                EmeraldDeep.copy(alpha = 0.35f),
                                EmeraldDeep.copy(alpha = 0.65f),
                                EmeraldDeep,
                            ),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Profile Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = EmeraldDeep.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .testTag("profile_chip")
                        .clickable(onClick = onEditProfile),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlayerAvatar(name = playerName, avatarIndex = avatarIndex, size = 34.dp)
                        Text(
                            text = playerName,
                            style = MaterialTheme.typography.labelLarge,
                            color = IvoryText,
                        )
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Изменить имя",
                            tint = GoldBright,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(54.dp))

            // Brand Emblem
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SuitGlyph(suit = Suit.SPADES, size = 20.dp, tintOverride = GoldPrimary)
                SuitGlyph(suit = Suit.HEARTS, size = 20.dp, tintOverride = Color(0xFFE05252))
                SuitGlyph(suit = Suit.DIAMONDS, size = 20.dp, tintOverride = Color(0xFFE05252))
                SuitGlyph(suit = Suit.CLUBS, size = 20.dp, tintOverride = GoldPrimary)
            }
            Text(
                text = "108",
                fontFamily = PlayfairDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 84.sp,
                lineHeight = 84.sp,
                color = GoldBright,
                letterSpacing = 2.sp,
            )
            Text(
                text = "КЛАССИЧЕСКАЯ КАРТОЧНАЯ ИГРА",
                style = MaterialTheme.typography.labelMedium,
                color = IvorySubtext,
                letterSpacing = 2.2.sp,
            )

            Spacer(Modifier.height(34.dp))

            // Primary Menu Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MenuModeCard(
                    title = "Одиночная игра",
                    subtitle = "Против 1–3 ИИ-ботов без интернета",
                    icon = Icons.Filled.SmartToy,
                    highlight = true,
                    testTag = "menu_offline_button",
                    onClick = onOfflineClick,
                )
                MenuModeCard(
                    title = "Локальная сеть (Wi-Fi)",
                    subtitle = "Автопоиск комнат и игра по точке доступа",
                    icon = Icons.Filled.Wifi,
                    testTag = "menu_lan_button",
                    onClick = onLanClick,
                )
                MenuModeCard(
                    title = "Игра по интернету",
                    subtitle = "Код комнаты и случайный матч (VPS)",
                    icon = Icons.Filled.Public,
                    testTag = "menu_online_button",
                    onClick = onOnlineClick,
                )
                MenuModeCard(
                    title = "Правила",
                    subtitle = "Спецкарты, мультисброс и правило «108»",
                    icon = Icons.Filled.MenuBook,
                    testTag = "menu_rules_button",
                    onClick = onRulesClick,
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun MenuModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlight: Boolean = false,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (highlight) EmeraldElevated.copy(alpha = 0.96f) else EmeraldCard.copy(alpha = 0.92f),
        border = BorderStroke(
            width = if (highlight) 1.6.dp else 1.dp,
            color = if (highlight) GoldBright else GoldPrimary.copy(alpha = 0.35f),
        ),
        shadowElevation = if (highlight) 10.dp else 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        if (highlight) GoldPrimary else GoldPrimary.copy(alpha = 0.16f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlight) EmeraldDeep else GoldBright,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (highlight) GoldBright else IvoryText,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvorySubtext,
                    maxLines = 1,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = GoldBright.copy(alpha = 0.85f),
            )
        }
    }
}
