package com.example.ui.theme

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

enum class NodexThemeMode {
    DARK,
    LIGHT,
    AMOLED,
    CUSTOM
}

data class CustomThemeConfig(
    val primaryHex: Long = 0xFF363D47,
    val secondaryHex: Long = 0xFF2D333C,
    val backgroundHex: Long = 0xFF030406,
    val surfaceHex: Long = 0xFF06080B,
    val isDark: Boolean = true
)

val LocalSyntaxPalette = staticCompositionLocalOf { DarkSyntaxPalette }
val LocalIsDarkTheme = staticCompositionLocalOf { true }

val NodexShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val DarkObsidianScheme = darkColorScheme(
    primary = Color(0xFF363D47),
    onPrimary = Color(0xFF838B96),
    primaryContainer = Color(0xFF181C23),
    onPrimaryContainer = Color(0xFF6F7782),
    secondary = Color(0xFF2D333C),
    onSecondary = Color(0xFF7D8590),
    secondaryContainer = Color(0xFF14181F),
    onSecondaryContainer = Color(0xFF6A727D),
    tertiary = Color(0xFF32343E),
    onTertiary = Color(0xFF7B828D),
    tertiaryContainer = Color(0xFF171921),
    onTertiaryContainer = Color(0xFF6A707B),
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = Color(0xFF020304),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceBright,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF11151C),
    error = NodexRose,
    onError = Color(0xFF8C7B7E)
)

private val AmoledScheme = DarkObsidianScheme.copy(
    background = AmoledBg,
    surface = AmoledSurface,
    surfaceVariant = AmoledSurfaceElevated,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledSurfaceElevated,
    surfaceContainerHigh = Color(0xFF0C0F14)
)

private val LightStudioScheme = lightColorScheme(
    primary = Color(0xFF282C33),
    onPrimary = Color(0xFF78808B),
    primaryContainer = Color(0xFF2E323A),
    onPrimaryContainer = Color(0xFF0E1014),
    secondary = Color(0xFF2C3038),
    onSecondary = Color(0xFF78808B),
    secondaryContainer = Color(0xFF2B2F36),
    onSecondaryContainer = Color(0xFF111419),
    tertiary = Color(0xFF2E2D36),
    onTertiary = Color(0xFF78808B),
    tertiaryContainer = Color(0xFF2C2B33),
    onTertiaryContainer = Color(0xFF111419),
    background = StudioLightBg,
    onBackground = StudioLightTextPrimary,
    surface = StudioLightSurface,
    onSurface = StudioLightTextPrimary,
    surfaceVariant = StudioLightElevated,
    onSurfaceVariant = StudioLightTextSecondary,
    surfaceContainerLowest = StudioLightSurface,
    surfaceContainerLow = Color(0xFF353940),
    surfaceContainer = StudioLightElevated,
    surfaceContainerHigh = Color(0xFF282C32),
    outline = StudioLightBorder,
    outlineVariant = Color(0xFF24282E),
    error = Color(0xFF4B2E33),
    onError = Color(0xFF8C7B7E)
)

@Composable
fun NodexTheme(
    themeMode: NodexThemeMode = NodexThemeMode.DARK,
    customConfig: CustomThemeConfig = CustomThemeConfig(),
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        NodexThemeMode.LIGHT -> false
        NodexThemeMode.CUSTOM -> customConfig.isDark
        else -> true
    }

    val colorScheme = when (themeMode) {
        NodexThemeMode.DARK -> DarkObsidianScheme
        NodexThemeMode.AMOLED -> AmoledScheme
        NodexThemeMode.LIGHT -> LightStudioScheme
        NodexThemeMode.CUSTOM -> {
            val primary = Color(customConfig.primaryHex)
            val secondary = Color(customConfig.secondaryHex)
            val bg = Color(customConfig.backgroundHex)
            val surf = Color(customConfig.surfaceHex)
            if (customConfig.isDark) {
                DarkObsidianScheme.copy(
                    primary = primary,
                    secondary = secondary,
                    background = bg,
                    surface = surf,
                    surfaceContainerLow = surf,
                    surfaceContainer = surf.copy(alpha = 0.92f)
                )
            } else {
                LightStudioScheme.copy(
                    primary = primary,
                    secondary = secondary,
                    background = bg,
                    surface = surf,
                    surfaceContainerLow = surf
                )
            }
        }
    }

    val syntaxPalette = if (isDark) DarkSyntaxPalette else LightSyntaxPalette

    CompositionLocalProvider(
        LocalSyntaxPalette provides syntaxPalette,
        LocalIsDarkTheme provides isDark
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NodexTypography,
            shapes = NodexShapes,
            content = content
        )
    }
}
