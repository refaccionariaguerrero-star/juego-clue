package com.juegoclue.app.game

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Guardado automático local de la partida en curso (1 Jugador y Modo Local)
 * y serializador JSON reutilizado por la sincronización Online en Firebase.
 */
class GameSaveManager(context: Context) {

    private val saveFile = File(context.filesDir, "saved_clue_match.json")

    fun hasSavedGame(): Boolean = saveFile.exists() && saveFile.length() > 0L

    fun clearSavedGame() {
        if (saveFile.exists()) saveFile.delete()
    }

    fun saveGame(state: ClueGameState) {
        if (state.phase == TurnPhase.GAME_OVER || state.mode == GameMode.ONLINE_FIREBASE) {
            if (state.phase == TurnPhase.GAME_OVER) clearSavedGame()
            return
        }
        runCatching {
            saveFile.writeText(serializeState(state))
        }
    }

    fun loadGame(): ClueGameState? {
        if (!hasSavedGame()) return null
        return deserializeState(saveFile.readText())
    }

    companion object {
        fun serializeState(state: ClueGameState): String {
            val root = JSONObject().apply {
                put("mode", state.mode.name)
                put("suggestionRule", state.suggestionRule.name)
                put("difficulty", state.difficulty.name)
                put("secretSuspect", state.secretEnvelope.suspectId)
                put("secretWeapon", state.secretEnvelope.weaponId)
                put("secretRoom", state.secretEnvelope.roomId)
                put("publicLeftovers", JSONArray(state.publicLeftoverCardIds))
                put("currentPlayerIndex", state.currentPlayerIndex)
                put("turnNumber", state.turnNumber)
                put("phase", state.phase.name)
                put("hasSuggestedThisTurn", state.hasSuggestedThisTurn)
                put("statusBanner", state.statusBanner)
                put("turnTimerSeconds", state.turnTimerSeconds)
                put("winnerIndex", state.winnerIndex ?: -1)

                val weaponsJson = JSONObject()
                state.weaponRoomMap.forEach { (w, r) -> weaponsJson.put(w, r) }
                put("weaponRoomMap", weaponsJson)

                val playersArr = JSONArray()
                state.players.forEach { p ->
                    val pObj = JSONObject().apply {
                        put("index", p.index)
                        put("name", p.name)
                        put("suspectId", p.suspectId)
                        put("isBot", p.isBot)
                        put("hand", JSONArray(p.handCardIds))
                        put("col", p.corridorPos?.col ?: -1)
                        put("row", p.corridorPos?.row ?: -1)
                        put("roomId", p.roomId ?: "")
                        put("isEliminated", p.isEliminated)
                        put("botKnown", JSONArray(p.botKnownCards.toList()))

                        val nbObj = JSONObject()
                        p.notebook.forEach { (cardId, map) ->
                            val rowObj = JSONObject()
                            map.forEach { (pIdx, mark) -> rowObj.put(pIdx.toString(), mark.name) }
                            nbObj.put(cardId, rowObj)
                        }
                        put("notebook", nbObj)
                    }
                    playersArr.put(pObj)
                }
                put("players", playersArr)

                val histArr = JSONArray()
                state.history.take(40).forEach { h ->
                    histArr.put(
                        JSONObject().apply {
                            put("turn", h.turnNumber)
                            put("suggesterIndex", h.suggesterIndex)
                            put("suggesterName", h.suggesterName)
                            put("suspectId", h.suspectId)
                            put("weaponId", h.weaponId)
                            put("roomId", h.roomId)
                            put("refuterIndex", h.refuterIndex ?: -1)
                            put("refuterName", h.refuterName ?: "")
                            put("revealedCardId", h.revealedCardId ?: "")
                        }
                    )
                }
                put("history", histArr)
            }
            return root.toString()
        }

        fun deserializeState(rawJson: String, localOnlinePlayerIndex: Int? = null): ClueGameState? {
            return runCatching {
                val root = JSONObject(rawJson)
                val mode = GameMode.valueOf(root.getString("mode"))
                val rule = SuggestionRule.valueOf(root.getString("suggestionRule"))
                val diff = BotDifficulty.valueOf(root.getString("difficulty"))
                val envelope = SecretEnvelope(
                    suspectId = root.getString("secretSuspect"),
                    weaponId = root.getString("secretWeapon"),
                    roomId = root.getString("secretRoom")
                )

                val leftoversArr = root.getJSONArray("publicLeftovers")
                val leftovers = List(leftoversArr.length()) { leftoversArr.getString(it) }

                val weaponsObj = root.getJSONObject("weaponRoomMap")
                val weaponRoomMap = mutableMapOf<String, String>()
                weaponsObj.keys().forEach { k -> weaponRoomMap[k] = weaponsObj.getString(k) }

                val playersArr = root.getJSONArray("players")
                val players = List(playersArr.length()) { i ->
                    val pObj = playersArr.getJSONObject(i)
                    val handArr = pObj.getJSONArray("hand")
                    val knownArr = pObj.getJSONArray("botKnown")
                    val col = pObj.getInt("col")
                    val row = pObj.getInt("row")
                    val roomId = pObj.getString("roomId").takeIf { it.isNotBlank() }

                    val nbMap = mutableMapOf<String, Map<Int, NotebookMark>>()
                    val nbObj = pObj.getJSONObject("notebook")
                    nbObj.keys().forEach { cardId ->
                        val rowObj = nbObj.getJSONObject(cardId)
                        val inner = mutableMapOf<Int, NotebookMark>()
                        rowObj.keys().forEach { idxStr ->
                            inner[idxStr.toInt()] = NotebookMark.valueOf(rowObj.getString(idxStr))
                        }
                        nbMap[cardId] = inner
                    }

                    PlayerState(
                        index = pObj.getInt("index"),
                        name = pObj.getString("name"),
                        suspectId = pObj.getString("suspectId"),
                        isBot = pObj.getBoolean("isBot"),
                        handCardIds = List(handArr.length()) { handArr.getString(it) },
                        corridorPos = if (col >= 0 && row >= 0) GridPos(col, row) else null,
                        roomId = roomId,
                        isEliminated = pObj.getBoolean("isEliminated"),
                        notebook = nbMap,
                        botKnownCards = List(knownArr.length()) { knownArr.getString(it) }.toSet()
                    )
                }

                val histArr = root.getJSONArray("history")
                val history = List(histArr.length()) { i ->
                    val h = histArr.getJSONObject(i)
                    val rIdx = h.getInt("refuterIndex")
                    SuggestionEntry(
                        turnNumber = h.getInt("turn"),
                        suggesterIndex = h.getInt("suggesterIndex"),
                        suggesterName = h.getString("suggesterName"),
                        suspectId = h.getString("suspectId"),
                        weaponId = h.getString("weaponId"),
                        roomId = h.getString("roomId"),
                        refuterIndex = if (rIdx >= 0) rIdx else null,
                        refuterName = h.getString("refuterName").takeIf { it.isNotBlank() },
                        revealedCardId = h.getString("revealedCardId").takeIf { it.isNotBlank() }
                    )
                }

                val savedPhase = TurnPhase.valueOf(root.getString("phase"))
                val safePhase = if (savedPhase == TurnPhase.MOVING || savedPhase == TurnPhase.AWAITING_REFUTATION) {
                    TurnPhase.ROLL_OR_PASSAGE
                } else savedPhase

                val winnerIdx = root.optInt("winnerIndex", -1).takeIf { it >= 0 }

                ClueGameState(
                    mode = mode,
                    suggestionRule = rule,
                    difficulty = diff,
                    secretEnvelope = envelope,
                    publicLeftoverCardIds = leftovers,
                    players = players,
                    weaponRoomMap = weaponRoomMap,
                    currentPlayerIndex = root.getInt("currentPlayerIndex"),
                    turnNumber = root.getInt("turnNumber"),
                    phase = safePhase,
                    hasSuggestedThisTurn = root.optBoolean("hasSuggestedThisTurn", false),
                    history = history,
                    statusBanner = root.getString("statusBanner"),
                    winnerIndex = winnerIdx,
                    turnTimerSeconds = root.optInt("turnTimerSeconds", 0),
                    onlineLocalPlayerIndex = localOnlinePlayerIndex
                )
            }.getOrNull()
        }
    }
}
