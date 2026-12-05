package com.juegoclue.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.juegoclue.app.audio.ClueAudioManager
import com.juegoclue.app.data.AppPreferencesRepository
import com.juegoclue.app.data.UserPreferences
import com.juegoclue.app.game.ClueEngine
import com.juegoclue.app.game.ClueGameState
import com.juegoclue.app.game.GameMode
import com.juegoclue.app.game.GameSaveManager
import com.juegoclue.app.online.OnlineRoomRepository
import com.juegoclue.app.ui.screens.CatalogScreen
import com.juegoclue.app.ui.screens.GameScreen
import com.juegoclue.app.ui.screens.HomeScreen
import com.juegoclue.app.ui.screens.MatchSetupScreen
import com.juegoclue.app.ui.screens.OnlineLobbyScreen
import com.juegoclue.app.ui.screens.SettingsScreen
import com.juegoclue.app.ui.theme.ClueTheme
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Actividad principal de Juego Clue (Android Nativo con Jetpack Compose).
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefsRepo = remember { AppPreferencesRepository(applicationContext) }
            val saveManager = remember { GameSaveManager(applicationContext) }
            val audioManager = remember { ClueAudioManager(applicationContext) }
            val onlineRepo = remember { OnlineRoomRepository(applicationContext) }
            val preferences by prefsRepo.preferencesFlow.collectAsState(initial = UserPreferences())
            val scope = rememberCoroutineScope()

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_PAUSE -> audioManager.onAppBackground()
                        Lifecycle.Event.ON_RESUME -> audioManager.onAppForeground()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    audioManager.release()
                }
            }

            ClueTheme(
                themeStyle = preferences.themeStyle,
                themeMode = preferences.themeMode
            ) {
                JuegoClueApp(
                    preferences = preferences,
                    saveManager = saveManager,
                    onlineRepo = onlineRepo,
                    audioManager = audioManager,
                    onStyleChange = { style -> scope.launch { prefsRepo.setThemeStyle(style) } },
                    onModeChange = { mode -> scope.launch { prefsRepo.setThemeMode(mode) } },
                    onAutoMarkChange = { enabled -> scope.launch { prefsRepo.setAutoMarkNotes(enabled) } },
                    onSoundChange = { enabled -> scope.launch { prefsRepo.setSoundEnabled(enabled) } },
                    onMusicChange = { enabled -> scope.launch { prefsRepo.setMusicEnabled(enabled) } },
                    onSmartCameraChange = { enabled -> scope.launch { prefsRepo.setSmartCamera(enabled) } },
                    onMatchFinished = { won, suspectId ->
                        scope.launch { prefsRepo.recordMatchResult(won, suspectId) }
                    }
                )
            }
        }
    }
}

@Composable
private fun JuegoClueApp(
    preferences: UserPreferences,
    saveManager: GameSaveManager,
    onlineRepo: OnlineRoomRepository,
    audioManager: ClueAudioManager,
    onStyleChange: (com.juegoclue.app.data.AppThemeStyle) -> Unit,
    onModeChange: (com.juegoclue.app.data.AppThemeMode) -> Unit,
    onAutoMarkChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onMusicChange: (Boolean) -> Unit,
    onSmartCameraChange: (Boolean) -> Unit,
    onMatchFinished: (Boolean, String) -> Unit
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    var activeGameState by remember { mutableStateOf<ClueGameState?>(null) }
    var setupInitialMode by remember { mutableStateOf(GameMode.SINGLE_PLAYER) }
    var hasSavedGame by remember { mutableStateOf(saveManager.hasSavedGame()) }

    var activeOnlineRoomCode by remember { mutableStateOf<String?>(null) }
    var activeOnlineMyUid by remember { mutableStateOf<String?>(null) }

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                preferences = preferences,
                hasSavedGame = hasSavedGame,
                onContinueSavedGame = {
                    val loaded = saveManager.loadGame()
                    if (loaded != null) {
                        activeGameState = loaded
                        navController.navigate("game")
                    } else {
                        hasSavedGame = false
                    }
                },
                onOpenSinglePlayer = {
                    setupInitialMode = GameMode.SINGLE_PLAYER
                    navController.navigate("setup")
                },
                onOpenLocalMultiplayer = {
                    setupInitialMode = GameMode.LOCAL_PASS_AND_PLAY
                    navController.navigate("setup")
                },
                onOpenOnlineMultiplayer = {
                    navController.navigate("online_lobby")
                },
                onOpenSettings = { navController.navigate("settings") },
                onOpenCatalog = { navController.navigate("catalog") }
            )
        }

        composable("setup") {
            MatchSetupScreen(
                initialMode = setupInitialMode,
                onBack = { navController.popBackStack() },
                onStartGame = { mode, playerCount, suspectId, localNames, rule, diff ->
                    val newState = ClueEngine.createNewGame(
                        mode = mode,
                        playerCount = playerCount,
                        humanSuspectId = suspectId,
                        localPlayerNames = localNames,
                        suggestionRule = rule,
                        difficulty = diff,
                        autoMarkNotes = preferences.autoMarkNotes
                    )
                    activeGameState = newState
                    saveManager.saveGame(newState)
                    hasSavedGame = saveManager.hasSavedGame()
                    navController.navigate("game") {
                        popUpTo("home") { inclusive = false }
                    }
                }
            )
        }

        composable("online_lobby") {
            OnlineLobbyScreen(
                repository = onlineRepo,
                autoMarkNotes = preferences.autoMarkNotes,
                onBack = { navController.popBackStack() },
                onEnterOnlineMatch = { roomCode, myUid ->
                    activeOnlineRoomCode = roomCode
                    activeOnlineMyUid = myUid
                    navController.navigate("online_game") {
                        popUpTo("home") { inclusive = false }
                    }
                }
            )
        }

        composable("online_game") {
            val roomCode = activeOnlineRoomCode
            val myUid = activeOnlineMyUid
            val roomSnap by remember(roomCode) {
                if (roomCode != null) onlineRepo.observeRoom(roomCode) else flowOf(null)
            }.collectAsState(initial = null)

            val myIndex = remember(roomSnap, myUid) {
                roomSnap?.members?.indexOfFirst { it.uid == myUid }?.takeIf { it >= 0 } ?: 0
            }

            val onlineState = remember(roomSnap?.gameStateJson, myIndex) {
                roomSnap?.gameStateJson?.let { raw ->
                    GameSaveManager.deserializeState(raw, localOnlinePlayerIndex = myIndex)
                }
            }

            if (onlineState != null && roomCode != null) {
                GameScreen(
                    gameState = onlineState,
                    preferences = preferences,
                    onUpdateState = { updated ->
                        scope.launch { onlineRepo.pushGameState(roomCode, updated) }
                    },
                    audioManager = audioManager,
                    onMatchFinished = onMatchFinished,
                    onStartNewMatch = {
                        onlineRepo.saveLastRoomCode(null)
                        navController.navigate("online_lobby") {
                            popUpTo("home") { inclusive = false }
                        }
                    },
                    onExitToMenu = {
                        navController.popBackStack("home", inclusive = false)
                    },
                    onAbandonMatch = {
                        onlineRepo.saveLastRoomCode(null)
                        activeOnlineRoomCode = null
                        navController.popBackStack("home", inclusive = false)
                    }
                )
            }
        }

        composable("game") {
            val state = activeGameState
            if (state != null) {
                GameScreen(
                    gameState = state,
                    preferences = preferences,
                    onUpdateState = { updated ->
                        activeGameState = updated
                        saveManager.saveGame(updated)
                        hasSavedGame = saveManager.hasSavedGame()
                    },
                    audioManager = audioManager,
                    onMatchFinished = onMatchFinished,
                    onStartNewMatch = {
                        saveManager.clearSavedGame()
                        hasSavedGame = false
                        navController.navigate("setup") {
                            popUpTo("home") { inclusive = false }
                        }
                    },
                    onExitToMenu = {
                        saveManager.saveGame(state)
                        hasSavedGame = saveManager.hasSavedGame()
                        navController.popBackStack("home", inclusive = false)
                    },
                    onAbandonMatch = {
                        saveManager.clearSavedGame()
                        hasSavedGame = false
                        activeGameState = null
                        navController.popBackStack("home", inclusive = false)
                    }
                )
            }
        }

        composable("settings") {
            SettingsScreen(
                preferences = preferences,
                onBack = { navController.popBackStack() },
                onStyleChange = onStyleChange,
                onModeChange = onModeChange,
                onAutoMarkChange = onAutoMarkChange,
                onSoundChange = onSoundChange,
                onMusicChange = onMusicChange,
                onSmartCameraChange = onSmartCameraChange
            )
        }

        composable("catalog") {
            CatalogScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
