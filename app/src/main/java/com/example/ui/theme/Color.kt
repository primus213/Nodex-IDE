package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Muted Palette — Accent-Free & Dimmed by 75%
val NodexCyan = Color(0xFF424952)
val NodexCyanDim = Color(0xFF31373F)
val NodexCobalt = Color(0xFF3A414D)
val NodexIndigo = Color(0xFF3C3F4D)
val NodexViolet = Color(0xFF433F4E)
val NodexEmerald = Color(0xFF33473E)
val NodexAmber = Color(0xFF4B4334)
val NodexRose = Color(0xFF4F3439)

// Dimmed Dark IDE Surfaces (~75% dimmed)
val ObsidianBg = Color(0xFF030406)
val ObsidianSurface = Color(0xFF06080B)
val ObsidianSurfaceElevated = Color(0xFF0A0D12)
val ObsidianSurfaceBright = Color(0xFF0F131A)
val ObsidianBorder = Color(0xFF171C24)
val ObsidianTextPrimary = Color(0xFF78808B)
val ObsidianTextSecondary = Color(0xFF4B525C)

// Dimmed AMOLED Surfaces
val AmoledBg = Color(0xFF000000)
val AmoledSurface = Color(0xFF040507)
val AmoledSurfaceElevated = Color(0xFF080A0E)

// Dimmed Light Studio Surfaces (~75% dimmed matte gray, zero glare)
val StudioLightBg = Color(0xFF33373E)
val StudioLightSurface = Color(0xFF3A3E46)
val StudioLightElevated = Color(0xFF2E3238)
val StudioLightBorder = Color(0xFF24282E)
val StudioLightTextPrimary = Color(0xFF0E1014)
val StudioLightTextSecondary = Color(0xFF1C2026)

// Syntax Highlighting Semantic Tokens (Dimmed by ~75%, desaturated)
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
    keyword = Color(0xFF5D5368),
    stringLiteral = Color(0xFF465C58),
    comment = Color(0xFF353B45),
    typeName = Color(0xFF635945),
    functionName = Color(0xFF49566B),
    numberLiteral = Color(0xFF634D45),
    annotation = Color(0xFF48575E),
    operator = Color(0xFF4C5961),
    gutterText = Color(0xFF2C313A),
    currentLineBg = Color(0x10424952)
)

val LightSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFF1D1826),
    stringLiteral = Color(0xFF11211B),
    comment = Color(0xFF242830),
    typeName = Color(0xFF261E11),
    functionName = Color(0xFF141D2B),
    numberLiteral = Color(0xFF261414),
    annotation = Color(0xFF121E24),
    operator = Color(0xFF151F26),
    gutterText = Color(0xFF242830),
    currentLineBg = Color(0x12141D2B)
)
