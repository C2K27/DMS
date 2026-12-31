package io.github.c2k27.dms.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.c2k27.dms.ui.theme.DmsLogoCoral
import io.github.c2k27.dms.ui.theme.DmsLogoIndigo
import io.github.c2k27.dms.ui.theme.DmsLogoViolet

@Composable
fun DmsLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    contentDescriptionText: String? = "DMS ghost emblem"
) {
    val semanticModifier = if (contentDescriptionText != null) {
        modifier.semantics { contentDescription = contentDescriptionText }
    } else {
        modifier
    }

    Canvas(modifier = semanticModifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = (w * 0.068f).coerceAtLeast(1.6f)
        val gradient = Brush.linearGradient(
            colors = listOf(DmsLogoIndigo, DmsLogoViolet, DmsLogoCoral),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        val fillGradient = Brush.linearGradient(
            colors = listOf(
                DmsLogoIndigo.copy(alpha = 0.14f),
                DmsLogoViolet.copy(alpha = 0.15f),
                DmsLogoCoral.copy(alpha = 0.16f)
            ),
            start = Offset(0f, h * 0.25f),
            end = Offset(w, h)
        )
        val strokeStyle = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        drawOval(
            brush = gradient,
            topLeft = Offset(w * 0.28f, h * 0.06f),
            size = Size(w * 0.44f, h * 0.095f),
            style = strokeStyle
        )

        drawLine(
            brush = gradient,
            start = Offset(w * 0.34f, h * 0.28f),
            end = Offset(w * 0.27f, h * 0.19f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            brush = gradient,
            start = Offset(w * 0.66f, h * 0.28f),
            end = Offset(w * 0.73f, h * 0.19f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        val bodyPath = Path().apply {
            moveTo(w * 0.19f, h * 0.84f)
            lineTo(w * 0.19f, h * 0.50f)
            cubicTo(
                w * 0.19f, h * 0.22f,
                w * 0.81f, h * 0.22f,
                w * 0.81f, h * 0.50f
            )
            lineTo(w * 0.81f, h * 0.84f)
            cubicTo(
                w * 0.81f, h * 0.94f,
                w * 0.66f, h * 0.94f,
                w * 0.61f, h * 0.85f
            )
            cubicTo(
                w * 0.56f, h * 0.95f,
                w * 0.44f, h * 0.95f,
                w * 0.39f, h * 0.85f
            )
            cubicTo(
                w * 0.34f, h * 0.94f,
                w * 0.19f, h * 0.94f,
                w * 0.19f, h * 0.84f
            )
            close()
        }
        drawPath(path = bodyPath, brush = fillGradient)
        drawPath(path = bodyPath, brush = gradient, style = strokeStyle)

        val xLeft = w * 0.32f
        val xRight = w * 0.44f
        val eyeTop = h * 0.44f
        val eyeBottom = h * 0.56f
        drawLine(
            brush = gradient,
            start = Offset(xLeft, eyeTop),
            end = Offset(xRight, eyeBottom),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            brush = gradient,
            start = Offset(xRight, eyeTop),
            end = Offset(xLeft, eyeBottom),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        drawCircle(
            brush = gradient,
            radius = w * 0.062f,
            center = Offset(w * 0.62f, h * 0.50f),
            style = strokeStyle
        )
    }
}
