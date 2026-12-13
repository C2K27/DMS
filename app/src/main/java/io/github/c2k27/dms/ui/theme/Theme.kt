package io.github.c2k27.dms.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DmsDarkColorScheme = darkColorScheme(
    primary = DmsActionPrimaryBg,
    onPrimary = DmsActionPrimaryFg,
    primaryContainer = DmsSurfaceElevated,
    onPrimaryContainer = DmsTextPrimary,
    secondary = DmsTextSecondary,
    onSecondary = DmsPureBlack,
    secondaryContainer = DmsSurface,
    onSecondaryContainer = DmsTextPrimary,
    tertiary = DmsAccentSoft,
    onTertiary = DmsPureBlack,
    background = DmsBackground,
    onBackground = DmsTextPrimary,
    surface = DmsSurface,
    onSurface = DmsTextPrimary,
    surfaceVariant = DmsSurfaceElevated,
    onSurfaceVariant = DmsTextSecondary,
    outline = DmsBorderSubtle,
    outlineVariant = DmsBorder,
    error = DmsCrimson,
    onError = DmsTextPrimary,
    errorContainer = DmsCrimsonBg,
    onErrorContainer = DmsCrimson
)

val DmsShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DmsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DmsDarkColorScheme,
        typography = DmsTypography,
        shapes = DmsShapes,
        content = content
    )
}
