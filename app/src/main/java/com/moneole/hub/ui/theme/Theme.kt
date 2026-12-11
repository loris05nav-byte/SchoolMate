package com.moneole.hub.ui.theme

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.moneole.hub.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Palette {
    val Background = Color(0xFFF4F6FB)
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
    background = Color(0xFF0B0F1A),
    onBackground = Color(0xFFE5E7EB),
    surface = Color(0xFF141A29),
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

val Jakarta = FontFamily(
    Font(R.font.jakarta_regular, FontWeight.Normal),
    Font(R.font.jakarta_medium, FontWeight.Medium),
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

private fun t(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = Jakarta, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.sp,
)

private val AppTypography = Typography(
    displaySmall = t(34, 40, FontWeight.ExtraBold, -0.5),
    headlineMedium = t(28, 34, FontWeight.ExtraBold, -0.4),
    headlineSmall = t(24, 30, FontWeight.ExtraBold, -0.3),
    titleLarge = t(22, 28, FontWeight.Bold, -0.2),
    titleMedium = t(20, 26, FontWeight.Bold, -0.1),
    titleSmall = t(16, 22, FontWeight.Bold),
    bodyLarge = t(16, 24, FontWeight.Normal),
    bodyMedium = t(14, 20, FontWeight.Normal),
    bodySmall = t(12, 17, FontWeight.Normal),
    labelLarge = t(14, 20, FontWeight.SemiBold),
    labelMedium = t(12, 16, FontWeight.SemiBold),
    labelSmall = t(12, 16, FontWeight.Medium),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Dégradés de la marque : nuit -> bleu électrique -> violet. */
@Immutable
data class BrandColors(
    val hero: Brush,
    val accent: Brush,
    val glow1: Color,
    val glow2: Color,
    val isDark: Boolean,
)

val LocalBrand = staticCompositionLocalOf {
    BrandColors(
        hero = Brush.linearGradient(listOf(Color(0xFF1B2A4A), Color(0xFF2563EB))),
        accent = Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF7C3AED))),
        glow1 = Color(0xFF60A5FA), glow2 = Color(0xFFA78BFA), isDark = false,
    )
}

private val LightBrand = BrandColors(
    hero = Brush.linearGradient(listOf(Color(0xFF14213D), Color(0xFF1E40AF), Color(0xFF2563EB), Color(0xFF6D28D9))),
    accent = Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF7C3AED))),
    glow1 = Color(0xFF60A5FA),
    glow2 = Color(0xFFC084FC),
    isDark = false,
)

private val DarkBrand = BrandColors(
    hero = Brush.linearGradient(listOf(Color(0xFF0B1226), Color(0xFF1E3A8A), Color(0xFF4C1D95))),
    accent = Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF8B5CF6))),
    glow1 = Color(0xFF3B82F6),
    glow2 = Color(0xFF8B5CF6),
    isDark = true,
)

@Composable
fun MonEcoleTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBrand provides if (darkTheme) DarkBrand else LightBrand) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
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
