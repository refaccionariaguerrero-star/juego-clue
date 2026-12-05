package com.juegoclue.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.juegoclue.app.audio.ClueAudioManager
import com.juegoclue.app.data.UserPreferences
import com.juegoclue.app.game.BoardData
import com.juegoclue.app.game.ClueEngine
import com.juegoclue.app.game.ClueGameState
import com.juegoclue.app.game.GameMode
import com.juegoclue.app.game.NotebookMark
import com.juegoclue.app.game.TurnPhase
import com.juegoclue.app.model.ClueCatalog
import com.juegoclue.app.ui.components.ChooseRefutationDialog
import com.juegoclue.app.ui.components.ClueBoardView
import com.juegoclue.app.ui.components.ClueVisualCard
import com.juegoclue.app.ui.components.RefutationResultDialog
import com.juegoclue.app.ui.components.SecretEnvelopeRevealDialog
import com.juegoclue.app.ui.components.SuggestionOrAccusationDialog
import com.juegoclue.app.ui.theme.LocalClueColors
import kotlinx.coroutines.delay

private enum class GameTab(val label: String, val icon: ImageVector) {
    BOARD("Tablero", Icons.Rounded.Map),
    NOTEBOOK("Libreta", Icons.Rounded.Checklist),
    CARDS("Cartas", Icons.Rounded.Style),
    HISTORY("Historial", Icons.Rounded.History)
}

/**
 * Pantalla completa de partida activa de Juego Clue (1 Jugador vs Bots y Multijugador Local).
 */
@Composable
fun GameScreen(
    gameState: ClueGameState,
    preferences: UserPreferences,
    onUpdateState: (ClueGameState) -> Unit,
    audioManager: ClueAudioManager,
    onMatchFinished: (humanWon: Boolean, suspectId: String) -> Unit,
    onStartNewMatch: () -> Unit,
    onExitToMenu: () -> Unit,
    onAbandonMatch: () -> Unit
) {
    val clueColors = LocalClueColors.current
    val haptics = LocalHapticFeedback.current

    // Música ambiental de misterio activa mientras se juega la partida
    DisposableEffect(preferences.musicEnabled) {
        audioManager.setAmbientMusicPlaying(preferences.musicEnabled)
        onDispose {
            audioManager.setAmbientMusicPlaying(false)
        }
    }

    var activeTab by remember { mutableStateOf(GameTab.BOARD) }
    var showSuggestionDialog by remember { mutableStateOf(false) }
    var showAccusationDialog by remember { mutableStateOf(false) }
    var showAbandonDialog by remember { mutableStateOf(false) }
    var reportedMatchEnd by remember { mutableStateOf(false) }
    var remainingTurnSeconds by remember(gameState.turnNumber, gameState.turnTimerSeconds) {
        mutableIntStateOf(gameState.turnTimerSeconds)
    }

    val isMyOnlineTurn = gameState.mode != GameMode.ONLINE_FIREBASE ||
        gameState.currentPlayerIndex == (gameState.onlineLocalPlayerIndex ?: 0)

    // Temporizador opcional por turno en Salas Online
    LaunchedEffect(gameState.turnNumber, gameState.turnTimerSeconds, gameState.phase, isMyOnlineTurn) {
        if (gameState.turnTimerSeconds > 0 &&
            gameState.phase != TurnPhase.GAME_OVER &&
            gameState.phase != TurnPhase.PRIVACY_HANDOFF
        ) {
            var left = gameState.turnTimerSeconds
            remainingTurnSeconds = left
            while (left > 0) {
                delay(1000)
                left--
                remainingTurnSeconds = left
            }
            if (isMyOnlineTurn && !gameState.currentPlayer.isBot) {
                onUpdateState(ClueEngine.endTurn(gameState))
            }
        }
    }

    // Registrar resultado en mini-estadísticas locales cuando termina la partida
    LaunchedEffect(gameState.phase) {
        if (gameState.phase == TurnPhase.REFUTATION_RESULT) {
            audioManager.playRevealMystery(preferences.soundEnabled)
        }
        if (gameState.phase == TurnPhase.GAME_OVER && !reportedMatchEnd) {
            reportedMatchEnd = true
            audioManager.playRevealMystery(preferences.soundEnabled)
            val humanPlayer = gameState.players.firstOrNull { !it.isBot } ?: gameState.players.first()
            val humanWon = gameState.winnerIndex == humanPlayer.index
            onMatchFinished(humanWon, humanPlayer.suspectId)
        }
    }

    // Ejecución automática y pausada de los turnos de Bots
    LaunchedEffect(gameState.currentPlayerIndex, gameState.phase, gameState.turnNumber) {
        if (gameState.currentPlayer.isBot &&
            gameState.phase == TurnPhase.ROLL_OR_PASSAGE
        ) {
            delay(950)
            val beforeRoom = gameState.currentPlayer.roomId
            val beforePos = gameState.currentPlayer.corridorPos
            val nextState = ClueEngine.executeBotTurn(gameState, preferences.autoMarkNotes)
            val botAfter = nextState.players[gameState.currentPlayerIndex]
            when {
                botAfter.roomId != null && botAfter.roomId != beforeRoom -> {
                    audioManager.playDoorOpenClose(preferences.soundEnabled)
                }
                botAfter.corridorPos != beforePos -> {
                    audioManager.playFootsteps(preferences.soundEnabled)
                }
            }
            onUpdateState(nextState)
        }
    }

    // Pantalla de privacidad entre turnos para Multijugador Local ("Pasa el celular")
    if (gameState.phase == TurnPhase.PRIVACY_HANDOFF) {
        PrivacyHandoffOverlay(
            playerName = gameState.currentPlayer.name,
            suspectId = gameState.currentPlayer.suspectId,
            onConfirm = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onUpdateState(ClueEngine.confirmPrivacyHandoff(gameState))
            },
            onExit = onExitToMenu
        )
        return
    }

    val activeSuspect = ClueCatalog.suspects.firstOrNull { it.id == gameState.currentPlayer.suspectId }
    val currentRoom = gameState.currentPlayer.roomId?.let { BoardData.roomsById[it] }
    val canUseSecretPassage = !gameState.currentPlayer.isBot &&
        gameState.phase == TurnPhase.ROLL_OR_PASSAGE &&
        currentRoom?.secretPassageToRoomId != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(clueColors.backgroundTop, clueColors.backgroundBottom)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Barra superior de turno
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedCard(
                onClick = onExitToMenu,
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, clueColors.cardBorder)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Guardar y salir",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(8.dp).size(18.dp)
                )
            }

            OutlinedCard(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, activeSuspect?.color ?: clueColors.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeSuspect != null) {
                        Image(
                            painter = painterResource(id = activeSuspect.portraitRes),
                            contentDescription = activeSuspect.fullName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, activeSuspect.color, CircleShape)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Turno #${gameState.turnNumber} · ${gameState.currentPlayer.name}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = gameState.statusBanner,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val dice = gameState.lastDice
                    if (gameState.turnTimerSeconds > 0 && gameState.phase != TurnPhase.GAME_OVER) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (remainingTurnSeconds <= 15) Color(0x44EF4444) else clueColors.surfaceSoft
                        ) {
                            Text(
                                text = "${remainingTurnSeconds}s",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (remainingTurnSeconds <= 15) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (dice != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = clueColors.surfaceSoft
                        ) {
                            Text(
                                text = "${dice.first}+${dice.second}=${dice.first + dice.second}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Botón siempre visible para terminar o abandonar la partida actual
            OutlinedCard(
                onClick = { showAbandonDialog = true },
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Color(0x66DC2626))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = "Terminar partida",
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.padding(8.dp).size(18.dp)
                )
            }
        }

        // Cuerpo de la pestaña activa
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            when (activeTab) {
                GameTab.BOARD -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ClueBoardView(
                            state = gameState,
                            smartCameraEnabled = preferences.smartCamera,
                            onCorridorTileClick = { tile ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                audioManager.playFootsteps(preferences.soundEnabled)
                                onUpdateState(ClueEngine.moveToCorridor(gameState, tile))
                            },
                            onRoomClick = { roomId ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                audioManager.playDoorOpenClose(preferences.soundEnabled)
                                onUpdateState(ClueEngine.enterRoom(gameState, roomId))
                            }
                        )

                        // Controles de acción del turno humano (bloqueados si es turno de otro jugador online)
                        if (!gameState.currentPlayer.isBot && isMyOnlineTurn) {
                            if (canUseSecretPassage) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        audioManager.playDoorOpenClose(preferences.soundEnabled)
                                        onUpdateState(ClueEngine.useSecretPassage(gameState))
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(clueColors.cardCornerRadius),
                                    border = BorderStroke(1.2.dp, clueColors.accentGold)
                                ) {
                                    Icon(Icons.Rounded.DoorFront, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Usar pasadizo secreto (${currentRoom?.secretPassageLabel ?: ""})")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Botón Tirar Dados
                                Button(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        audioManager.playDiceRoll(preferences.soundEnabled)
                                        onUpdateState(ClueEngine.rollDice(gameState))
                                    },
                                    enabled = gameState.phase == TurnPhase.ROLL_OR_PASSAGE,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(clueColors.cardCornerRadius),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Dados", maxLines = 1)
                                }

                                // Botón Sugerir
                                Button(
                                    onClick = { showSuggestionDialog = true },
                                    enabled = ClueEngine.canSuggestNow(gameState),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(clueColors.cardCornerRadius),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    )
                                ) {
                                    Icon(Icons.Rounded.QuestionAnswer, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Sugerir", maxLines = 1)
                                }

                                // Botón Acusar
                                OutlinedButton(
                                    onClick = { showAccusationDialog = true },
                                    enabled = gameState.phase == TurnPhase.ROLL_OR_PASSAGE || gameState.phase == TurnPhase.ROOM_ACTION,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(clueColors.cardCornerRadius)
                                ) {
                                    Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Acusar", maxLines = 1)
                                }
                            }

                            if (gameState.phase == TurnPhase.ROOM_ACTION) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUpdateState(ClueEngine.endTurn(gameState))
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(clueColors.cardCornerRadius)
                                ) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Terminar turno")
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                                color = clueColors.surfaceSoft,
                                border = BorderStroke(1.dp, clueColors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${gameState.currentPlayer.name} está analizando sus pistas...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // Cartas sobrantes públicas (con 4 o 5 jugadores)
                        if (gameState.publicLeftoverCardIds.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, clueColors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Cartas públicas descartadas (sobrantes del reparto):",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = gameState.publicLeftoverCardIds.joinToString(" · ") {
                                            ClueEngine.cardDisplayName(it)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                GameTab.NOTEBOOK -> {
                    DetectiveNotebookTab(
                        state = gameState,
                        onCycleMark = { cardId, targetPlayerIdx ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateState(ClueEngine.cycleNotebookMark(gameState, cardId, targetPlayerIdx))
                        }
                    )
                }

                GameTab.CARDS -> {
                    MyCardsTab(state = gameState)
                }

                GameTab.HISTORY -> {
                    HistoryTab(state = gameState)
                }
            }
        }

        // Barra inferior de 4 pestañas
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, clueColors.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                GameTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) clueColors.surfaceSoft else Color.Transparent)
                            .clickable {
                                if (tab == GameTab.CARDS && activeTab != GameTab.CARDS) {
                                    audioManager.playCardFlip(preferences.soundEnabled)
                                }
                                activeTab = tab
                            }
                            .padding(vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 11.sp,
                            color = tint,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }

    // --- Modales de juego ---
    if (showSuggestionDialog) {
        SuggestionOrAccusationDialog(
            isAccusation = false,
            suggestionRule = gameState.suggestionRule,
            currentRoomId = gameState.currentPlayer.roomId,
            onDismiss = { showSuggestionDialog = false },
            onConfirm = { s, w, r ->
                showSuggestionDialog = false
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                audioManager.playCardFlip(preferences.soundEnabled)
                onUpdateState(
                    ClueEngine.makeSuggestion(
                        state = gameState,
                        suspectId = s,
                        weaponId = w,
                        roomId = r,
                        autoMarkNotes = preferences.autoMarkNotes
                    )
                )
            }
        )
    }

    if (showAccusationDialog) {
        SuggestionOrAccusationDialog(
            isAccusation = true,
            suggestionRule = gameState.suggestionRule,
            currentRoomId = gameState.currentPlayer.roomId,
            onDismiss = { showAccusationDialog = false },
            onConfirm = { s, w, r ->
                showAccusationDialog = false
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                audioManager.playRevealMystery(preferences.soundEnabled)
                onUpdateState(ClueEngine.makeAccusation(gameState, s, w, r))
            }
        )
    }

    val pendingRef = gameState.pendingRefutation
    if (gameState.phase == TurnPhase.AWAITING_REFUTATION && pendingRef != null) {
        ChooseRefutationDialog(
            state = gameState,
            pending = pendingRef,
            onChooseCard = { chosenCardId ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                audioManager.playCardFlip(preferences.soundEnabled)
                val resolved = ClueEngine.resolvePendingRefutation(
                    state = gameState,
                    chosenCardId = chosenCardId,
                    autoMarkNotes = preferences.autoMarkNotes
                )
                // Si quien sugirió era un bot, terminamos su turno tras resolver
                val finalState = if (resolved.currentPlayer.isBot) {
                    ClueEngine.endTurn(resolved)
                } else {
                    resolved
                }
                onUpdateState(finalState)
            }
        )
    }

    val lastSug = gameState.lastSuggestion
    if (gameState.phase == TurnPhase.REFUTATION_RESULT && lastSug != null) {
        val viewerIdx = gameState.viewingPlayerIndex
        RefutationResultDialog(
            entry = lastSug,
            canSeeRevealedCard = (lastSug.suggesterIndex == viewerIdx || lastSug.refuterIndex == viewerIdx),
            onContinue = { onUpdateState(ClueEngine.acknowledgeRefutationResult(gameState)) }
        )
    }

    if (gameState.phase == TurnPhase.GAME_OVER) {
        SecretEnvelopeRevealDialog(
            state = gameState,
            onPlayAgain = onStartNewMatch,
            onExitToMenu = onAbandonMatch
        )
    }

    if (showAbandonDialog) {
        AlertDialog(
            onDismissRequest = { showAbandonDialog = false },
            title = { Text("¿Terminar partida?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (gameState.mode == GameMode.ONLINE_FIREBASE) {
                            "Saldrás de la sala online actual y regresarás al menú principal."
                        } else {
                            "Puedes terminar la partida definitivamente (se borrará el progreso guardado) o revelar el sobre secreto antes de salir."
                        }
                    )
                    if (gameState.mode != GameMode.ONLINE_FIREBASE && gameState.phase != TurnPhase.GAME_OVER) {
                        OutlinedButton(
                            onClick = {
                                showAbandonDialog = false
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                audioManager.playRevealMystery(preferences.soundEnabled)
                                onUpdateState(
                                    gameState.copy(
                                        phase = TurnPhase.GAME_OVER,
                                        winnerIndex = null,
                                        statusBanner = "Partida finalizada · Sobre secreto revelado"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(clueColors.cardCornerRadius)
                        ) {
                            Text("Ver culpable y terminar")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAbandonDialog = false
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAbandonMatch()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White
                    )
                ) {
                    Text("Terminar partida")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAbandonDialog = false }) {
                    Text("Seguir jugando")
                }
            }
        )
    }
}

/**
 * Pantalla de bloqueo de privacidad para Modo Local ("Pasa el celular").
 */
@Composable
private fun PrivacyHandoffOverlay(
    playerName: String,
    suspectId: String,
    onConfirm: () -> Unit,
    onExit: () -> Unit
) {
    val clueColors = LocalClueColors.current
    val suspect = ClueCatalog.suspects.firstOrNull { it.id == suspectId }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(clueColors.backgroundTop, clueColors.backgroundBottom)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(clueColors.cardCornerRadius + 6.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, suspect?.color ?: clueColors.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
                if (suspect != null) {
                    Image(
                        painter = painterResource(id = suspect.portraitRes),
                        contentDescription = suspect.fullName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, suspect.color, CircleShape)
                    )
                }
                Text(
                    text = "Pasa el celular a",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = playerName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Las cartas y la libreta permanecen ocultas hasta que confirmes.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(clueColors.cardCornerRadius)
                ) {
                    Text("Ver mi turno", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(clueColors.cardCornerRadius)
                ) {
                    Text("Guardar y salir al menú")
                }
            }
        }
    }
}

/**
 * Pestaña interactiva de la Libreta de Detective (21 cartas × jugadores).
 */
@Composable
private fun DetectiveNotebookTab(
    state: ClueGameState,
    onCycleMark: (cardId: String, targetPlayerIndex: Int) -> Unit
) {
    val viewer = state.players[state.viewingPlayerIndex]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Libreta de ${viewer.name} · Toca cada celda (✗ / ✓ / ?)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        NotebookSection(
            title = "Sospechosos (6)",
            items = ClueCatalog.suspects.map { it.id to it.shortName },
            state = state,
            viewer = viewer,
            onCycleMark = onCycleMark
        )

        NotebookSection(
            title = "Armas (6)",
            items = ClueCatalog.weapons.map { it.id to it.name },
            state = state,
            viewer = viewer,
            onCycleMark = onCycleMark
        )

        NotebookSection(
            title = "Habitaciones (9)",
            items = ClueCatalog.rooms.map { it.id to it.name },
            state = state,
            viewer = viewer,
            onCycleMark = onCycleMark
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun NotebookSection(
    title: String,
    items: List<Pair<String, String>>,
    state: ClueGameState,
    viewer: com.juegoclue.app.game.PlayerState,
    onCycleMark: (String, Int) -> Unit
) {
    val clueColors = LocalClueColors.current
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(clueColors.cardCornerRadius),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, clueColors.cardBorder)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(clueColors.surfaceSoft)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1.8f)
                )
                state.players.forEach { p ->
                    val label = if (p.index == viewer.index) "Tú" else p.name.take(3)
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.55f)
                    )
                }
            }

            items.forEachIndexed { idx, (cardId, label) ->
                val marksForCard = viewer.notebook[cardId].orEmpty()
                val isEliminatedCard = marksForCard.values.any { it == NotebookMark.CHECK } ||
                    cardId in state.publicLeftoverCardIds

                if (idx > 0) HorizontalDivider(color = clueColors.cardBorder.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp,
                        color = if (isEliminatedCard) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (isEliminatedCard) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1.8f)
                    )

                    state.players.forEach { p ->
                        val mark = marksForCard[p.index] ?: NotebookMark.NONE
                        val (symbol, symColor) = when (mark) {
                            NotebookMark.NONE -> "·" to MaterialTheme.colorScheme.onSurfaceVariant
                            NotebookMark.CROSS -> "✗" to Color(0xFFEF4444)
                            NotebookMark.CHECK -> "✓" to Color(0xFF22C55E)
                            NotebookMark.QUESTION -> "?" to Color(0xFFF59E0B)
                        }
                        Box(
                            modifier = Modifier
                                .weight(0.55f)
                                .padding(horizontal = 2.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(clueColors.surfaceSoft)
                                .clickable { onCycleMark(cardId, p.index) }
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = symbol,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = symColor
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pestaña de Mis Cartas (mano privada del jugador actual + sobrantes públicas).
 */
@Composable
private fun MyCardsTab(state: ClueGameState) {
    val viewer = state.players[state.viewingPlayerIndex]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Mano secreta de ${viewer.name} (${viewer.handCardIds.size} cartas)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )

        viewer.handCardIds.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { cardId ->
                    ClueVisualCard(
                        cardId = cardId,
                        subtitle = "En tu mano",
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        if (state.publicLeftoverCardIds.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Cartas públicas en el centro (${state.publicLeftoverCardIds.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            state.publicLeftoverCardIds.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { cardId ->
                        ClueVisualCard(
                            cardId = cardId,
                            subtitle = "Pública",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

/**
 * Pestaña de Historial cronológico de sugerencias y refutaciones.
 */
@Composable
private fun HistoryTab(state: ClueGameState) {
    val clueColors = LocalClueColors.current
    val viewerIdx = state.viewingPlayerIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Historial de investigación",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )

        if (state.history.isEmpty()) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, clueColors.cardBorder)
            ) {
                Text(
                    text = "Todavía no se han hecho sugerencias en esta partida.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            state.history.forEach { entry ->
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(clueColors.cardCornerRadius),
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, clueColors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = entry.suggesterName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Turno #${entry.turnNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Sugirió: ${ClueEngine.cardDisplayName(entry.suspectId)} + ${ClueEngine.cardDisplayName(entry.weaponId)} en ${ClueEngine.cardDisplayName(entry.roomId)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val canSee = entry.suggesterIndex == viewerIdx || entry.refuterIndex == viewerIdx
                        val resultLine = when {
                            entry.refuterName == null -> "Nadie pudo refutar."
                            canSee && entry.revealedCardId != null ->
                                "${entry.refuterName} mostró: ${ClueEngine.cardDisplayName(entry.revealedCardId)}."
                            else -> "${entry.refuterName} mostró 1 carta en secreto."
                        }
                        Text(
                            text = "↪ $resultLine",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

