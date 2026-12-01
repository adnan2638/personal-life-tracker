package com.adnan.personallifetracker.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── Locked Brand & Surface Tokens ─────────────────────────────────────────────

val LightBackground = Color(0xFFFAF8F4)
val DarkBackground = Color(0xFF121413)
val LightPrimary = Color(0xFF0E7C74)
val DarkPrimary = Color(0xFF6FD3C0)
val BrandSecondary = Color(0xFF1B2A6B)

// ── Semantic Status Tokens ────────────────────────────────────────────────────

val LightSuccess = Color(0xFF2E9E5B)
val LightWarning = Color(0xFFD98E00)
val LightError = Color(0xFFC0392B)

val DarkSuccess = Color(0xFF4CC47E)
val DarkWarning = Color(0xFFE8A93D)
val DarkError = Color(0xFFE06A5A)

// ── Light Color Scheme ────────────────────────────────────────────────────────

val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA7F3EA),
    onPrimaryContainer = Color(0xFF00201E),
    secondary = BrandSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE1FF),
    onSecondaryContainer = Color(0xFF08144B),
    tertiary = Color(0xFF5D5E72),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE2E0F9),
    onTertiaryContainer = Color(0xFF1A1B2C),
    background = LightBackground,
    onBackground = Color(0xFF1A1C1B),
    surface = LightBackground,
    onSurface = Color(0xFF1A1C1B),
    surfaceVariant = Color(0xFFECE9E1),
    onSurfaceVariant = Color(0xFF444846),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F2EC),
    surfaceContainer = Color(0xFFEFECE5),
    surfaceContainerHigh = Color(0xFFE9E6DF),
    surfaceContainerHighest = Color(0xFFE3E0D9),
    outline = Color(0xFF747876),
    outlineVariant = Color(0xFFC4C7C5),
    error = LightError,
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

// ── Dark Color Scheme ─────────────────────────────────────────────────────────

val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF003733),
    primaryContainer = Color(0xFF00504A),
    onPrimaryContainer = Color(0xFFA7F3EA),
    secondary = Color(0xFFBAC3FF),
    onSecondary = BrandSecondary,
    secondaryContainer = BrandSecondary,
    onSecondaryContainer = Color(0xFFDDE1FF),
    tertiary = Color(0xFFC6C4DD),
    onTertiary = Color(0xFF2F3042),
    tertiaryContainer = Color(0xFF454659),
    onTertiaryContainer = Color(0xFFE2E0F9),
    background = DarkBackground,
    onBackground = Color(0xFFE3E5E3),
    surface = DarkBackground,
    onSurface = Color(0xFFE3E5E3),
    surfaceVariant = Color(0xFF232725),
    onSurfaceVariant = Color(0xFFC1C5C2),
    surfaceContainerLowest = Color(0xFF0D0F0E),
    surfaceContainerLow = Color(0xFF191C1A),
    surfaceContainer = Color(0xFF1D201E),
    surfaceContainerHigh = Color(0xFF272B29),
    surfaceContainerHighest = Color(0xFF323634),
    outline = Color(0xFF8B908D),
    outlineVariant = Color(0xFF414543),
    error = DarkError,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/**
 * Semantic status colors outside the standard Material 3 color roles.
 */
@Immutable
data class SemanticColors(
    val success: Color,
    val warning: Color,
)

val LightSemanticColors = SemanticColors(
    success = LightSuccess,
    warning = LightWarning,
)

val DarkSemanticColors = SemanticColors(
    success = DarkSuccess,
    warning = DarkWarning,
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }
