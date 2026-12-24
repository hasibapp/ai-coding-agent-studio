package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = CyanOnPrimary,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanOnContainer,
    secondary = IndigoSecondary,
    onSecondary = IndigoOnSecondary,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = IndigoOnContainer,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    background = ObsidianCanvas,
    onBackground = DarkOnBackground,
    surface = ObsidianSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = StatusErrorDark,
    errorContainer = androidx.compose.ui.graphics.Color(0xFF42161A),
    onErrorContainer = androidx.compose.ui.graphics.Color(0xFFFECACA),
)

private val LightColorScheme = lightColorScheme(
    primary = DeepTealPrimary,
    onPrimary = PaperSurface,
    primaryContainer = DeepTealContainer,
    onPrimaryContainer = DeepTealOnContainer,
    secondary = RoyalIndigoSecondary,
    onSecondary = PaperSurface,
    secondaryContainer = RoyalIndigoContainer,
    onSecondaryContainer = RoyalIndigoOnContainer,
    tertiary = RichAmberTertiary,
    onTertiary = PaperSurface,
    tertiaryContainer = RichAmberContainer,
    onTertiaryContainer = RichAmberOnContainer,
    background = PaperCanvas,
    onBackground = LightOnBackground,
    surface = PaperSurface,
    onSurface = LightOnSurface,
    surfaceVariant = PaperSurfaceHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperCanvas,
    surfaceContainer = PaperSurfaceHigh,
    surfaceContainerHigh = PaperSurfaceHighest,
    surfaceContainerHighest = PaperSurfaceHighest,
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant,
    error = StatusErrorLight,
    errorContainer = androidx.compose.ui.graphics.Color(0xFFFEE2E2),
    onErrorContainer = androidx.compose.ui.graphics.Color(0xFF7F1D1D),
)

val ForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

val LocalSyntaxColors = staticCompositionLocalOf { ObsidianSyntaxColors }

enum class ThemeMode { DARK, LIGHT, SYSTEM }
enum class CodeTheme { OBSIDIAN, DRACULA, PAPER }

@Composable
fun ForgeAgentTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    codeTheme: CodeTheme = CodeTheme.OBSIDIAN,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val syntaxColors = when {
        !isDark -> PaperSyntaxColors
        codeTheme == CodeTheme.DRACULA -> DraculaSyntaxColors
        codeTheme == CodeTheme.PAPER -> PaperSyntaxColors
        else -> ObsidianSyntaxColors
    }

    CompositionLocalProvider(LocalSyntaxColors provides syntaxColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ForgeShapes,
            content = content,
        )
    }
}
