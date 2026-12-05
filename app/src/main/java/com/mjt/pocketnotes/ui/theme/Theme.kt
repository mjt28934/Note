package com.mjt.pocketnotes.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One set of neutral surfaces for both themes so screens never hard-code colours.
 * Accent colours come from the user's preference and are applied on top.
 */
data class AppColors(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceSunken: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val outline: Color,
    val outlineStrong: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val danger: Color,
    val success: Color,
    val isDark: Boolean,
) {
    /** A restrained tint used for note swatches; never a full card rainbow. */
    val noteTints: List<Color>
        get() = if (isDark) {
            listOf(
                Color(0xFF232230), Color(0xFF252128), Color(0xFF1F2723), Color(0xFF232630), Color(0xFF2A2520),
            )
        } else {
            listOf(
                Color(0xFFFFFFFF), Color(0xFFFCF9F3), Color(0xFFF6FAF7), Color(0xFFF7F8FC), Color(0xFFFDF8F4),
            )
        }
}

val LocalAppColors = staticCompositionLocalOf {
    darkColors(Color(0xFF8B7BF7))
}

fun darkColors(accent: Color) = AppColors(
    background = Color(0xFF0E0F13),
    surface = Color(0xFF16171D),
    surfaceRaised = Color(0xFF1E1F27),
    surfaceSunken = Color(0xFF0A0B0E),
    textPrimary = Color(0xFFEDEEF2),
    textSecondary = Color(0xFF9A9CAD),
    textTertiary = Color(0xFF6C6E80),
    outline = Color(0xFF262832),
    outlineStrong = Color(0xFF343744),
    accent = accent,
    onAccent = Color(0xFF12121A),
    accentSoft = accent.copy(alpha = 0.14f),
    danger = Color(0xFFE4736A),
    success = Color(0xFF6FC39B),
    isDark = true,
)

fun lightColors(accent: Color) = AppColors(
    background = Color(0xFFF7F5F1),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFFDFCFA),
    surfaceSunken = Color(0xFFEFECE6),
    textPrimary = Color(0xFF1B1C21),
    textSecondary = Color(0xFF6A6C78),
    textTertiary = Color(0xFF9597A1),
    outline = Color(0xFFE5E1D9),
    outlineStrong = Color(0xFFD3CEC4),
    accent = accent,
    onAccent = Color.White,
    accentSoft = accent.copy(alpha = 0.10f),
    danger = Color(0xFFB4423A),
    success = Color(0xFF2F7D5B),
    isDark = false,
)

object Radii {
    val xs = RoundedCornerShape(6.dp)
    val sm = RoundedCornerShape(10.dp)
    val md = RoundedCornerShape(14.dp)
    val lg = RoundedCornerShape(20.dp)
    val pill = RoundedCornerShape(100.dp)
}

object Motion {
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Standard = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    fun <T> enter(reduce: Boolean) = tween<T>(if (reduce) 1 else 260, easing = Emphasized)
    val screen: (Boolean) -> androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset> = { reduce ->
        tween(if (reduce) 1 else 320, easing = Emphasized)
    }
}

private fun typography(): Typography {
    val base = Typography()
    return base.copy(
        displaySmall = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.6).sp),
        headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
        headlineSmall = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleLarge = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    )
}

@Composable
fun PocketNotesTheme(
    dark: Boolean,
    accent: Color,
    content: @Composable () -> Unit,
) {
    val colors = if (dark) darkColors(accent) else lightColors(accent)
    val scheme = if (dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = colors.onAccent,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceRaised,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.outlineStrong,
            error = colors.danger,
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = colors.onAccent,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceRaised,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.outlineStrong,
            error = colors.danger,
        )
    }
    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = typography(), content = content)
    }
}
