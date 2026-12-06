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

/**
 * Crisp vector logo mark matching the DMS ghost emblem:
 * minimalist line-art ghost silhouette with floating halo, two short antennae,
 * 'X' left eye, 'O' right eye, and coral-to-indigo gradient stroke.
 */
@Composable
fun DmsLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    contentDescriptionText: String? = "DMS ghost security emblem"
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
            colors = listOf(DmsLogoIndigo, DmsLogoViolet, DmsLogoCoral, DmsLogoIndigo),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        val strokeStyle = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        // 1. Floating Halo (top oval)
        drawOval(
            brush = gradient,
            topLeft = Offset(w * 0.28f, h * 0.06f),
            size = Size(w * 0.44f, h * 0.095f),
            style = strokeStyle
        )

        // 2. Two short antennae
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

        // 3. Ghost body silhouette with 3-wave hem
        val bodyPath = Path().apply {
            // Left vertical wall up to rounded dome
            moveTo(w * 0.19f, h * 0.84f)
            lineTo(w * 0.19f, h * 0.50f)
            cubicTo(
                w * 0.19f, h * 0.22f,
                w * 0.81f, h * 0.22f,
                w * 0.81f, h * 0.50f
            )
            // Right vertical wall down
            lineTo(w * 0.81f, h * 0.84f)
            // Three wavy lobes along bottom hem (right -> center -> left)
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
        drawPath(path = bodyPath, brush = gradient, style = strokeStyle)

        // 4. Left Eye: 'X'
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

        // 5. Right Eye: 'O'
        drawCircle(
            brush = gradient,
            radius = w * 0.062f,
            center = Offset(w * 0.62f, h * 0.50f),
            style = strokeStyle
        )
    }
}
