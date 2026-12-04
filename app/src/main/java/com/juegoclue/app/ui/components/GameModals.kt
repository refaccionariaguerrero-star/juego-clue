package com.juegoclue.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.juegoclue.app.game.ClueEngine
import com.juegoclue.app.game.ClueGameState
import com.juegoclue.app.game.PendingRefutation
import com.juegoclue.app.game.SuggestionEntry
import com.juegoclue.app.game.SuggestionRule
import com.juegoclue.app.model.ClueCatalog
import com.juegoclue.app.ui.theme.LocalClueColors
import kotlinx.coroutines.delay

/**
 * Renderiza una carta visual de Clue (Sospechoso con retrato, Arma con foto o Habitación).
 */
@Composable
fun ClueVisualCard(
    cardId: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val clueColors = LocalClueColors.current
    val suspect = ClueCatalog.suspects.firstOrNull { it.id == cardId }
    val weapon = ClueCatalog.weapons.firstOrNull { it.id == cardId }
    val room = ClueCatalog.rooms.firstOrNull { it.id == cardId }

    val borderColor = suspect?.color ?: clueColors.cardBorder

    OutlinedCard(
        modifier = modifier,
        shape = RoundedCornerShape(clueColors.cardCornerRadius),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, borderColor)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                suspect != null -> {
                    Image(
                        painter = painterResource(id = suspect.portraitRes),
                        contentDescription = suspect.fullName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.82f)
                    )
                }
                weapon != null && weapon.imageRes != null -> {
                    Image(
                        painter = painterResource(id = weapon.imageRes),
                        contentDescription = weapon.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.82f)
                    )
                }
                weapon != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.82f)
                            .background(clueColors.surfaceSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = weapon.name,
                            tint = clueColors.accentGold,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                room != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.82f)
                            .background(clueColors.surfaceSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MeetingRoom,
                            contentDescription = room.name,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = ClueEngine.cardDisplayName(cardId),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Diálogo para hacer una Sugerencia (Clásica o Libre) o una Acusación Final.
 */
@Composable
fun SuggestionOrAccusationDialog(
    isAccusation: Boolean,
    suggestionRule: SuggestionRule,
    currentRoomId: String?,
    onDismiss: () -> Unit,
    onConfirm: (suspectId: String, weaponId: String, roomId: String) -> Unit
) {
    val clueColors = LocalClueColors.current
    var selectedSuspect by remember { mutableStateOf(ClueCatalog.suspects.first().id) }
    var selectedWeapon by remember { mutableStateOf(ClueCatalog.weapons.first().id) }
    var selectedRoom by remember {
        mutableStateOf(currentRoomId ?: ClueCatalog.rooms.first().id)
    }

    val roomLocked = !isAccusation && suggestionRule == SuggestionRule.CLASSIC && currentRoomId != null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(clueColors.cardCornerRadius + 4.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, clueColors.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isAccusation) "Acusación Final" else "Hacer Sugerencia",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                if (isAccusation) {
                    Text(
                        text = "Atención: si fallas la acusación quedarás eliminado de moverte, aunque seguirás mostrando cartas.",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFEF4444)
                    )
                }

                // 1. Selector de Sospechoso (con retratos fotorrealistas)
                Text(
                    text = "1. Sospechoso",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClueCatalog.suspects.forEach { suspect ->
                        val active = selectedSuspect == suspect.id
                        OutlinedCard(
                            onClick = { selectedSuspect = suspect.id },
                            shape = RoundedCornerShape(clueColors.cardCornerRadius),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = if (active) suspect.color.copy(alpha = 0.25f) else clueColors.surfaceSoft
                            ),
                            border = BorderStroke(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) suspect.color else clueColors.cardBorder
                            ),
                            modifier = Modifier.width(84.dp)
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
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, suspect.color, CircleShape)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = suspect.shortName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 2. Selector de Arma (con fotos realistas)
                Text(
                    text = "2. Arma",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClueCatalog.weapons.forEach { weapon ->
                        val active = selectedWeapon == weapon.id
                        OutlinedCard(
                            onClick = { selectedWeapon = weapon.id },
                            shape = RoundedCornerShape(clueColors.cardCornerRadius),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else clueColors.surfaceSoft
                            ),
                            border = BorderStroke(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) MaterialTheme.colorScheme.primary else clueColors.cardBorder
                            ),
                            modifier = Modifier.width(92.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (weapon.imageRes != null) {
                                    Image(
                                        painter = painterResource(id = weapon.imageRes),
                                        contentDescription = weapon.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Build,
                                            contentDescription = weapon.name,
                                            tint = clueColors.accentGold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = weapon.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 3. Selector de Habitación / Lugar (Fijo en Clásica, Libre en Modo Libre o Acusación)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "3. Habitación / Lugar",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (roomLocked) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (roomLocked) {
                    Surface(
                        shape = RoundedCornerShape(clueColors.cardCornerRadius),
                        color = clueColors.surfaceSoft,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${ClueEngine.cardDisplayName(selectedRoom)} (tu habitación actual · Modo Clásico)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    ClueCatalog.rooms.chunked(3).forEach { rowRooms ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowRooms.forEach { room ->
                                val active = selectedRoom == room.id
                                OutlinedCard(
                                    onClick = { selectedRoom = room.id },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.outlinedCardColors(
                                        containerColor = if (active) MaterialTheme.colorScheme.primary else clueColors.surfaceSoft,
                                        contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    ),
                                    border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else clueColors.cardBorder)
                                ) {
                                    Text(
                                        text = room.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Botones de acción
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(clueColors.cardCornerRadius)
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = { onConfirm(selectedSuspect, selectedWeapon, selectedRoom) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(clueColors.cardCornerRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAccusation) Color(0xFFB91C1C) else MaterialTheme.colorScheme.primary,
                            contentColor = if (isAccusation) Color.White else MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(if (isAccusation) "Acusar" else "Sugerir")
                    }
                }
            }
        }
    }
}

/**
 * Diálogo privado cuando un jugador humano debe elegir qué carta mostrar para refutar.
 */
@Composable
fun ChooseRefutationDialog(
    state: ClueGameState,
    pending: PendingRefutation,
    onChooseCard: (String) -> Unit
) {
    val clueColors = LocalClueColors.current
    val suggester = state.players[pending.suggesterIndex]
    val refuter = state.players[pending.refuterIndex]

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(clueColors.cardCornerRadius + 4.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, clueColors.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Refutación privada · ${refuter.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${suggester.name} sugirió: ${ClueEngine.cardDisplayName(pending.suspectId)}, ${ClueEngine.cardDisplayName(pending.weaponId)} en ${ClueEngine.cardDisplayName(pending.roomId)}.\n\nElige 1 carta para mostrarle en secreto:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pending.matchingCardIds.forEach { cardId ->
                        Box(modifier = Modifier.weight(1f)) {
                            ClueVisualCard(
                                cardId = cardId,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pending.matchingCardIds.forEach { cardId ->
                        Button(
                            onClick = { onChooseCard(cardId) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(clueColors.cardCornerRadius)
                        ) {
                            Text("Mostrar ${ClueEngine.cardDisplayName(cardId)}")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Diálogo de resultado de refutación (solo muestra la carta revelada al jugador que sugirió).
 */
@Composable
fun RefutationResultDialog(
    entry: SuggestionEntry,
    canSeeRevealedCard: Boolean,
    onContinue: () -> Unit
) {
    val clueColors = LocalClueColors.current
    Dialog(onDismissRequest = onContinue) {
        Surface(
            shape = RoundedCornerShape(clueColors.cardCornerRadius + 4.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, clueColors.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (entry.refuterName == null) "¡Sin refutación!" else "Pista revelada",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                if (entry.refuterName == null) {
                    Text(
                        text = "Ningún detective pudo refutar la sugerencia de ${entry.suggesterName}.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                } else if (canSeeRevealedCard && entry.revealedCardId != null) {
                    Text(
                        text = "${entry.refuterName} te mostró esta carta en secreto:",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    ClueVisualCard(
                        cardId = entry.revealedCardId,
                        subtitle = "Marcada en libreta",
                        modifier = Modifier.width(150.dp)
                    )
                } else {
                    Text(
                        text = "${entry.refuterName} mostró una carta en secreto a ${entry.suggesterName}.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }

                Button(
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(clueColors.cardCornerRadius)
                ) {
                    Text("Continuar")
                }
            }
        }
    }
}

/**
 * Revelación animada del Sobre Confidencial al terminar la partida.
 */
@Composable
fun SecretEnvelopeRevealDialog(
    state: ClueGameState,
    onPlayAgain: () -> Unit,
    onExitToMenu: () -> Unit
) {
    val clueColors = LocalClueColors.current
    var revealedStep by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        delay(300); revealedStep = 1
        delay(550); revealedStep = 2
        delay(550); revealedStep = 3
    }

    val winner = state.winnerIndex?.let { state.players.getOrNull(it) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(clueColors.cardCornerRadius + 6.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, clueColors.accentGold)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "SOBRE CONFIDENCIAL",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = if (winner != null) {
                        "¡${winner.name} resolvió el crimen!"
                    } else {
                        "El misterio quedó sin resolver"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = revealedStep >= 1,
                            enter = fadeIn(tween(400)) + scaleIn(tween(400), initialScale = 0.85f)
                        ) {
                            ClueVisualCard(
                                cardId = state.secretEnvelope.suspectId,
                                subtitle = "Culpable",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = revealedStep >= 2,
                            enter = fadeIn(tween(400)) + scaleIn(tween(400), initialScale = 0.85f)
                        ) {
                            ClueVisualCard(
                                cardId = state.secretEnvelope.weaponId,
                                subtitle = "Arma",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = revealedStep >= 3,
                            enter = fadeIn(tween(400)) + scaleIn(tween(400), initialScale = 0.85f)
                        ) {
                            ClueVisualCard(
                                cardId = state.secretEnvelope.roomId,
                                subtitle = "Lugar",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExitToMenu,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(clueColors.cardCornerRadius)
                    ) {
                        Text("Menú")
                    }
                    Button(
                        onClick = onPlayAgain,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(clueColors.cardCornerRadius)
                    ) {
                        Text("Nueva partida")
                    }
                }
            }
        }
    }
}

