package io.github.c2k27.dms.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Precision Dark Hardware Palette (Anodized obsidian surfaces, subtle tonal lift, zero neon glare)
val DmsPureBlack = Color(0xFF050608)
val DmsBackground = Color(0xFF08090C)
val DmsSurface = Color(0xFF111318)
val DmsSurfaceFocused = Color(0xFF14171F)
val DmsSurfaceElevated = Color(0xFF171B23)
val DmsSurfaceRecessed = Color(0xFF0C0E13)

// Crisp Hairline Structural Rules
val DmsBorder = Color(0xFF1E232D)
val DmsBorderSubtle = Color(0xFF2B3240)
val DmsHairline = Color(0xFF181C24)

// High-Legibility Ink Scale
val DmsTextPrimary = Color(0xFFEFF1F5)
val DmsTextSecondary = Color(0xFF939BA8)
val DmsTextMuted = Color(0xFF636B78)

// Monochrome Hardware Primary Action Controls
val DmsActionPrimaryBg = Color(0xFFECEFF4)
val DmsActionPrimaryFg = Color(0xFF090B0E)

// Restrained Brand Signature (Reserved exclusively for DMS ghost emblem & ultra-subtle focus detail)
val DmsLogoCoral = Color(0xFFD97288)
val DmsLogoViolet = Color(0xFFA78BFA)
val DmsLogoIndigo = Color(0xFF6E85E8)
val DmsAccentSoft = Color(0xFF9F8DF5)
val DmsAccentBg = Color(0xFF171525)

val DmsBrandGradientBrush: Brush = Brush.linearGradient(
    colors = listOf(DmsLogoCoral, DmsLogoViolet, DmsLogoIndigo)
)

// Desaturated Functional Security State Colors
val DmsEmerald = Color(0xFF3FB984)
val DmsEmeraldBg = Color(0xFF0E2019)
val DmsAmber = Color(0xFFD49B4B)
val DmsAmberBg = Color(0xFF211A0E)
val DmsCrimson = Color(0xFFDC5A5A)
val DmsCrimsonBg = Color(0xFF241214)
val DmsSlateBg = Color(0xFF151921)
