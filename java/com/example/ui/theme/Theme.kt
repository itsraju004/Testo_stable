package com.example.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = SapphireDarkPrimary,
    onPrimary = Color(0xFF09132B),
    primaryContainer = SapphireDarkContainer,
    onPrimaryContainer = SapphireDarkOnContainer,
    secondary = SapphirePrimary,
    onSecondary = Color.White,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkInk,
    tertiary = SemanticAmber,
    onTertiary = Color(0xFF271700),
    tertiaryContainer = Color(0xFF3A280A),
    onTertiaryContainer = SemanticAmberSoft,
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerLow = DarkBackground,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF3B0808),
)

private val LightColorScheme = lightColorScheme(
    primary = SapphirePrimary,
    onPrimary = Color.White,
    primaryContainer = SapphireContainer,
    onPrimaryContainer = SapphireOnContainer,
    secondary = SapphirePrimaryDark,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = SlateInk,
    tertiary = SemanticAmber,
    onTertiary = Color.White,
    tertiaryContainer = SemanticAmberSoft,
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBackground,
    onBackground = SlateInk,
    surface = LightSurface,
    onSurface = SlateInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerLow = LightBackground,
    outline = LightOutline,
    outlineVariant = LightOutline,
    error = SemanticCrimson,
    onError = Color.White,
)

val LocalDarkTheme = staticCompositionLocalOf { false }
val LocalSetDarkTheme = staticCompositionLocalOf<(Boolean) -> Unit> { {} }
val LocalThemeMode = staticCompositionLocalOf { "light" }
val LocalSetThemeMode = staticCompositionLocalOf<(String) -> Unit> { {} }

private val TestoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TestoTheme(
    darkTheme: Boolean = false,
    onDarkThemeChange: (Boolean) -> Unit = {},
    themeMode: String = "light",
    onThemeModeChange: (String) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalSetDarkTheme provides onDarkThemeChange,
        LocalThemeMode provides themeMode,
        LocalSetThemeMode provides onThemeModeChange,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = TestoShapes,
        ) {
            // Default text/icon colour for anything drawn outside a Surface/Scaffold (it would otherwise be black,
            // which is unreadable on the dark background).
            CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground, content = content)
        }
    }
}
