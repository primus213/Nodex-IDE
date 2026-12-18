package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Balanced 80% Studio Palette — Comfortable Readability Without Harsh Neon
val NodexCyan = Color(0xFF6A9FB5)
val NodexCyanDim = Color(0xFF538194)
val NodexCobalt = Color(0xFF6789BA)
val NodexIndigo = Color(0xFF747BB8)
val NodexViolet = Color(0xFF8678B8)
val NodexEmerald = Color(0xFF589E82)
val NodexAmber = Color(0xFFC29553)
val NodexRose = Color(0xFFC26575)

// Balanced Dark IDE Surfaces
val ObsidianBg = Color(0xFF141820)
val ObsidianSurface = Color(0xFF1B202B)
val ObsidianSurfaceElevated = Color(0xFF232A38)
val ObsidianSurfaceBright = Color(0xFF2C3445)
val ObsidianBorder = Color(0xFF364156)
val ObsidianTextPrimary = Color(0xFFD2D8E2)
val ObsidianTextSecondary = Color(0xFF97A3B6)

// AMOLED Surfaces
val AmoledBg = Color(0xFF000000)
val AmoledSurface = Color(0xFF11151D)
val AmoledSurfaceElevated = Color(0xFF191F2B)

// Balanced ~80% Soft Paper Light Surfaces (Not Blinding White)
val StudioLightBg = Color(0xFFD0D6E0)
val StudioLightSurface = Color(0xFFDCE1EA)
val StudioLightElevated = Color(0xFFC5CCD8)
val StudioLightBorder = Color(0xFFAEB7C6)
val StudioLightTextPrimary = Color(0xFF1A202B)
val StudioLightTextSecondary = Color(0xFF465163)

// Syntax Highlighting Semantic Tokens (Balanced ~80% Readability)
data class SyntaxPalette(
    val keyword: Color,
    val stringLiteral: Color,
    val comment: Color,
    val typeName: Color,
    val functionName: Color,
    val numberLiteral: Color,
    val annotation: Color,
    val operator: Color,
    val gutterText: Color,
    val currentLineBg: Color
)

val DarkSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFFB38FD4),
    stringLiteral = Color(0xFF78B8AD),
    comment = Color(0xFF6E7B8F),
    typeName = Color(0xFFD1AE6B),
    functionName = Color(0xFF7CA0D9),
    numberLiteral = Color(0xFFD18A73),
    annotation = Color(0xFF65B3C4),
    operator = Color(0xFF7EB8CC),
    gutterText = Color(0xFF5C6678),
    currentLineBg = Color(0x186A9FB5)
)

val LightSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFF5B359E),
    stringLiteral = Color(0xFF1B5E4A),
    comment = Color(0xFF5B6678),
    typeName = Color(0xFF8A4B14),
    functionName = Color(0xFF234D96),
    numberLiteral = Color(0xFF9E2D2D),
    annotation = Color(0xFF16687A),
    operator = Color(0xFF1D5E82),
    gutterText = Color(0xFF5B6678),
    currentLineBg = Color(0x14234D96)
)
