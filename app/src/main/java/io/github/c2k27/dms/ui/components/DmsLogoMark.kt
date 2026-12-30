package io.github.c2k27.dms.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.c2k27.dms.R
import io.github.c2k27.dms.ui.theme.DmsBorderSubtle

private val DmsLauncherTileBg = Color(0xFF0D1016)

@Composable
fun DmsLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    contentDescriptionText: String? = "DMS app icon"
) {
    val cornerRadius = (size * 0.24f).coerceIn(7.dp, 18.dp)
    val shape = RoundedCornerShape(cornerRadius)
    val borderWidth = if (size >= 48.dp) 1.dp else 0.75.dp

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(DmsLauncherTileBg)
            .border(
                width = borderWidth,
                color = DmsBorderSubtle.copy(alpha = 0.75f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_dms_logo_raster),
            contentDescription = contentDescriptionText,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
