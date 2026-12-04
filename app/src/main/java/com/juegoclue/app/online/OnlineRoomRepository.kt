package com.juegoclue.app.online

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.juegoclue.app.game.BotDifficulty
import com.juegoclue.app.game.ClueEngine
import com.juegoclue.app.game.ClueGameState
import com.juegoclue.app.game.GameMode
import com.juegoclue.app.game.GameSaveManager
import com.juegoclue.app.game.SuggestionRule
import com.juegoclue.app.model.ClueCatalog
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/**
 * Jugador conectado dentro de una sala Online.
 */
data class OnlineLobbyMember(
    val uid: String,
    val name: String,
    val suspectId: String,
    val isHost: Boolean
)

/**
 * Instantánea en tiempo real de una sala Online en Firebase Realtime Database.
 */
data class OnlineRoomSnapshot(
    val code: String,
    val hostUid: String,
    val status: String, // "LOBBY" o "PLAYING"
    val suggestionRule: SuggestionRule,
    val turnTimerSeconds: Int,
    val fillWithBots: Boolean,
    val members: List<OnlineLobbyMember>,
    val gameStateJson: String?
)

/**
 * Repositorio de Multijugador Online por Salas con Clave usando Firebase Auth Anónimo +
 * Firebase Realtime Database, con reconexión automática guardando el último código de sala.
 */
class OnlineRoomRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("clue_online_session", Context.MODE_PRIVATE)

    /**
     * Verifica de forma segura si el archivo `app/google-services.json` fue configurado en el build.
     */
    fun isFirebaseConfigured(): Boolean {
        return runCatching {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)
    }

    fun getLastRoomCode(): String? = prefs.getString("last_room_code", null)

    fun saveLastRoomCode(code: String?) {
        prefs.edit().apply {
            if (code == null) remove("last_room_code") else putString("last_room_code", code)
        }.apply()
    }

    /**
     * Autenticación anónima transparente para que los amigos puedan entrar sin crear cuenta.
     */
    suspend fun ensureSignedInUid(): String {
        val auth = FirebaseAuth.getInstance()
        val current = auth.currentUser
        if (current != null) return current.uid
        val result = auth.signInAnonymously().await()
        return result.user?.uid ?: error("No se pudo iniciar sesión anónima en Firebase.")
    }

    fun generateRoomCode(): String {
        val number = Random.nextInt(1000, 10000)
        return "CLUE-$number"
    }

    /**
     * Crea una sala privada en Firebase con código corto de invitación.
     */
    suspend fun createRoom(
        hostName: String,
        suspectId: String,
        suggestionRule: SuggestionRule,
        turnTimerSeconds: Int,
        fillWithBots: Boolean
    ): Result<String> = runCatching {
        check(isFirebaseConfigured()) { "Falta conectar google-services.json (ver CONFIGURAR_FIREBASE.md)." }
        val uid = ensureSignedInUid()
        val code = generateRoomCode()
        val roomRef = FirebaseDatabase.getInstance().reference.child("rooms").child(code)

        val payload = mapOf(
            "code" to code,
            "hostUid" to uid,
            "status" to "LOBBY",
            "suggestionRule" to suggestionRule.name,
            "turnTimerSeconds" to turnTimerSeconds,
            "fillWithBots" to fillWithBots,
            "createdAt" to System.currentTimeMillis(),
            "members" to mapOf(
                uid to mapOf(
                    "uid" to uid,
                    "name" to hostName.ifBlank { "Anfitrión" },
                    "suspectId" to suspectId,
                    "isHost" to true
                )
            )
        )
        roomRef.setValue(payload).await()
        saveLastRoomCode(code)
        code
    }

    /**
     * Une al usuario actual a una sala existente usando su código/clave.
     */
    suspend fun joinRoom(
        rawCode: String,
        playerName: String,
        preferredSuspectId: String
    ): Result<String> = runCatching {
        check(isFirebaseConfigured()) { "Falta conectar google-services.json (ver CONFIGURAR_FIREBASE.md)." }
        val code = rawCode.trim().uppercase()
        require(code.isNotBlank()) { "Escribe una clave de sala válida." }

        val uid = ensureSignedInUid()
        val roomRef = FirebaseDatabase.getInstance().reference.child("rooms").child(code)
        val snap = roomRef.get().await()
        check(snap.exists()) { "No existe ninguna sala con la clave $code." }

        val takenSuspects = snap.child("members").children
            .mapNotNull { it.child("suspectId").getValue(String::class.java) }
            .toSet()

        // Si el jugador ya estaba en la sala (reconexión), conservamos su personaje
        val existingMember = snap.child("members").child(uid)
        if (!existingMember.exists()) {
            check(snap.child("members").childrenCount < 6) { "La sala ya está llena (máximo 6 jugadores)." }
            val chosenSuspect = if (preferredSuspectId !in takenSuspects) {
                preferredSuspectId
            } else {
                ClueCatalog.suspects.firstOrNull { it.id !in takenSuspects }?.id ?: preferredSuspectId
            }
            val memberData = mapOf(
                "uid" to uid,
                "name" to playerName.ifBlank { "Detective" },
                "suspectId" to chosenSuspect,
                "isHost" to false
            )
            roomRef.child("members").child(uid).setValue(memberData).await()
        }

        saveLastRoomCode(code)
        code
    }

    /**
     * Observa en tiempo real los cambios de la sala (jugadores en el lobby y estado de partida).
     */
    fun observeRoom(roomCode: String): Flow<OnlineRoomSnapshot?> = callbackFlow {
        if (!isFirebaseConfigured()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val roomRef = FirebaseDatabase.getInstance().reference.child("rooms").child(roomCode)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    trySend(null)
                    return
                }
                val members = snapshot.child("members").children.mapNotNull { child ->
                    val uid = child.child("uid").getValue(String::class.java) ?: return@mapNotNull null
                    val name = child.child("name").getValue(String::class.java) ?: "Detective"
                    val suspectId = child.child("suspectId").getValue(String::class.java) ?: "escarlata"
                    val isHost = child.child("isHost").getValue(Boolean::class.java) ?: false
                    OnlineLobbyMember(uid, name, suspectId, isHost)
                }.sortedByDescending { it.isHost }

                val ruleName = snapshot.child("suggestionRule").getValue(String::class.java)
                    ?: SuggestionRule.CLASSIC.name
                val rule = runCatching { SuggestionRule.valueOf(ruleName) }.getOrDefault(SuggestionRule.CLASSIC)

                trySend(
                    OnlineRoomSnapshot(
                        code = snapshot.child("code").getValue(String::class.java) ?: roomCode,
                        hostUid = snapshot.child("hostUid").getValue(String::class.java) ?: "",
                        status = snapshot.child("status").getValue(String::class.java) ?: "LOBBY",
                        suggestionRule = rule,
                        turnTimerSeconds = snapshot.child("turnTimerSeconds").getValue(Int::class.java) ?: 0,
                        fillWithBots = snapshot.child("fillWithBots").getValue(Boolean::class.java) ?: true,
                        members = members,
                        gameStateJson = snapshot.child("gameStateJson").getValue(String::class.java)
                    )
                )
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        roomRef.addValueEventListener(listener)
        awaitClose { roomRef.removeEventListener(listener) }
    }

    /**
     * Inicia la partida desde el anfitrión y publica el estado inicial sincronizado.
     */
    suspend fun startOnlineMatch(
        snapshot: OnlineRoomSnapshot,
        autoMarkNotes: Boolean
    ): Result<Unit> = runCatching {
        val totalPlayers = if (snapshot.fillWithBots) {
            maxOf(snapshot.members.size, 4).coerceAtMost(6)
        } else {
            snapshot.members.size.coerceIn(3, 6)
        }

        val hostSuspect = snapshot.members.firstOrNull()?.suspectId ?: "escarlata"
        val baseState = ClueEngine.createNewGame(
            mode = GameMode.ONLINE_FIREBASE,
            playerCount = totalPlayers,
            humanSuspectId = hostSuspect,
            localPlayerNames = snapshot.members.map { it.name },
            suggestionRule = snapshot.suggestionRule,
            difficulty = BotDifficulty.NORMAL,
            autoMarkNotes = autoMarkNotes
        )

        // Asignar los nombres y sospechosos reales de cada jugador online conectado
        val syncedPlayers = baseState.players.mapIndexed { idx, p ->
            val onlineMember = snapshot.members.getOrNull(idx)
            if (onlineMember != null) {
                p.copy(
                    name = onlineMember.name,
                    suspectId = onlineMember.suspectId,
                    isBot = false
                )
            } else {
                p.copy(isBot = true)
            }
        }

        val finalState = baseState.copy(
            players = syncedPlayers,
            turnTimerSeconds = snapshot.turnTimerSeconds
        )

        val roomRef = FirebaseDatabase.getInstance().reference.child("rooms").child(snapshot.code)
        roomRef.updateChildren(
            mapOf(
                "status" to "PLAYING",
                "gameStateJson" to GameSaveManager.serializeState(finalState)
            )
        ).await()
    }

    /**
     * Publica cada actualización de turno/movimiento en Firebase en tiempo real.
     */
    suspend fun pushGameState(roomCode: String, state: ClueGameState) {
        if (!isFirebaseConfigured()) return
        runCatching {
            FirebaseDatabase.getInstance().reference
                .child("rooms")
                .child(roomCode)
                .child("gameStateJson")
                .setValue(GameSaveManager.serializeState(state))
                .await()
        }
    }
}

