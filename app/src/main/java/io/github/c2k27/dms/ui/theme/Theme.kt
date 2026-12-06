package io.github.c2k27.dms.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DmsDarkColorScheme = darkColorScheme(
    primary = DmsTextPrimary,
    onPrimary = DmsPureBlack,
    primaryContainer = DmsSurfaceElevated,
    onPrimaryContainer = DmsTextPrimary,
    secondary = DmsTextSecondary,
    onSecondary = DmsPureBlack,
    secondaryContainer = DmsSurface,
    onSecondaryContainer = DmsTextPrimary,
    tertiary = DmsLogoIndigo,
    onTertiary = DmsTextPrimary,
    background = DmsBackground,
    onBackground = DmsTextPrimary,
    surface = DmsSurface,
    onSurface = DmsTextPrimary,
    surfaceVariant = DmsSurfaceElevated,
    onSurfaceVariant = DmsTextSecondary,
    outline = DmsBorder,
    outlineVariant = DmsBorderSubtle,
    error = DmsCrimson,
    onError = DmsTextPrimary,
    errorContainer = DmsCrimsonBg,
    onErrorContainer = DmsCrimson
)

val DmsShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(8.dp)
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
