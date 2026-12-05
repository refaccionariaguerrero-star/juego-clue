package com.juegoclue.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.juegoclue.app.BuildConfig
import com.juegoclue.app.data.AppThemeMode
import com.juegoclue.app.data.AppThemeStyle
import com.juegoclue.app.data.UserPreferences
import com.juegoclue.app.ui.theme.LocalClueColors

/**
 * Pantalla de Ajustes y Apariencia con cambio en vivo de las 4 combinaciones
 * (Clásico Mansión / Moderno Limpio × Modo Oscuro / Modo Claro).
 */
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onStyleChange: (AppThemeStyle) -> Unit,
    onModeChange: (AppThemeMode) -> Unit,
    onAutoMarkChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onMusicChange: (Boolean) -> Unit,
    onSmartCameraChange: (Boolean) -> Unit
) {
    val clueColors = LocalClueColors.current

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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Encabezado con botón regresar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedCard(
                onClick = onBack,
                shape = RoundedCornerShape(clueColors.cardCornerRadius),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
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
                    text = "Ajustes y Apariencia",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Los cambios se aplican y guardan al instante",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Selector de Estilo Visual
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
                    text = "Estilo Visual",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SelectableOptionCard(
                        title = "Clásico Mansión",
                        subtitle = "Madera, dorado y misterio",
                        icon = Icons.Rounded.AccountBalance,
                        selected = preferences.themeStyle == AppThemeStyle.CLASSIC_MANSION,
                        onClick = { onStyleChange(AppThemeStyle.CLASSIC_MANSION) },
                        modifier = Modifier.weight(1f)
                    )
                    SelectableOptionCard(
                        title = "Moderno Limpio",
                        subtitle = "Colores vivos y minimalista",
                        icon = Icons.Rounded.AutoAwesome,
                        selected = preferences.themeStyle == AppThemeStyle.MODERN_CLEAN,
                        onClick = { onStyleChange(AppThemeStyle.MODERN_CLEAN) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Selector de Modo Oscuro / Claro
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
                    text = "Apariencia",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SelectableOptionCard(
                        title = "Modo Oscuro",
                        subtitle = "Ideal para jugar de noche",
                        icon = Icons.Rounded.DarkMode,
                        selected = preferences.themeMode == AppThemeMode.DARK,
                        onClick = { onModeChange(AppThemeMode.DARK) },
                        modifier = Modifier.weight(1f)
                    )
                    SelectableOptionCard(
                        title = "Modo Claro",
                        subtitle = "Luminoso y legible",
                        icon = Icons.Rounded.LightMode,
                        selected = preferences.themeMode == AppThemeMode.LIGHT,
                        onClick = { onModeChange(AppThemeMode.LIGHT) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Preferencias de Partida
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(clueColors.cardCornerRadius),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, clueColors.cardBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Opciones de Partida",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                ToggleSettingRow(
                    title = "Auto-marcar libreta",
                    subtitle = "Tacha automáticamente tus cartas y las que te muestran",
                    checked = preferences.autoMarkNotes,
                    onCheckedChange = onAutoMarkChange
                )
                HorizontalDivider(color = clueColors.cardBorder)
                ToggleSettingRow(
                    title = "Efectos de sonido",
                    subtitle = "Dados, pasos, puertas, cartas y revelaciones",
                    checked = preferences.soundEnabled,
                    onCheckedChange = onSoundChange
                )
                HorizontalDivider(color = clueColors.cardBorder)
                ToggleSettingRow(
                    title = "Música ambiental",
                    subtitle = "Melodía de misterio suave durante la partida",
                    checked = preferences.musicEnabled,
                    onCheckedChange = onMusicChange
                )
                HorizontalDivider(color = clueColors.cardBorder)
                ToggleSettingRow(
                    title = "Cámara inteligente",
                    subtitle = "Enfoca suavemente cada jugada en el tablero",
                    checked = preferences.smartCamera,
                    onCheckedChange = onSmartCameraChange
                )
            }
        }

        // Información de versión
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(clueColors.cardCornerRadius),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, clueColors.cardBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Versión instalada: v${BuildConfig.VERSION_NAME} (código ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Descarga directa: JuegoClue.apk en GitHub Releases",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SelectableOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clueColors = LocalClueColors.current
    val container = if (selected) MaterialTheme.colorScheme.primary else clueColors.surfaceSoft
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(clueColors.cardCornerRadius),
        colors = CardDefaults.outlinedCardColors(
            containerColor = container,
            contentColor = content
        ),
        border = BorderStroke(
            width = if (selected) 0.dp else 1.dp,
            color = if (selected) container else clueColors.cardBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = content.copy(alpha = 0.80f)
            )
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

