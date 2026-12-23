package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.NicknameDialog
import com.example.ui.components.RulesDialog
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.LanBrowserScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.OnlineHubScreen
import com.example.ui.theme.Card108Theme
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.IvoryText
import com.example.viewmodel.AppScreen
import com.example.viewmodel.AppViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Card108Theme {
                Card108App()
            }
        }
    }
}

@Composable
fun Card108App(viewModel: AppViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(enabled = state.screen != AppScreen.MENU) {
        viewModel.navigateBack()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (state.screen) {
            AppScreen.MENU -> MainMenuScreen(
                playerName = state.playerName,
                avatarIndex = state.avatarIndex,
                onEditProfile = { viewModel.openNicknameDialog(true) },
                onOfflineClick = { viewModel.startOfflineLobby() },
                onLanClick = { viewModel.openLanBrowser() },
                onOnlineClick = { viewModel.openOnlineHub() },
                onRulesClick = { viewModel.openRules(true) },
            )
            AppScreen.LAN_BROWSER -> LanBrowserScreen(
                localIp = state.hostLocalIp,
                rooms = state.discoveredRooms,
                onBack = { viewModel.navigateBack() },
                onHostRoom = { viewModel.hostLanRoom() },
                onRefresh = { viewModel.refreshLanDiscovery() },
                onJoinRoom = { ip, port -> viewModel.joinLanRoom(ip, port) },
            )
            AppScreen.ONLINE_HUB -> OnlineHubScreen(
                savedServerUrl = state.onlineServerUrl,
                connectionStatus = state.connectionStatus,
                isMatchmaking = state.isMatchmaking,
                hasReconnectSession = state.hasReconnectSession,
                lastRoomCode = state.lastRoomCode,
                onBack = { viewModel.navigateBack() },
                onCreateRoom = { url -> viewModel.createOnlineRoom(url) },
                onJoinRoom = { url, code, reconnect -> viewModel.joinOnlineRoom(url, code, reconnect) },
                onMatchmake = { url -> viewModel.startOnlineMatchmaking(url) },
                onCancelMatchmaking = { viewModel.cancelMatchmaking() },
            )
            AppScreen.LOBBY -> LobbyScreen(
                mode = state.mode,
                gameState = state.gameState,
                hostLocalIp = state.hostLocalIp,
                onBack = { viewModel.leaveSessionToMenu() },
                onAddBot = { viewModel.addBot() },
                onRemoveBot = { viewModel.removeBot(it) },
                onUpdateDeckSize = { viewModel.updateSettings(deckSize = it) },
                onToggleKingOfSpades = { viewModel.updateSettings(kingOfSpadesEnabled = it) },
                onStartMatch = { viewModel.startMatch() },
            )
            AppScreen.GAME_TABLE -> GameTableScreen(
                mode = state.mode,
                gameState = state.gameState,
                selectedCardIds = state.selectedCardIds,
                activeReactions = state.activeReactions,
                onBack = { viewModel.leaveSessionToMenu() },
                onOpenRules = { viewModel.openRules(true) },
                onCardTapped = { viewModel.onCardTapped(it) },
                onPlaySelected = { viewModel.playSelectedCards() },
                onDrawOrPenalty = { viewModel.drawOrTakePenalty() },
                onPassTurn = { viewModel.passTurn() },
                onChooseSuit = { viewModel.chooseQueenSuit(it) },
                onNextRound = { viewModel.startNextRound() },
                onRestartMatch = { viewModel.restartMatch() },
                onSendReaction = { viewModel.sendReaction(it) },
            )
        }

        // Global Toast Pill
        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 60.dp, start = 24.dp, end = 24.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EmeraldDeep.copy(alpha = 0.94f),
                border = BorderStroke(1.2.dp, GoldBright),
                shadowElevation = 10.dp,
            ) {
                Text(
                    text = state.toastMessage ?: "",
                    color = IvoryText,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

        if (state.showRulesDialog) {
            RulesDialog(onDismiss = { viewModel.openRules(false) })
        }
        if (state.showNicknameDialog) {
            NicknameDialog(
                currentName = state.playerName,
                currentAvatar = state.avatarIndex,
                onSave = { name, av -> viewModel.updateProfile(name, av) },
                onDismiss = { viewModel.openNicknameDialog(false) },
            )
        }
    }
}
