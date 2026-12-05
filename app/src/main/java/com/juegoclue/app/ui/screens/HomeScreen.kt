package com.juegoclue.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.juegoclue.app.BuildConfig
import com.juegoclue.app.data.AppThemeMode
import com.juegoclue.app.data.AppThemeStyle
import com.juegoclue.app.data.UserPreferences
import com.juegoclue.app.model.ClueCatalog
import com.juegoclue.app.ui.theme.LocalClueColors
import com.juegoclue.app.updater.AppUpdateChecker
import com.juegoclue.app.updater.UpdateCheckResult
import kotlinx.coroutines.launch
import java.io.File

/**
 * Pantalla principal de Juego Clue con acceso a los 3 modos de juego,
 * mini-estadísticas de detective, catálogo visual y ajustes de estilo/tema.
 */
@Composable
fun HomeScreen(
    preferences: UserPreferences,
    hasSavedGame: Boolean,
    onContinueSavedGame: () -> Unit,
    onOpenSinglePlayer: () -> Unit,
    onOpenLocalMultiplayer: () -> Unit,
    onOpenOnlineMultiplayer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCatalog: () -> Unit
) {
    val clueColors = LocalClueColors.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var availableUpdate by remember { mutableStateOf<UpdateCheckResult.UpdateAvailable?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var needsInstallPermission by remember { mutableStateOf(false) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    // Comprobación automática silenciosa al abrir la app
    LaunchedEffect(Unit) {
        val res = AppUpdateChecker.checkForUpdates()
        if (res is UpdateCheckResult.UpdateAvailable) {
            availableUpdate = res
        }
    }

    val checkUpdatesNow: () -> Unit = {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            when (val res = AppUpdateChecker.checkForUpdates()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    downloadedApkFile = null
                    needsInstallPermission = false
                    downloadError = null
                    availableUpdate = res
                }
                is UpdateCheckResult.UpToDate ->
                    snackbarHostState.showSnackbar("Ya tienes la versión más reciente (v${res.currentVersion}).")
                UpdateCheckResult.NotConfigured ->
                    snackbarHostState.showSnackbar("Vincula tu repositorio de GitHub en build.gradle.kts para activar actualizaciones automáticas.")
                is UpdateCheckResult.Error ->
                    snackbarHostState.showSnackbar(res.message)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(clueColors.backgroundTop, clueColors.backgroundBottom)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Barra superior: indicador de estilo actual y acceso directo a Ajustes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = clueColors.surfaceSoft,
                    border = BorderStroke(1.dp, clueColors.cardBorder)
                ) {
                    val styleText = if (preferences.themeStyle == AppThemeStyle.CLASSIC_MANSION) {
                        "Clásico"
                    } else {
                        "Moderno"
                    }
                    val modeText = if (preferences.themeMode == AppThemeMode.DARK) "Oscuro" else "Claro"
                    Text(
                        text = "$styleText · $modeText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                OutlinedCard(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(clueColors.cardCornerRadius),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, clueColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Ajustes",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Tarjeta Hero de CLUE con retratos fotorrealistas de los 6 sospechosos
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius + 4.dp),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.2.dp, clueColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(clueColors.surfaceSoft)
                            .border(1.5.dp, clueColors.accentGold, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (clueColors.isClassic) Icons.Rounded.Search else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "CLUE",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = if (clueColors.isClassic) {
                            "LA MANSIÓN DEL MISTERIO"
                        } else {
                            "JUEGO DE DEDUCCIÓN CLÁSICO"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 2.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Fila de retratos circulares de los 6 sospechosos reales
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ClueCatalog.suspects.forEach { suspect ->
                            Image(
                                painter = painterResource(id = suspect.portraitRes),
                                contentDescription = suspect.fullName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, suspect.color, CircleShape)
                            )
                        }
                    }
                }
            }

            // Botón Continuar partida (visible si existe una partida guardada)
            if (hasSavedGame) {
                ModeActionButton(
                    title = "Continuar Partida",
                    subtitle = "Retoma tu investigación donde la dejaste",
                    icon = Icons.Rounded.PlayArrow,
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    borderColor = clueColors.accentGold,
                    onClick = onContinueSavedGame
                )
            }

            // Botones principales de los 3 modos de juego
            ModeActionButton(
                title = "1 Jugador vs Bots",
                subtitle = "Juega solo contra detectives IA",
                icon = Icons.Rounded.Person,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                borderColor = Color.Transparent,
                onClick = onOpenSinglePlayer
            )

            ModeActionButton(
                title = "Multijugador Local",
                subtitle = "Pasa el celular con pantalla privada",
                icon = Icons.Rounded.PhoneAndroid,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                borderColor = clueColors.cardBorder,
                onClick = onOpenLocalMultiplayer
            )

            ModeActionButton(
                title = "Multijugador Online",
                subtitle = "Crea o únete a una sala con clave (Firebase)",
                icon = Icons.Rounded.Public,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                borderColor = Color.Transparent,
                onClick = onOpenOnlineMultiplayer
            )

            // Mini-estadísticas de detective (guardadas localmente)
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, clueColors.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MiniStatItem(value = "${preferences.gamesPlayed}", label = "Partidas")
                    MiniStatItem(value = "${preferences.gamesWon}", label = "Resueltos")
                    MiniStatItem(value = "${preferences.winStreak}", label = "Racha")
                }
            }

            // Accesos secundarios: Catálogo visual de 21 cartas + Actualización
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedCard(
                    onClick = onOpenCatalog,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(clueColors.cardCornerRadius),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, clueColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Cartas y Tablero",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                OutlinedCard(
                    onClick = checkUpdatesNow,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(clueColors.cardCornerRadius),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, clueColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Actualizar",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Pie con versión actual de la compilación
            Text(
                text = "Juego Clue · v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(12.dp)
        )

        val update = availableUpdate
        if (update != null) {
            AlertDialog(
                onDismissRequest = {
                    if (!isDownloadingUpdate) {
                        availableUpdate = null
                        downloadError = null
                        needsInstallPermission = false
                    }
                },
                title = { Text("Nueva actualización v${update.latestVersion}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(update.releaseNotes)
                        if (isDownloadingUpdate) {
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgress / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Descargando actualización... $downloadProgress%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (needsInstallPermission) {
                            Text(
                                text = "Activa 'Permitir desde esta fuente' para Juego Clue y regresa aquí para tocar 'Instalar ahora'.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (downloadError != null) {
                            Text(
                                text = "Error al descargar: $downloadError",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                confirmButton = {
                    val readyApk = downloadedApkFile
                    Button(
                        enabled = !isDownloadingUpdate,
                        onClick = {
                            if (readyApk != null && readyApk.exists()) {
                                if (AppUpdateChecker.canInstallPackages(context)) {
                                    needsInstallPermission = false
                                    AppUpdateChecker.installApk(context, readyApk)
                                } else {
                                    needsInstallPermission = true
                                    AppUpdateChecker.openUnknownSourcesSettings(context)
                                }
                            } else {
                                isDownloadingUpdate = true
                                downloadProgress = 0
                                downloadError = null
                                needsInstallPermission = false
                                scope.launch {
                                    val result = AppUpdateChecker.downloadApk(
                                        context = context,
                                        apkUrl = update.directApkUrl,
                                        onProgress = { pct -> downloadProgress = pct }
                                    )
                                    isDownloadingUpdate = false
                                    result.onSuccess { file ->
                                        downloadedApkFile = file
                                        if (AppUpdateChecker.canInstallPackages(context)) {
                                            AppUpdateChecker.installApk(context, file)
                                        } else {
                                            needsInstallPermission = true
                                            AppUpdateChecker.openUnknownSourcesSettings(context)
                                        }
                                    }.onFailure { ex ->
                                        downloadError = ex.message ?: "No se pudo descargar el APK."
                                    }
                                }
                            }
                        }
                    ) {
                        Text(
                            when {
                                isDownloadingUpdate -> "Descargando..."
                                readyApk != null && readyApk.exists() -> "Instalar ahora"
                                downloadError != null -> "Reintentar"
                                else -> "Actualizar ahora"
                            }
                        )
                    }
                },
                dismissButton = {
                    if (!isDownloadingUpdate) {
                        TextButton(
                            onClick = {
                                availableUpdate = null
                                downloadError = null
                                needsInstallPermission = false
                            }
                        ) {
                            Text("Más tarde")
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun ModeActionButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    val clueColors = LocalClueColors.current
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(clueColors.cardCornerRadius),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor.copy(alpha = 0.82f)
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun MiniStatItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

