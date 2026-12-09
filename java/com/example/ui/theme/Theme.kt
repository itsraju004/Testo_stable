package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = GlassAccent,
    onPrimary = Color(0xFF0B0D1A),
    primaryContainer = Color(0xFF262B5C),
    onPrimaryContainer = Color(0xFFE0E4FF),
    secondary = GlassMint,
    onSecondary = Color(0xFF05201B),
    secondaryContainer = Color(0xFF0F3A33),
    onSecondaryContainer = Color(0xFFB8F5EA),
    tertiary = GlassAccentAlt,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF3A2466),
    onTertiaryContainer = Color(0xFFEBDDFF),
    background = GlassBase,
    onBackground = Color(0xFFF2F4FA),
    surface = GlassSurface,
    onSurface = Color(0xFFF2F4FA),
    surfaceVariant = GlassSurfaceHigh,
    onSurfaceVariant = GlassTextSecondary,
    surfaceContainer = GlassSurface,
    surfaceContainerHigh = GlassSurfaceHigh,
    surfaceContainerHighest = Color(0xFF1B1F31),
    outline = GlassOutline,
    outlineVariant = Color(0x0AFFFFFF),
    error = Color(0xFFFF8A98),
    onError = Color(0xFF3B0610),
)

private val LightColorScheme = lightColorScheme(
    primary = TestoCrimson,
    onPrimary = Color.White,
    primaryContainer = TestoCrimsonSoft,
    onPrimaryContainer = TestoCrimsonDark,
    secondary = TestoCobalt,
    onSecondary = Color.White,
    secondaryContainer = TestoCobaltSoft,
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = TestoGold,
    onTertiary = Color.White,
    tertiaryContainer = TestoGoldSoft,
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBackground,
    onBackground = TestoSlate,
    surface = LightSurface,
    onSurface = TestoSlate,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TestoSlateMuted,
    outline = LightOutline,
    error = TestoCrimson,
    onError = Color.White,
)

val LocalDarkTheme = staticCompositionLocalOf { false }
val LocalSetDarkTheme = staticCompositionLocalOf<(Boolean) -> Unit> { {} }
val LocalThemeMode = staticCompositionLocalOf { "system" }
val LocalSetThemeMode = staticCompositionLocalOf<(String) -> Unit> { {} }

private val TestoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun TestoTheme(
    darkTheme: Boolean = false,
    onDarkThemeChange: (Boolean) -> Unit = {},
    themeMode: String = "system",
    onThemeModeChange: (String) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    androidx.compose.runtime.CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalSetDarkTheme provides onDarkThemeChange,
        LocalThemeMode provides themeMode,
        LocalSetThemeMode provides onThemeModeChange,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = TestoShapes,
            content = content,
        )
    }
}
