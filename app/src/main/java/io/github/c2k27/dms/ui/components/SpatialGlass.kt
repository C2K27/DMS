package io.github.c2k27.dms.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.c2k27.dms.core.storage.ProtectionStatus
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsBackground
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsGlassMidSheen
import io.github.c2k27.dms.ui.theme.DmsGlassRimBright
import io.github.c2k27.dms.ui.theme.DmsGlassRimSoft
import io.github.c2k27.dms.ui.theme.DmsGlassRimSubtle
import io.github.c2k27.dms.ui.theme.DmsGlassTopSheen
import io.github.c2k27.dms.ui.theme.DmsLogoCoral
import io.github.c2k27.dms.ui.theme.DmsLogoIndigo
import io.github.c2k27.dms.ui.theme.DmsLogoViolet
import io.github.c2k27.dms.ui.theme.DmsSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SpatialBackdrop(
    status: ProtectionStatus,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val postureTint by animateColorAsState(
        targetValue = when (status) {
            ProtectionStatus.ARMED -> DmsEmerald.copy(alpha = 0.16f)
            ProtectionStatus.LOCKED -> DmsAmber.copy(alpha = 0.14f)
            ProtectionStatus.ATTENTION -> DmsCrimson.copy(alpha = 0.20f)
        },
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "spatial_posture_tint"
    )

    val driftTransition = rememberInfiniteTransition(label = "spatial_drift")
    val driftProgress by driftTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "spatial_drift_progress"
    )

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(radius = 52.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DmsBackground)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
        ) {
            val w = size.width
            val h = size.height

            val orb1Center = Offset(
                x = w * (0.14f + 0.08f * driftProgress),
                y = h * (0.10f + 0.04f * driftProgress)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DmsLogoIndigo.copy(alpha = 0.24f),
                        DmsLogoViolet.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = orb1Center,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = orb1Center
            )

            val orb2Center = Offset(
                x = w * (0.88f - 0.07f * driftProgress),
                y = h * (0.28f + 0.06f * driftProgress)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        postureTint,
                        Color.Transparent
                    ),
                    center = orb2Center,
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = orb2Center
            )

            val orb3Center = Offset(
                x = w * (0.26f + 0.10f * (1f - driftProgress)),
                y = h * (0.86f - 0.05f * driftProgress)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DmsLogoCoral.copy(alpha = 0.14f),
                        DmsLogoViolet.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = orb3Center,
                    radius = w * 0.76f
                ),
                radius = w * 0.76f,
                center = orb3Center
            )
        }

        content()
    }
}

fun Modifier.spatialGlass(
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = DmsSurface,
    rimColor: Color? = null,
    elevation: Dp = 8.dp,
    borderWidth: Dp = 0.9.dp,
    luminousSheen: Boolean = true
): Modifier {
    val rimBrush = if (rimColor != null) {
        Brush.linearGradient(
            colors = listOf(
                rimColor.copy(alpha = 0.58f),
                rimColor.copy(alpha = 0.20f),
                rimColor.copy(alpha = 0.08f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                DmsGlassRimBright,
                DmsGlassRimSoft,
                DmsGlassRimSubtle
            )
        )
    }

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.55f),
            spotColor = Color.Black.copy(alpha = 0.65f),
            clip = false
        )
        .clip(shape)
        .background(containerColor)
        .then(
            if (luminousSheen) {
                Modifier.drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to DmsGlassTopSheen,
                                0.38f to DmsGlassMidSheen,
                                1.0f to Color.Transparent
                            )
                        )
                    )
                }
            } else {
                Modifier
            }
        )
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

fun Modifier.spatialPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.98f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "spatial_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun SpatialEntrance(
    delayMillis: Int = 0,
    offsetYDp: Float = 14f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val alphaAnim = remember { Animatable(0f) }
    val translateAnim = remember { Animatable(offsetYDp) }
    val scaleAnim = remember { Animatable(0.975f) }

    LaunchedEffect(Unit) {
        if (delayMillis > 0) {
            delay(delayMillis.toLong())
        }
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            )
        }
        launch {
            translateAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            alpha = alphaAnim.value
            translationY = translateAnim.value * density
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
        }
    ) {
        content()
    }
}
