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
    val primaryHex: Long = 0xFF6A9FB5,
    val secondaryHex: Long = 0xFF747BB8,
    val backgroundHex: Long = 0xFF141820,
    val surfaceHex: Long = 0xFF1B202B,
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
    primary = NodexCyan,
    onPrimary = Color(0xFF0E181E),
    primaryContainer = Color(0xFF233742),
    onPrimaryContainer = Color(0xFFC2D7E0),
    secondary = NodexCobalt,
    onSecondary = Color(0xFF0F1622),
    secondaryContainer = Color(0xFF253247),
    onSecondaryContainer = Color(0xFFC4D1E6),
    tertiary = NodexViolet,
    onTertiary = Color(0xFF151122),
    tertiaryContainer = Color(0xFF2B2640),
    onTertiaryContainer = Color(0xFFCCC6E3),
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = Color(0xFF0F131A),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceBright,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF283142),
    error = NodexRose,
    onError = Color(0xFF1C0C10)
)

private val AmoledScheme = DarkObsidianScheme.copy(
    background = AmoledBg,
    surface = AmoledSurface,
    surfaceVariant = AmoledSurfaceElevated,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledSurfaceElevated,
    surfaceContainerHigh = Color(0xFF222938)
)

private val LightStudioScheme = lightColorScheme(
    primary = Color(0xFF3E6C80),
    onPrimary = Color(0xFFE6ECF2),
    primaryContainer = Color(0xFFB5C8D4),
    onPrimaryContainer = Color(0xFF13242C),
    secondary = Color(0xFF4A5380),
    onSecondary = Color(0xFFE6E9F2),
    secondaryContainer = Color(0xFFBEC5DB),
    onSecondaryContainer = Color(0xFF191E33),
    tertiary = Color(0xFF5D4E80),
    onTertiary = Color(0xFFECE8F2),
    tertiaryContainer = Color(0xFFC8C0DB),
    onTertiaryContainer = Color(0xFF221B33),
    background = StudioLightBg,
    onBackground = StudioLightTextPrimary,
    surface = StudioLightSurface,
    onSurface = StudioLightTextPrimary,
    surfaceVariant = StudioLightElevated,
    onSurfaceVariant = StudioLightTextSecondary,
    surfaceContainerLowest = StudioLightSurface,
    surfaceContainerLow = Color(0xFFD5DBE4),
    surfaceContainer = StudioLightElevated,
    surfaceContainerHigh = Color(0xFFB8C0CE),
    outline = StudioLightBorder,
    outlineVariant = Color(0xFFB8C0CE),
    error = Color(0xFF9E3B4B),
    onError = Color(0xFFF5E6E8)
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
