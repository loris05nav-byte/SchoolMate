package com.moneole.hub.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Palette {
    val Background = Color(0xFFF6F7F9)
    val Surface = Color(0xFFFFFFFF)
    val Primary = Color(0xFF1B2A4A)
    val Accent = Color(0xFF2563EB)
    val Success = Color(0xFF16A34A)
    val Warning = Color(0xFFEA580C)
    val Error = Color(0xFFDC2626)
    val TextPrimary = Color(0xFF111827)
    val TextSecondary = Color(0xFF6B7280)
    val Divider = Color(0xFFE5E7EB)
}

/** Couleurs sémantiques hors Material (succès, alerte…). */
@Immutable
data class StatusColors(val success: Color, val warning: Color, val error: Color, val accent: Color)

val LocalStatusColors = staticCompositionLocalOf {
    StatusColors(Palette.Success, Palette.Warning, Palette.Error, Palette.Accent)
}

private val LightColors = lightColorScheme(
    primary = Palette.Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3E8F2),
    onPrimaryContainer = Palette.Primary,
    secondary = Palette.Accent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE7FD),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = Palette.Success,
    background = Palette.Background,
    onBackground = Palette.TextPrimary,
    surface = Palette.Surface,
    onSurface = Palette.TextPrimary,
    surfaceVariant = Color(0xFFF0F2F5),
    onSurfaceVariant = Palette.TextSecondary,
    surfaceContainer = Palette.Surface,
    surfaceContainerLow = Palette.Surface,
    surfaceContainerHigh = Color(0xFFF0F2F5),
    outline = Color(0xFFD1D5DB),
    outlineVariant = Palette.Divider,
    error = Palette.Error,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAFC4F0),
    onPrimary = Color(0xFF0F1A30),
    primaryContainer = Color(0xFF26375C),
    onPrimaryContainer = Color(0xFFDCE6FA),
    secondary = Color(0xFF6EA0FF),
    onSecondary = Color(0xFF0B1F4A),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDCE7FD),
    tertiary = Color(0xFF4ADE80),
    background = Color(0xFF0F1420),
    onBackground = Color(0xFFE5E7EB),
    surface = Color(0xFF171D2B),
    onSurface = Color(0xFFE5E7EB),
    surfaceVariant = Color(0xFF232A3B),
    onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainer = Color(0xFF171D2B),
    surfaceContainerLow = Color(0xFF171D2B),
    surfaceContainerHigh = Color(0xFF232A3B),
    outline = Color(0xFF374151),
    outlineVariant = Color(0xFF2A3142),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun MonEcoleTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

/** Pastille de couleur fixe par matière (même matière = même couleur, toujours). */
private val SubjectPalette = listOf(
    Color(0xFF2563EB), Color(0xFF16A34A), Color(0xFFEA580C), Color(0xFF9333EA),
    Color(0xFFDB2777), Color(0xFF0891B2), Color(0xFFCA8A04), Color(0xFF4F46E5),
    Color(0xFF059669), Color(0xFFDC2626), Color(0xFF7C3AED), Color(0xFF0D9488),
    Color(0xFFB45309), Color(0xFF475569),
)

fun subjectColor(key: String): Color {
    if (key.isBlank()) return SubjectPalette.last()
    val h = key.trim().uppercase().fold(7) { acc, c -> acc * 31 + c.code }
    return SubjectPalette[Math.floorMod(h, SubjectPalette.size)]
}
