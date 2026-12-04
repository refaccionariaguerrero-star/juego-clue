package com.juegoclue.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.juegoclue.app.game.SuggestionRule
import com.juegoclue.app.model.ClueCatalog
import com.juegoclue.app.online.OnlineRoomRepository
import com.juegoclue.app.ui.theme.LocalClueColors
import kotlinx.coroutines.launch

/**
 * Pantalla de Multijugador Online por Salas con Clave (Firebase Realtime Database).
 * Soporta crear sala, unirse por clave, temporizador de turno, regla Clásica/Libre y reconexión.
 */
@Composable
fun OnlineLobbyScreen(
    repository: OnlineRoomRepository,
    autoMarkNotes: Boolean,
    onBack: () -> Unit,
    onEnterOnlineMatch: (roomCode: String, myUid: String) -> Unit
) {
    val clueColors = LocalClueColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isFirebaseReady = remember { repository.isFirebaseConfigured() }
    val savedRoomCode = remember { repository.getLastRoomCode() }

    var activeTab by remember { mutableStateOf("create") } // "create" | "join"
    var playerName by remember { mutableStateOf("Detective") }
    var selectedSuspectId by remember { mutableStateOf("escarlata") }
    var suggestionRule by remember { mutableStateOf(SuggestionRule.CLASSIC) }
    var turnTimerSeconds by remember { mutableIntStateOf(60) } // 0, 60, 90
    var fillWithBots by remember { mutableStateOf(true) }
    var joinCodeInput by remember { mutableStateOf("") }

    var activeRoomCode by remember { mutableStateOf<String?>(null) }
    var myUid by remember { mutableStateOf<String?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val roomSnapshot by remember(activeRoomCode) {
        if (activeRoomCode != null) repository.observeRoom(activeRoomCode!!)
        else kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)

    // Si el anfitrión inició la partida, todos los celulares conectados entran automáticamente al tablero
    LaunchedEffect(roomSnapshot?.status, activeRoomCode, myUid) {
        val snap = roomSnapshot
        val uid = myUid
        if (snap != null && snap.status == "PLAYING" && snap.gameStateJson != null && uid != null) {
            onEnterOnlineMatch(snap.code, uid)
        }
    }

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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Encabezado
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedCard(
                onClick = onBack,
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, clueColors.cardBorder)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Column {
                Text(
                    text = "Multijugador Online",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Salas privadas con clave vía Firebase",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Aviso si aún falta colocar app/google-services.json
        if (!isFirebaseReady) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(containerColor = Color(0x33F59E0B)),
                border = BorderStroke(1.dp, Color(0xFFF59E0B))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Falta activar Firebase en este dispositivo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Todo el código Online ya está listo. Solo coloca tu archivo google-services.json en app/ (sigue la guía CONFIGURAR_FIREBASE.md) y recompila el APK.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Banner de reconexión automática a última sala
        if (activeRoomCode == null && !savedRoomCode.isNullOrBlank() && isFirebaseReady) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reconectar a sala $savedRoomCode",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Vuelve a tu partida con tus cartas intactas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                isBusy = true
                                val res = repository.joinRoom(savedRoomCode, playerName, selectedSuspectId)
                                isBusy = false
                                res.onSuccess { code ->
                                    myUid = repository.ensureSignedInUid()
                                    activeRoomCode = code
                                }.onFailure { err ->
                                    feedbackMessage = err.message
                                }
                            }
                        }
                    ) {
                        Text("Entrar")
                    }
                }
            }
        }

        // Vista dentro de una sala creada/unida (Lobby en tiempo real)
        if (activeRoomCode != null) {
            val snap = roomSnapshot
            val code = activeRoomCode!!

            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, clueColors.accentGold)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "CLAVE DE INVITACIÓN",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = code,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        letterSpacing = 4.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Clave Clue", code))
                                feedbackMessage = "Clave $code copiada al portapapeles."
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copiar")
                        }
                        OutlinedButton(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "¡Únete a mi sala de Juego Clue! Clave: $code")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Compartir clave"))
                            }
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Compartir")
                        }
                    }
                }
            }

            // Lista de detectives conectados en tiempo real
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, clueColors.cardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Detectives en la sala (${snap?.members?.size ?: 1} / 6)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    snap?.members?.forEach { member ->
                        val suspect = ClueCatalog.suspects.firstOrNull { it.id == member.suspectId }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(clueColors.surfaceSoft)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (suspect != null) {
                                    Image(
                                        painter = painterResource(id = suspect.portraitRes),
                                        contentDescription = suspect.shortName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, suspect.color, CircleShape)
                                    )
                                }
                                Text(
                                    text = if (member.isHost) "${member.name} (Anfitrión)" else member.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = suspect?.shortName ?: member.suspectId,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            val isHost = snap != null && myUid == snap.hostUid
            if (isHost && snap != null) {
                Button(
                    onClick = {
                        scope.launch {
                            isBusy = true
                            val res = repository.startOnlineMatch(snap, autoMarkNotes)
                            isBusy = false
                            res.onFailure { feedbackMessage = it.message }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(clueColors.cardCornerRadius)
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Iniciar Partida Online", fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = "Esperando a que el anfitrión inicie la investigación...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedButton(
                onClick = {
                    repository.saveLastRoomCode(null)
                    activeRoomCode = null
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius)
            ) {
                Text("Salir de la sala")
            }
        } else {
            // Pestañas Crear Sala / Unirse con Clave
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OnlineChip(
                    text = "Crear Sala",
                    selected = activeTab == "create",
                    onClick = { activeTab = "create" },
                    modifier = Modifier.weight(1f)
                )
                OnlineChip(
                    text = "Unirse con Clave",
                    selected = activeTab == "join",
                    onClick = { activeTab = "join" },
                    modifier = Modifier.weight(1f)
                )
            }

            // Nombre y personaje del jugador
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, clueColors.cardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = playerName,
                        onValueChange = { playerName = it },
                        label = { Text("Tu nombre de detective") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Tu sospechoso",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClueCatalog.suspects.forEach { suspect ->
                            val selected = selectedSuspectId == suspect.id
                            OutlinedCard(
                                onClick = { selectedSuspectId = suspect.id },
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = if (selected) suspect.color.copy(alpha = 0.25f) else clueColors.surfaceSoft
                                ),
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) suspect.color else clueColors.cardBorder),
                                modifier = Modifier.width(78.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Image(
                                        painter = painterResource(id = suspect.portraitRes),
                                        contentDescription = suspect.shortName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, suspect.color, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = suspect.shortName,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeTab == "create") {
                // Opciones de sala (Regla Clásica/Libre + Temporizador + Bots)
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(clueColors.cardCornerRadius),
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, clueColors.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Regla de Sugerencias",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OnlineChip(
                                text = "Clásica",
                                selected = suggestionRule == SuggestionRule.CLASSIC,
                                onClick = { suggestionRule = SuggestionRule.CLASSIC },
                                modifier = Modifier.weight(1f)
                            )
                            OnlineChip(
                                text = "Libre",
                                selected = suggestionRule == SuggestionRule.FREE,
                                onClick = { suggestionRule = SuggestionRule.FREE },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = "Temporizador por turno",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0 to "Sin límite", 60 to "60 s", 90 to "90 s").forEach { (sec, lbl) ->
                                OnlineChip(
                                    text = lbl,
                                    selected = turnTimerSeconds == sec,
                                    onClick = { turnTimerSeconds = sec },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rellenar lugares vacíos con Bots",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(checked = fillWithBots, onCheckedChange = { fillWithBots = it })
                        }
                    }
                }

                Button(
                    onClick = {
                        scope.launch {
                            isBusy = true
                            feedbackMessage = null
                            val res = repository.createRoom(
                                hostName = playerName,
                                suspectId = selectedSuspectId,
                                suggestionRule = suggestionRule,
                                turnTimerSeconds = turnTimerSeconds,
                                fillWithBots = fillWithBots
                            )
                            isBusy = false
                            res.onSuccess { code ->
                                myUid = repository.ensureSignedInUid()
                                activeRoomCode = code
                            }.onFailure { err ->
                                feedbackMessage = err.message
                            }
                        }
                    },
                    enabled = !isBusy && isFirebaseReady,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(clueColors.cardCornerRadius)
                ) {
                    Text("Crear Sala con Clave", fontWeight = FontWeight.Bold)
                }
            } else {
                // Unirse con clave
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(clueColors.cardCornerRadius),
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, clueColors.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = { joinCodeInput = it.uppercase() },
                            label = { Text("Código de la sala (ej. CLUE-7492)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    feedbackMessage = null
                                    val res = repository.joinRoom(joinCodeInput, playerName, selectedSuspectId)
                                    isBusy = false
                                    res.onSuccess { code ->
                                        myUid = repository.ensureSignedInUid()
                                        activeRoomCode = code
                                    }.onFailure { err ->
                                        feedbackMessage = err.message
                                    }
                                }
                            },
                            enabled = !isBusy && isFirebaseReady && joinCodeInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(clueColors.cardCornerRadius)
                        ) {
                            Text("Entrar a la Sala", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (feedbackMessage != null) {
            Text(
                text = feedbackMessage!!,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun OnlineChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clueColors = LocalClueColors.current
    OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(clueColors.cardCornerRadius),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primary else clueColors.surfaceSoft,
            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(if (selected) 0.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else clueColors.cardBorder)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 6.dp)
        )
    }
}

