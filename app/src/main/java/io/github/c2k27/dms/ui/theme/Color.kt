package io.github.c2k27.dms.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// True OLED Utilitarian Dark Palette (No glows, no glassmorphism, no shadows)
val DmsPureBlack = Color(0xFF000000)
val DmsBackground = Color(0xFF0B0D10)
val DmsSurface = Color(0xFF14181F)
val DmsSurfaceElevated = Color(0xFF1A2029)
val DmsBorder = Color(0xFF1E242E)
val DmsBorderSubtle = Color(0xFF28303D)

val DmsTextPrimary = Color(0xFFF0F3F6)
val DmsTextSecondary = Color(0xFF8B949E)
val DmsTextMuted = Color(0xFF636C76)

// Logo Accent Gradient (Used sparingly ONLY for logo mark and subtle active focus borders)
val DmsLogoCoral = Color(0xFFE05A6D)
val DmsLogoViolet = Color(0xFF9B59B6)
val DmsLogoIndigo = Color(0xFF4A6CF7)

val DmsBrandGradientBrush: Brush = Brush.linearGradient(
    colors = listOf(DmsLogoCoral, DmsLogoViolet, DmsLogoIndigo)
)

// Standardized Functional Security State Colors
val DmsEmerald = Color(0xFF2EA043)
val DmsEmeraldBg = Color(0xFF0F2417)
val DmsAmber = Color(0xFFD29922)
val DmsAmberBg = Color(0xFF261D0B)
val DmsCrimson = Color(0xFFDA3633)
val DmsCrimsonBg = Color(0xFF2A1112)
val DmsSlateBg = Color(0xFF191E26)
