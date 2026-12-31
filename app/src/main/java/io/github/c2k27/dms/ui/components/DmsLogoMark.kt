package io.github.c2k27.dms.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.c2k27.dms.R

@Composable
fun DmsLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    contentDescriptionText: String? = "DMS ghost emblem"
) {
    Image(
        painter = painterResource(id = R.drawable.ic_dms_emblem),
        contentDescription = contentDescriptionText,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}
