package com.juegoclue.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.juegoclue.app.game.BotDifficulty
import com.juegoclue.app.game.GameMode
import com.juegoclue.app.game.SuggestionRule
import com.juegoclue.app.model.ClueCatalog
import com.juegoclue.app.ui.theme.LocalClueColors

/**
 * Pantalla de configuración de partida para 1 Jugador vs Bots o Multijugador Local.
 * Incluye selección de sospechoso con retratos reales, número de jugadores (3..6),
 * regla de sugerencias (Clásica / Libre) y dificultad de bots.
 */
@Composable
fun MatchSetupScreen(
    initialMode: GameMode,
    onBack: () -> Unit,
    onStartGame: (
        mode: GameMode,
        playerCount: Int,
        suspectId: String,
        localNames: List<String>,
        suggestionRule: SuggestionRule,
        difficulty: BotDifficulty
    ) -> Unit
) {
    val clueColors = LocalClueColors.current

    var mode by remember { mutableStateOf(initialMode) }
    var selectedSuspectId by remember { mutableStateOf("escarlata") }
    var playerCount by remember { mutableIntStateOf(4) }
    var suggestionRule by remember { mutableStateOf(SuggestionRule.CLASSIC) }
    var difficulty by remember { mutableStateOf(BotDifficulty.NORMAL) }
    val localNames = remember {
        mutableStateListOf("Jugador 1", "Jugador 2", "Jugador 3", "Jugador 4", "Jugador 5", "Jugador 6")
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
                    text = if (mode == GameMode.SINGLE_PLAYER) "1 Jugador vs Bots" else "Multijugador Local",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (mode == GameMode.SINGLE_PLAYER) {
                        "Investiga contra detectives IA"
                    } else {
                        "Pasa el celular con pantalla privada"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Switch rápido 1 Jugador / Local
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SetupChip(
                text = "1 Jugador vs Bots",
                selected = mode == GameMode.SINGLE_PLAYER,
                onClick = { mode = GameMode.SINGLE_PLAYER },
                modifier = Modifier.weight(1f)
            )
            SetupChip(
                text = "Pasa el celular",
                selected = mode == GameMode.LOCAL_PASS_AND_PLAY,
                onClick = { mode = GameMode.LOCAL_PASS_AND_PLAY },
                modifier = Modifier.weight(1f)
            )
        }

        // Selección de sospechoso con retratos fotorrealistas
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(clueColors.cardCornerRadius),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, clueColors.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (mode == GameMode.SINGLE_PLAYER) "Elige tu personaje" else "Personaje del Jugador 1",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                ClueCatalog.suspects.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { suspect ->
                            val isSelected = selectedSuspectId == suspect.id
                            OutlinedCard(
                                onClick = { selectedSuspectId = suspect.id },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = if (isSelected) {
                                        suspect.color.copy(alpha = 0.22f)
                                    } else {
                                        clueColors.surfaceSoft
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) suspect.color else clueColors.cardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = suspect.portraitRes),
                                        contentDescription = suspect.fullName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, suspect.color, CircleShape)
                                    )
                                    Column {
                                        Text(
                                            text = suspect.shortName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (suspect.startsFirst) "Inicia primero" else "Sospechoso",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Número de jugadores (3..6)
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(clueColors.cardCornerRadius),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, clueColors.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Total de jugadores",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$playerCount detectives",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(3, 4, 5, 6).forEach { count ->
                        SetupChip(
                            text = "$count",
                            selected = playerCount == count,
                            onClick = { playerCount = count },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (playerCount == 4 || playerCount == 5) {
                    val leftovers = 18 % playerCount
                    Text(
                        text = "Regla oficial: con $playerCount jugadores sobran $leftovers cartas que se muestran boca arriba para todos.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Regla de Sugerencias (Clásica vs Libre)
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(clueColors.cardCornerRadius),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, clueColors.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Regla de Sugerencias",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SetupChip(
                        text = "Clásica (Oficial)",
                        selected = suggestionRule == SuggestionRule.CLASSIC,
                        onClick = { suggestionRule = SuggestionRule.CLASSIC },
                        modifier = Modifier.weight(1f)
                    )
                    SetupChip(
                        text = "Libre (Cualquier sala)",
                        selected = suggestionRule == SuggestionRule.FREE,
                        onClick = { suggestionRule = SuggestionRule.FREE },
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = if (suggestionRule == SuggestionRule.CLASSIC) {
                        "Al sugerir, la habitación es automáticamente la sala donde entraste."
                    } else {
                        "Al sugerir, puedes elegir libremente cualquiera de las 9 habitaciones."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Dificultad Bots (1 Jugador) o Nombres (Modo Local)
        if (mode == GameMode.SINGLE_PLAYER) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, clueColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Inteligencia de los Bots",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SetupChip(
                            text = "Fácil",
                            selected = difficulty == BotDifficulty.EASY,
                            onClick = { difficulty = BotDifficulty.EASY },
                            modifier = Modifier.weight(1f)
                        )
                        SetupChip(
                            text = "Normal",
                            selected = difficulty == BotDifficulty.NORMAL,
                            onClick = { difficulty = BotDifficulty.NORMAL },
                            modifier = Modifier.weight(1f)
                        )
                        SetupChip(
                            text = "Difícil",
                            selected = difficulty == BotDifficulty.HARD,
                            onClick = { difficulty = BotDifficulty.HARD },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, clueColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Nombres de los jugadores",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    for (i in 0 until playerCount) {
                        OutlinedTextField(
                            value = localNames[i],
                            onValueChange = { localNames[i] = it },
                            label = { Text("Detective ${i + 1}") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Botón Iniciar Partida
        Button(
            onClick = {
                onStartGame(
                    mode,
                    playerCount,
                    selectedSuspectId,
                    localNames.take(playerCount),
                    suggestionRule,
                    difficulty
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(clueColors.cardCornerRadius),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Casino,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "Comenzar Investigación",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SetupChip(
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
        border = BorderStroke(
            width = if (selected) 0.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else clueColors.cardBorder
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(vertical = 10.dp, horizontal = 8.dp)
                .align(Alignment.CenterHorizontally)
        )
    }
}

