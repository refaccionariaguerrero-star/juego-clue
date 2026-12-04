package com.juegoclue.app.game

import com.juegoclue.app.model.ClueCatalog
import kotlin.random.Random

/**
 * Motor oficial de reglas de Juego Clue + Inteligencia Artificial deductiva para bots.
 *
 * Implementa:
 * - Sobre confidencial (1 sospechoso, 1 arma, 1 habitación).
 * - Cartas sobrantes visibles boca arriba (con 4 o 5 jugadores).
 * - Tirada de 2 dados, movimiento BFS en cuadrícula 24×25 y los 4 pasadizos secretos.
 * - Sugerencias en modo Clásico (sala actual) o Libre (cualquier sala), moviendo sospechoso y arma.
 * - Refutaciones en sentido horario (privadas).
 * - Acusación final con eliminación parcial (sigues refutando aunque falles).
 */
object ClueEngine {

    /**
     * Crea una nueva partida lista para iniciar.
     */
    fun createNewGame(
        mode: GameMode,
        playerCount: Int,
        humanSuspectId: String,
        localPlayerNames: List<String>,
        suggestionRule: SuggestionRule,
        difficulty: BotDifficulty,
        autoMarkNotes: Boolean
    ): ClueGameState {
        val clampedCount = playerCount.coerceIn(3, 6)

        // 1. Elegir el Sobre Confidencial al azar
        val secretSuspect = ClueCatalog.suspects.random().id
        val secretWeapon = ClueCatalog.weapons.random().id
        val secretRoom = ClueCatalog.rooms.random().id
        val envelope = SecretEnvelope(secretSuspect, secretWeapon, secretRoom)

        // 2. Preparar el mazo restante (18 cartas) y separar sobrantes visibles
        val remainingDeck = (
            ClueCatalog.suspects.map { it.id } +
                ClueCatalog.weapons.map { it.id } +
                ClueCatalog.rooms.map { it.id }
            ).filterNot { it == secretSuspect || it == secretWeapon || it == secretRoom }
            .shuffled()

        val cardsPerPlayer = remainingDeck.size / clampedCount
        val dealtCount = cardsPerPlayer * clampedCount
        val publicLeftovers = remainingDeck.drop(dealtCount)

        // 3. Asignar sospechosos a los jugadores (respetando la elección del Jugador 1)
        val orderedSuspectIds = buildList {
            add(humanSuspectId)
            ClueCatalog.suspects.map { it.id }.filterNot { it == humanSuspectId }.forEach { add(it) }
        }.take(clampedCount)

        // 4. Crear cada jugador con sus cartas repartidas y su posición inicial oficial
        val players = orderedSuspectIds.mapIndexed { idx, suspectId ->
            val suspectInfo = ClueCatalog.suspects.first { it.id == suspectId }
            val isBot = (mode == GameMode.SINGLE_PLAYER && idx > 0)
            val playerName = when {
                mode == GameMode.SINGLE_PLAYER && idx == 0 -> "Tú (${suspectInfo.shortName})"
                mode == GameMode.SINGLE_PLAYER -> "${suspectInfo.shortName} (Bot)"
                else -> localPlayerNames.getOrNull(idx)?.takeIf { it.isNotBlank() }
                    ?: "Jugador ${idx + 1} (${suspectInfo.shortName})"
            }
            val hand = remainingDeck.subList(idx * cardsPerPlayer, (idx + 1) * cardsPerPlayer)

            // Pre-marcar cartas propias y sobrantes públicas en la libreta si autoMarkNotes está activo
            val initialNotebook = mutableMapOf<String, Map<Int, NotebookMark>>()
            if (autoMarkNotes) {
                hand.forEach { cardId ->
                    initialNotebook[cardId] = mapOf(idx to NotebookMark.CHECK)
                }
                publicLeftovers.forEach { cardId ->
                    initialNotebook[cardId] = mapOf(idx to NotebookMark.CROSS)
                }
            }

            PlayerState(
                index = idx,
                name = playerName,
                suspectId = suspectId,
                isBot = isBot,
                handCardIds = hand,
                corridorPos = BoardData.startPositions[suspectId] ?: GridPos(7, 24),
                roomId = null,
                notebook = initialNotebook,
                botKnownCards = (hand + publicLeftovers).toSet()
            )
        }

        // 5. Distribuir las 6 armas en habitaciones distintas al inicio
        val initialWeaponRooms = ClueCatalog.weapons.map { it.id }
            .zip(ClueCatalog.rooms.map { it.id }.shuffled())
            .toMap()

        // 6. En Clue clásico, Escarlata siempre inicia si está en partida; si no, Jugador 0
        val startPlayerIndex = players.indexOfFirst { it.suspectId == "escarlata" }.takeIf { it >= 0 } ?: 0
        val initialPhase = if (mode == GameMode.LOCAL_PASS_AND_PLAY) {
            TurnPhase.PRIVACY_HANDOFF
        } else {
            TurnPhase.ROLL_OR_PASSAGE
        }

        return ClueGameState(
            mode = mode,
            suggestionRule = suggestionRule,
            difficulty = difficulty,
            secretEnvelope = envelope,
            publicLeftoverCardIds = publicLeftovers,
            players = players,
            weaponRoomMap = initialWeaponRooms,
            currentPlayerIndex = startPlayerIndex,
            turnNumber = 1,
            phase = initialPhase,
            statusBanner = "Turno de ${players[startPlayerIndex].name}. Tira los dados."
        )
    }

    /**
     * Confirma que el jugador correcto tiene el celular en Modo Local.
     */
    fun confirmPrivacyHandoff(state: ClueGameState): ClueGameState {
        return state.copy(
            phase = TurnPhase.ROLL_OR_PASSAGE,
            statusBanner = "Turno de ${state.currentPlayer.name}. Tira los dados o usa pasadizo."
        )
    }

    /**
     * Tira 2 dados (1..6 + 1..6) y calcula todas las casillas y habitaciones alcanzables.
     */
    fun rollDice(state: ClueGameState): ClueGameState {
        if (state.phase != TurnPhase.ROLL_OR_PASSAGE) return state
        val d1 = Random.nextInt(1, 7)
        val d2 = Random.nextInt(1, 7)
        val total = d1 + d2

        val player = state.currentPlayer
        val occupied = state.players
            .filter { it.index != player.index && it.corridorPos != null }
            .mapNotNull { it.corridorPos }
            .toSet()

        val reachable = BoardData.computeReachable(
            startPos = player.corridorPos,
            currentRoomId = player.roomId,
            steps = total,
            occupiedCorridorTiles = occupied
        )

        return if (reachable.corridorTiles.isEmpty() && reachable.roomIds.isEmpty()) {
            state.copy(
                lastDice = d1 to d2,
                reachable = reachable,
                phase = TurnPhase.ROOM_ACTION,
                statusBanner = "${player.name} sacó $d1 + $d2 = $total pero las salidas están bloqueadas."
            )
        } else {
            state.copy(
                lastDice = d1 to d2,
                reachable = reachable,
                phase = TurnPhase.MOVING,
                statusBanner = "${player.name} sacó $d1 + $d2 = $total pasos. Elige destino."
            )
        }
    }

    /**
     * Usa el pasadizo secreto de la habitación de esquina actual (sin tirar dados).
     */
    fun useSecretPassage(state: ClueGameState): ClueGameState {
        if (state.phase != TurnPhase.ROLL_OR_PASSAGE) return state
        val player = state.currentPlayer
        val currentRoom = player.roomId?.let { BoardData.roomsById[it] } ?: return state
        val destRoomId = currentRoom.secretPassageToRoomId ?: return state
        val destRoom = BoardData.roomsById[destRoomId] ?: return state

        val updatedPlayers = state.players.map {
            if (it.index == player.index) {
                it.copy(corridorPos = null, roomId = destRoomId, pulledToRoomBySuggestion = false)
            } else it
        }

        return state.copy(
            players = updatedPlayers,
            phase = TurnPhase.ROOM_ACTION,
            lastDice = null,
            reachable = ReachableTargets(emptySet(), emptySet(), emptyMap()),
            cameraFocusRoomId = destRoomId,
            statusBanner = "${player.name} usó el pasadizo secreto hacia ${destRoom.name}."
        )
    }

    /**
     * Mueve al jugador actual a una casilla de pasillo válida.
     */
    fun moveToCorridor(state: ClueGameState, target: GridPos): ClueGameState {
        if (state.phase != TurnPhase.MOVING || target !in state.reachable.corridorTiles) return state
        val player = state.currentPlayer
        val updatedPlayers = state.players.map {
            if (it.index == player.index) {
                it.copy(corridorPos = target, roomId = null, pulledToRoomBySuggestion = false)
            } else it
        }
        return state.copy(
            players = updatedPlayers,
            phase = TurnPhase.ROOM_ACTION,
            reachable = ReachableTargets(emptySet(), emptySet(), emptyMap()),
            statusBanner = "${player.name} avanzó por el pasillo. Puedes acusar o terminar turno."
        )
    }

    /**
     * Entra a una habitación alcanzada tras tirar los dados.
     */
    fun enterRoom(state: ClueGameState, roomId: String): ClueGameState {
        if (state.phase != TurnPhase.MOVING || roomId !in state.reachable.roomIds) return state
        val player = state.currentPlayer
        val room = BoardData.roomsById[roomId] ?: return state
        val updatedPlayers = state.players.map {
            if (it.index == player.index) {
                it.copy(corridorPos = null, roomId = roomId, pulledToRoomBySuggestion = false)
            } else it
        }
        return state.copy(
            players = updatedPlayers,
            phase = TurnPhase.ROOM_ACTION,
            reachable = ReachableTargets(emptySet(), emptySet(), emptyMap()),
            cameraFocusRoomId = roomId,
            statusBanner = "${player.name} entró a ${room.name}. ¡Haz una sugerencia!"
        )
    }

    /**
     * Verifica si el jugador actual puede hacer una sugerencia en este momento.
     */
    fun canSuggestNow(state: ClueGameState): Boolean {
        if (state.hasSuggestedThisTurn) return false
        if (state.phase != TurnPhase.ROOM_ACTION && state.phase != TurnPhase.ROLL_OR_PASSAGE) return false
        return when (state.suggestionRule) {
            SuggestionRule.CLASSIC -> state.currentPlayer.roomId != null
            SuggestionRule.FREE -> state.phase == TurnPhase.ROOM_ACTION || state.currentPlayer.roomId != null
        }
    }

    /**
     * Ejecuta una sugerencia: traslada al sospechoso y el arma a la habitación sugerida,
     * y busca en sentido horario al primer jugador que pueda refutar.
     */
    fun makeSuggestion(
        state: ClueGameState,
        suspectId: String,
        weaponId: String,
        roomId: String,
        autoMarkNotes: Boolean
    ): ClueGameState {
        val suggester = state.currentPlayer
        val effectiveRoomId = if (state.suggestionRule == SuggestionRule.CLASSIC && suggester.roomId != null) {
            suggester.roomId
        } else {
            roomId
        }

        // Trasladar al sospechoso sugerido y al arma a la habitación
        val movedPlayers = state.players.map { p ->
            if (p.suspectId == suspectId) {
                p.copy(corridorPos = null, roomId = effectiveRoomId, pulledToRoomBySuggestion = true)
            } else p
        }
        val movedWeapons = state.weaponRoomMap.toMutableMap().apply {
            put(weaponId, effectiveRoomId)
        }

        // Buscar en sentido horario al primer jugador con alguna de las 3 cartas
        val count = movedPlayers.size
        var refuter: PlayerState? = null
        var matchingCards: List<String> = emptyList()

        for (offset in 1 until count) {
            val candidate = movedPlayers[(suggester.index + offset) % count]
            val matches = candidate.handCardIds.filter {
                it == suspectId || it == weaponId || it == effectiveRoomId
            }
            if (matches.isNotEmpty()) {
                refuter = candidate
                matchingCards = matches
                break
            }
        }

        val stateWithMove = state.copy(
            players = movedPlayers,
            weaponRoomMap = movedWeapons,
            hasSuggestedThisTurn = true,
            cameraFocusRoomId = effectiveRoomId
        )

        // Caso 1: Nadie pudo refutar
        if (refuter == null) {
            val entry = SuggestionEntry(
                turnNumber = state.turnNumber,
                suggesterIndex = suggester.index,
                suggesterName = suggester.name,
                suspectId = suspectId,
                weaponId = weaponId,
                roomId = effectiveRoomId,
                refuterIndex = null,
                refuterName = null,
                revealedCardId = null
            )
            return stateWithMove.copy(
                phase = TurnPhase.REFUTATION_RESULT,
                lastSuggestion = entry,
                history = listOf(entry) + state.history,
                statusBanner = "¡Nadie pudo refutar la sugerencia de ${suggester.name}!"
            )
        }

        // Caso 2: El refutador es un humano con más de 1 carta coincidente (o modo local) -> elegir carta
        if (!refuter.isBot && (matchingCards.size > 1 || state.mode == GameMode.LOCAL_PASS_AND_PLAY)) {
            return stateWithMove.copy(
                phase = TurnPhase.AWAITING_REFUTATION,
                pendingRefutation = PendingRefutation(
                    suggesterIndex = suggester.index,
                    refuterIndex = refuter.index,
                    suspectId = suspectId,
                    weaponId = weaponId,
                    roomId = effectiveRoomId,
                    matchingCardIds = matchingCards
                ),
                statusBanner = "${refuter.name} debe mostrar 1 carta en secreto."
            )
        }

        // Caso 3: El refutador es Bot (o humano con 1 sola coincidencia en 1 Jugador) -> resuelve directo
        val chosenCard = matchingCards.random()
        return completeRefutation(
            state = stateWithMove,
            suggesterIndex = suggester.index,
            refuterIndex = refuter.index,
            suspectId = suspectId,
            weaponId = weaponId,
            roomId = effectiveRoomId,
            revealedCardId = chosenCard,
            autoMarkNotes = autoMarkNotes
        )
    }

    /**
     * Completa una refutación cuando un humano eligió qué carta mostrar (o un bot respondió).
     */
    fun resolvePendingRefutation(
        state: ClueGameState,
        chosenCardId: String,
        autoMarkNotes: Boolean
    ): ClueGameState {
        val pending = state.pendingRefutation ?: return state
        return completeRefutation(
            state = state.copy(pendingRefutation = null),
            suggesterIndex = pending.suggesterIndex,
            refuterIndex = pending.refuterIndex,
            suspectId = pending.suspectId,
            weaponId = pending.weaponId,
            roomId = pending.roomId,
            revealedCardId = chosenCardId,
            autoMarkNotes = autoMarkNotes
        )
    }

    private fun completeRefutation(
        state: ClueGameState,
        suggesterIndex: Int,
        refuterIndex: Int,
        suspectId: String,
        weaponId: String,
        roomId: String,
        revealedCardId: String,
        autoMarkNotes: Boolean
    ): ClueGameState {
        val suggester = state.players[suggesterIndex]
        val refuter = state.players[refuterIndex]

        val entry = SuggestionEntry(
            turnNumber = state.turnNumber,
            suggesterIndex = suggesterIndex,
            suggesterName = suggester.name,
            suspectId = suspectId,
            weaponId = weaponId,
            roomId = roomId,
            refuterIndex = refuterIndex,
            refuterName = refuter.name,
            revealedCardId = revealedCardId
        )

        // Actualizar conocimiento del bot que sugirió + auto-marcar libreta si corresponde
        val updatedPlayers = state.players.map { p ->
            if (p.index == suggesterIndex) {
                val updatedKnown = p.botKnownCards + revealedCardId
                val updatedNotebook = if (autoMarkNotes) {
                    val cardMarks = p.notebook[revealedCardId].orEmpty().toMutableMap()
                    cardMarks[refuterIndex] = NotebookMark.CHECK
                    p.notebook + (revealedCardId to cardMarks)
                } else {
                    p.notebook
                }
                p.copy(botKnownCards = updatedKnown, notebook = updatedNotebook)
            } else p
        }

        return state.copy(
            players = updatedPlayers,
            phase = TurnPhase.REFUTATION_RESULT,
            lastSuggestion = entry,
            history = listOf(entry) + state.history,
            statusBanner = "${refuter.name} refutó la sugerencia de ${suggester.name}."
        )
    }

    /**
     * Cierra el panel de resultado de refutación y permite acusar o terminar turno.
     */
    fun acknowledgeRefutationResult(state: ClueGameState): ClueGameState {
        if (state.phase != TurnPhase.REFUTATION_RESULT) return state
        return state.copy(
            phase = TurnPhase.ROOM_ACTION,
            statusBanner = "Turno de ${state.currentPlayer.name}. Puedes acusar o terminar turno."
        )
    }

    /**
     * Procesa una Acusación Final.
     * - Si coincide con el Sobre Confidencial -> el jugador gana y termina la partida.
     * - Si falla -> queda eliminado de moverse/acusar, pero sigue refutando.
     */
    fun makeAccusation(
        state: ClueGameState,
        suspectId: String,
        weaponId: String,
        roomId: String
    ): ClueGameState {
        val accuser = state.currentPlayer
        val correct = (
            suspectId == state.secretEnvelope.suspectId &&
                weaponId == state.secretEnvelope.weaponId &&
                roomId == state.secretEnvelope.roomId
            )

        if (correct) {
            return state.copy(
                phase = TurnPhase.GAME_OVER,
                winnerIndex = accuser.index,
                lastAccusationWasWrongBy = null,
                statusBanner = "¡${accuser.name} resolvió el misterio y ganó la partida!"
            )
        }

        // Acusación incorrecta -> jugador eliminado
        val updatedPlayers = state.players.map {
            if (it.index == accuser.index) it.copy(isEliminated = true) else it
        }
        val activePlayers = updatedPlayers.filterNot { it.isEliminated }

        // Si solo queda 1 jugador activo (o ninguno), termina la partida
        if (activePlayers.size <= 1) {
            val lastStanding = activePlayers.firstOrNull()?.index
            return state.copy(
                players = updatedPlayers,
                phase = TurnPhase.GAME_OVER,
                winnerIndex = lastStanding,
                lastAccusationWasWrongBy = accuser.index,
                statusBanner = if (lastStanding != null) {
                    "${accuser.name} falló su acusación. ¡${updatedPlayers[lastStanding].name} gana por ser el último detective activo!"
                } else {
                    "Todos los detectives fallaron. El misterio quedó sin resolver."
                }
            )
        }

        // Pasa automáticamente al siguiente jugador no eliminado
        return advanceToNextTurn(
            state.copy(
                players = updatedPlayers,
                lastAccusationWasWrongBy = accuser.index
            )
        )
    }

    /**
     * Termina el turno actual y avanza al siguiente jugador no eliminado.
     */
    fun endTurn(state: ClueGameState): ClueGameState {
        if (state.phase == TurnPhase.GAME_OVER) return state
        return advanceToNextTurn(state)
    }

    private fun advanceToNextTurn(state: ClueGameState): ClueGameState {
        val count = state.players.size
        var nextIdx = (state.currentPlayerIndex + 1) % count
        var guard = 0
        while (state.players[nextIdx].isEliminated && guard < count) {
            nextIdx = (nextIdx + 1) % count
            guard++
        }

        val nextPlayer = state.players[nextIdx]
        val nextPhase = if (state.mode == GameMode.LOCAL_PASS_AND_PLAY && !nextPlayer.isBot) {
            TurnPhase.PRIVACY_HANDOFF
        } else {
            TurnPhase.ROLL_OR_PASSAGE
        }

        return state.copy(
            currentPlayerIndex = nextIdx,
            turnNumber = state.turnNumber + 1,
            phase = nextPhase,
            lastDice = null,
            reachable = ReachableTargets(emptySet(), emptySet(), emptyMap()),
            hasSuggestedThisTurn = false,
            pendingRefutation = null,
            cameraFocusRoomId = nextPlayer.roomId,
            statusBanner = "Turno de ${nextPlayer.name}."
        )
    }

    /**
     * Alterna una marca en la Libreta de Detective del jugador que está viendo la pantalla.
     */
    fun cycleNotebookMark(state: ClueGameState, cardId: String, targetPlayerIndex: Int): ClueGameState {
        val viewerIdx = state.viewingPlayerIndex
        val viewer = state.players[viewerIdx]
        val currentMap = viewer.notebook[cardId].orEmpty().toMutableMap()
        val currentMark = currentMap[targetPlayerIndex] ?: NotebookMark.NONE
        val nextMark = when (currentMark) {
            NotebookMark.NONE -> NotebookMark.CROSS
            NotebookMark.CROSS -> NotebookMark.CHECK
            NotebookMark.CHECK -> NotebookMark.QUESTION
            NotebookMark.QUESTION -> NotebookMark.NONE
        }
        currentMap[targetPlayerIndex] = nextMark
        val updatedNotebook = viewer.notebook + (cardId to currentMap)
        val updatedPlayers = state.players.map {
            if (it.index == viewerIdx) it.copy(notebook = updatedNotebook) else it
        }
        return state.copy(players = updatedPlayers)
    }

    /**
     * Ejecuta un turno completo de Bot con lógica deductiva según la dificultad.
     */
    fun executeBotTurn(state: ClueGameState, autoMarkNotes: Boolean): ClueGameState {
        val bot = state.currentPlayer
        if (!bot.isBot || state.phase == TurnPhase.GAME_OVER) return state

        // 1. Verificar si el bot ya dedujo el sobre completo (solo quedan 1 de cada categoría desconocidos)
        val unknownSuspects = ClueCatalog.suspects.map { it.id }.filterNot { it in bot.botKnownCards }
        val unknownWeapons = ClueCatalog.weapons.map { it.id }.filterNot { it in bot.botKnownCards }
        val unknownRooms = ClueCatalog.rooms.map { it.id }.filterNot { it in bot.botKnownCards }

        val shouldAccuse = unknownSuspects.size == 1 && unknownWeapons.size == 1 && unknownRooms.size == 1
        if (shouldAccuse) {
            return makeAccusation(
                state = state,
                suspectId = unknownSuspects.first(),
                weaponId = unknownWeapons.first(),
                roomId = unknownRooms.first()
            )
        }

        // 2. Movimiento del bot: si está en esquina con pasadizo a una sala desconocida, úsalo en Normal/Difícil
        var working = state
        val currentRoom = bot.roomId?.let { BoardData.roomsById[it] }
        val passageDest = currentRoom?.secretPassageToRoomId
        if (passageDest != null && passageDest in unknownRooms && state.difficulty != BotDifficulty.EASY) {
            working = useSecretPassage(working)
        } else {
            working = rollDice(working)
            if (working.phase == TurnPhase.MOVING) {
                val targetRoom = working.reachable.roomIds.firstOrNull { it in unknownRooms }
                    ?: working.reachable.roomIds.firstOrNull()

                working = if (targetRoom != null) {
                    enterRoom(working, targetRoom)
                } else {
                    // Avanzar hacia la puerta de la habitación desconocida más cercana
                    val desiredDoor = pickClosestDoorToUnknownRoom(
                        from = working.currentPlayer.corridorPos ?: GridPos(7, 24),
                        unknownRoomIds = unknownRooms
                    )
                    val bestTile = working.reachable.corridorTiles.minByOrNull { tile ->
                        kotlin.math.abs(tile.col - desiredDoor.col) + kotlin.math.abs(tile.row - desiredDoor.row)
                    }
                    if (bestTile != null) moveToCorridor(working, bestTile) else working.copy(phase = TurnPhase.ROOM_ACTION)
                }
            }
        }

        // 3. Si el bot puede sugerir, arma una sugerencia inteligente buscando pistas desconocidas
        if (canSuggestNow(working)) {
            val suspectChoice = when (state.difficulty) {
                BotDifficulty.EASY -> ClueCatalog.suspects.random().id
                else -> (unknownSuspects.ifEmpty { ClueCatalog.suspects.map { it.id } }).random()
            }
            val weaponChoice = when (state.difficulty) {
                BotDifficulty.EASY -> ClueCatalog.weapons.random().id
                else -> (unknownWeapons.ifEmpty { ClueCatalog.weapons.map { it.id } }).random()
            }
            val roomChoice = working.currentPlayer.roomId
                ?: (unknownRooms.ifEmpty { ClueCatalog.rooms.map { it.id } }).random()

            working = makeSuggestion(
                state = working,
                suspectId = suspectChoice,
                weaponId = weaponChoice,
                roomId = roomChoice,
                autoMarkNotes = autoMarkNotes
            )

            // Si un humano debe elegir qué carta mostrar al bot, detenemos aquí para esperar al humano
            if (working.phase == TurnPhase.AWAITING_REFUTATION) {
                return working
            }
        }

        // 4. Terminar turno del bot
        return endTurn(working)
    }

    private fun pickClosestDoorToUnknownRoom(from: GridPos, unknownRoomIds: List<String>): GridPos {
        val candidateDoors = unknownRoomIds
            .mapNotNull { BoardData.roomsById[it] }
            .flatMap { it.doorCorridorTiles }
            .ifEmpty { BoardData.rooms.flatMap { it.doorCorridorTiles } }

        return candidateDoors.minByOrNull { door ->
            kotlin.math.abs(door.col - from.col) + kotlin.math.abs(door.row - from.row)
        } ?: GridPos(11, 17)
    }

    /**
     * Obtiene el nombre legible en español de cualquier carta por su ID.
     */
    fun cardDisplayName(cardId: String): String {
        ClueCatalog.suspects.firstOrNull { it.id == cardId }?.let { return it.fullName }
        ClueCatalog.weapons.firstOrNull { it.id == cardId }?.let { return it.name }
        ClueCatalog.rooms.firstOrNull { it.id == cardId }?.let { return it.name }
        return cardId
    }
}

