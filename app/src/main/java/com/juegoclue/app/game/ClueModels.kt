package com.juegoclue.app.game

/**
 * Modos de juego locales (Fase 1) y Online (Fase 2).
 */
enum class GameMode {
    SINGLE_PLAYER,
    LOCAL_PASS_AND_PLAY,
    ONLINE_FIREBASE
}

/**
 * Regla configurable para elegir habitación al hacer una sugerencia.
 */
enum class SuggestionRule {
    CLASSIC, // Solo la habitación donde estás parado (regla oficial)
    FREE     // Cualquiera de las 9 habitaciones
}

/**
 * Nivel de inteligencia deductiva de los bots.
 */
enum class BotDifficulty {
    EASY,
    NORMAL,
    HARD
}

/**
 * Marca en la Libreta de Detective.
 */
enum class NotebookMark {
    NONE,
    CROSS,    // ✗ Descartado
    CHECK,    // ✓ Vista / Confirmada en mano
    QUESTION  // ? Sospecha / Duda
}

/**
 * Fases dentro de un turno de Clue.
 */
enum class TurnPhase {
    PRIVACY_HANDOFF,     // Pantalla de privacidad antes del turno en Modo Local
    ROLL_OR_PASSAGE,     // Puede tirar 2 dados o usar pasadizo secreto (si está en esquina)
    MOVING,              // Eligiendo casilla o habitación alcanzada
    ROOM_ACTION,         // Acaba de entrar a una sala (o puede sugerir/acusar/terminar)
    AWAITING_REFUTATION, // En modo local, un jugador humano debe elegir qué carta mostrar en secreto
    REFUTATION_RESULT,   // Mostrando resultado de la refutación al jugador actual
    GAME_OVER            // Alguien ganó o todos fueron eliminados (revelación del Sobre)
}

/**
 * Sobre confidencial con las 3 cartas secretas del crimen.
 */
data class SecretEnvelope(
    val suspectId: String,
    val weaponId: String,
    val roomId: String
)

/**
 * Estado individual de cada jugador (humano o bot).
 */
data class PlayerState(
    val index: Int,
    val name: String,
    val suspectId: String,
    val isBot: Boolean,
    val handCardIds: List<String>,
    val corridorPos: GridPos?,
    val roomId: String?,
    val isEliminated: Boolean = false,
    val pulledToRoomBySuggestion: Boolean = false,
    // Memoria privada de cada jugador (libreta: cardId -> (playerIndex -> marca))
    val notebook: Map<String, Map<Int, NotebookMark>> = emptyMap(),
    // Conocimiento interno de bots: cartas que el bot ya sabe que NO están en el sobre
    val botKnownCards: Set<String> = emptySet()
)

/**
 * Registro de una sugerencia realizada durante la partida.
 */
data class SuggestionEntry(
    val turnNumber: Int,
    val suggesterIndex: Int,
    val suggesterName: String,
    val suspectId: String,
    val weaponId: String,
    val roomId: String,
    val refuterIndex: Int?,        // null si nadie pudo refutar
    val refuterName: String?,
    val revealedCardId: String?    // Solo visible para quien sugirió
)

/**
 * Estado de refutación pendiente (cuando un humano debe elegir qué carta mostrar).
 */
data class PendingRefutation(
    val suggesterIndex: Int,
    val refuterIndex: Int,
    val suspectId: String,
    val weaponId: String,
    val roomId: String,
    val matchingCardIds: List<String>
)

/**
 * Estado completo e inmutable de una partida de Juego Clue.
 */
data class ClueGameState(
    val mode: GameMode,
    val suggestionRule: SuggestionRule,
    val difficulty: BotDifficulty,
    val secretEnvelope: SecretEnvelope,
    val publicLeftoverCardIds: List<String>, // Cartas sobrantes visibles boca arriba (4 o 5 jugadores)
    val players: List<PlayerState>,
    val weaponRoomMap: Map<String, String>,  // En qué habitación está cada arma
    val currentPlayerIndex: Int,
    val turnNumber: Int = 1,
    val phase: TurnPhase = TurnPhase.ROLL_OR_PASSAGE,
    val lastDice: Pair<Int, Int>? = null,
    val reachable: ReachableTargets = ReachableTargets(emptySet(), emptySet(), emptyMap()),
    val hasSuggestedThisTurn: Boolean = false,
    val pendingRefutation: PendingRefutation? = null,
    val lastSuggestion: SuggestionEntry? = null,
    val history: List<SuggestionEntry> = emptyList(),
    val statusBanner: String = "Tira los dados para comenzar tu turno.",
    val winnerIndex: Int? = null,
    val lastAccusationWasWrongBy: Int? = null,
    val cameraFocusRoomId: String? = null,
    val turnTimerSeconds: Int = 0,          // 0 = sin límite, 60 o 90 segundos en Online
    val onlineLocalPlayerIndex: Int? = null // Índice del jugador dueño de este celular en Online
) {
    val currentPlayer: PlayerState get() = players[currentPlayerIndex]

    /**
     * Índice del jugador cuya mano y libreta se deben mostrar en pantalla.
     * - Online: siempre el dueño de este celular.
     * - 1 Jugador: siempre el humano (índice 0).
     * - Local: el jugador en turno.
     */
    val viewingPlayerIndex: Int
        get() = when (mode) {
            GameMode.ONLINE_FIREBASE -> onlineLocalPlayerIndex ?: 0
            GameMode.SINGLE_PLAYER -> players.indexOfFirst { !it.isBot }.coerceAtLeast(0)
            GameMode.LOCAL_PASS_AND_PLAY -> currentPlayerIndex
        }
}

