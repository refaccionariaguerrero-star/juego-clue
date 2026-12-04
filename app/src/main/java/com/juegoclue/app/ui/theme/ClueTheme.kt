package com.juegoclue.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.juegoclue.app.data.AppThemeMode
import com.juegoclue.app.data.AppThemeStyle

/**
 * Tokens extendidos propios de Juego Clue para alternar con fidelidad
 * entre Clásico Mansión y Moderno Limpio (en Oscuro y Claro).
 */
@Immutable
data class ClueExtendedColors(
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val cardBorder: Color,
    val surfaceSoft: Color,
    val accentGold: Color,
    val cardCornerRadius: Dp,
    val isClassic: Boolean,
    val isDark: Boolean
)

val LocalClueColors = staticCompositionLocalOf {
    ClueExtendedColors(
        backgroundTop = Color(0xFF241414),
        backgroundBottom = Color(0xFF140C0B),
        cardBorder = Color(0x59D4AF37),
        surfaceSoft = Color(0xFF31201C),
        accentGold = Color(0xFFD4AF37),
        cardCornerRadius = 12.dp,
        isClassic = true,
        isDark = true
    )
}

// --- 1. Clásico Mansión (Oscuro) ---
private val ClassicDarkScheme = darkColorScheme(
    primary = Color(0xFFD4AF37),
    onPrimary = Color(0xFF1A100C),
    secondary = Color(0xFF7F1D2B),
    onSecondary = Color(0xFFFDF3E1),
    background = Color(0xFF160F0E),
    onBackground = Color(0xFFF6ECD9),
    surface = Color(0xFF261916),
    onSurface = Color(0xFFF6ECD9),
    surfaceVariant = Color(0xFF31201C),
    onSurfaceVariant = Color(0xFFC7B69B),
    outline = Color(0x66D4AF37)
)

// --- 2. Clásico Mansión (Claro) ---
private val ClassicLightScheme = lightColorScheme(
    primary = Color(0xFF7F1D2B),
    onPrimary = Color(0xFFFFF9EE),
    secondary = Color(0xFFB88A2E),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF5EDE0),
    onBackground = Color(0xFF2A1B14),
    surface = Color(0xFFFFFBF3),
    onSurface = Color(0xFF2A1B14),
    surfaceVariant = Color(0xFFF2E6D2),
    onSurfaceVariant = Color(0xFF6E5644),
    outline = Color(0x528B6220)
)

// --- 3. Moderno Limpio (Oscuro) ---
private val ModernDarkScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF082F49),
    secondary = Color(0xFF6366F1),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF172136),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E2B45),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0x3394A3B8)
)

// --- 4. Moderno Limpio (Claro) ---
private val ModernLightScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF0EA5E9),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF1F5F9),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0x260F172A)
)

private fun buildTypography(isClassic: Boolean): Typography {
    val titleFamily = if (isClassic) FontFamily.Serif else FontFamily.SansSerif
    return Typography(
        displaySmall = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 34.sp,
            letterSpacing = if (isClassic) 5.sp else 2.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp
        ),
        titleMedium = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 14.sp
        ),
        labelMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp
        )
    )
}

private fun buildShapes(isClassic: Boolean): Shapes {
    val radius = if (isClassic) 10.dp else 18.dp
    return Shapes(
        small = RoundedCornerShape(radius / 2),
        medium = RoundedCornerShape(radius),
        large = RoundedCornerShape(radius + 4.dp)
    )
}

/**
 * Tema raíz de Juego Clue con soporte en vivo para las 4 combinaciones visuales.
 */
@Composable
fun ClueTheme(
    themeStyle: AppThemeStyle,
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val isClassic = themeStyle == AppThemeStyle.CLASSIC_MANSION
    val isDark = themeMode == AppThemeMode.DARK

    val colorScheme = when {
        isClassic && isDark -> ClassicDarkScheme
        isClassic && !isDark -> ClassicLightScheme
        !isClassic && isDark -> ModernDarkScheme
        else -> ModernLightScheme
    }

    val extended = when {
        isClassic && isDark -> ClueExtendedColors(
            backgroundTop = Color(0xFF241414),
            backgroundBottom = Color(0xFF140C0B),
            cardBorder = Color(0x59D4AF37),
            surfaceSoft = Color(0xFF31201C),
            accentGold = Color(0xFFD4AF37),
            cardCornerRadius = 12.dp,
            isClassic = true,
            isDark = true
        )
        isClassic && !isDark -> ClueExtendedColors(
            backgroundTop = Color(0xFFFBF5EA),
            backgroundBottom = Color(0xFFEFE3CE),
            cardBorder = Color(0x528B6220),
            surfaceSoft = Color(0xFFF2E6D2),
            accentGold = Color(0xFFB88A2E),
            cardCornerRadius = 12.dp,
            isClassic = true,
            isDark = false
        )
        !isClassic && isDark -> ClueExtendedColors(
            backgroundTop = Color(0xFF0F172A),
            backgroundBottom = Color(0xFF090E1A),
            cardBorder = Color(0x3394A3B8),
            surfaceSoft = Color(0xFF1E2B45),
            accentGold = Color(0xFF38BDF8),
            cardCornerRadius = 18.dp,
            isClassic = false,
            isDark = true
        )
        else -> ClueExtendedColors(
            backgroundTop = Color(0xFFF8FAFC),
            backgroundBottom = Color(0xFFE2E8F0),
            cardBorder = Color(0x260F172A),
            surfaceSoft = Color(0xFFF1F5F9),
            accentGold = Color(0xFF4F46E5),
            cardCornerRadius = 18.dp,
            isClassic = false,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalClueColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildTypography(isClassic),
            shapes = buildShapes(isClassic),
            content = content
        )
    }
}

