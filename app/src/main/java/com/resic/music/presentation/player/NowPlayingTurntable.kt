package com.resic.music.presentation.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun TurntableDeck(
    isPlaying: Boolean,
    tonearmEngaged: Boolean,
    animationsEnabled: Boolean,
    labelColor: Color,
    deckWidth: Dp
) {
    val armAngle by animateFloatAsState(
        targetValue = if (tonearmEngaged) 18f else -7f,
        animationSpec = tween(durationMillis = if (animationsEnabled) 560 else 0),
        label = "tonearmAngle"
    )
    val vinylSize = deckWidth * 0.94f

    Box(
        modifier = Modifier
            .size(deckWidth)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        VinylDisc(
            isPlaying = isPlaying,
            animationsEnabled = animationsEnabled,
            labelColor = labelColor,
            centerSize = vinylSize * 0.35f,
            modifier = Modifier.size(vinylSize)
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = androidx.compose.ui.geometry.Offset(size.width * 0.84f, size.height * 0.13f)
            val armPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(pivot.x, pivot.y)
                lineTo(pivot.x, size.height * 0.26f)
                cubicTo(
                    pivot.x, size.height * 0.35f,
                    size.width * 0.88f, size.height * 0.38f,
                    size.width * 0.82f, size.height * 0.44f
                )
                lineTo(size.width * 0.65f, size.height * 0.56f)
            }

            drawCircle(
                color = Color(0xFF26222B),
                radius = 8.dp.toPx(),
                center = pivot
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = 8.dp.toPx(),
                center = pivot,
                style = Stroke(width = 1.dp.toPx())
            )
            rotate(degrees = armAngle, pivot = pivot) {
                drawPath(
                    path = armPath,
                    color = Color.Black.copy(alpha = 0.55f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 4.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
                drawPath(
                    path = armPath,
                    color = Color(0xFFD8D5DC),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2.2.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
                drawCircle(
                    color = if (tonearmEngaged) labelColor else Color(0xFF8C8791),
                    radius = 2.2.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.65f, size.height * 0.56f)
                )
            }
        }
    }
}

@Composable
private fun VinylDisc(
    isPlaying: Boolean,
    animationsEnabled: Boolean,
    labelColor: Color,
    centerSize: Dp,
    modifier: Modifier = Modifier
) {
    val rotation = remember { Animatable(0f) }

    LaunchedEffect(isPlaying, animationsEnabled) {
        if (isPlaying && animationsEnabled) {
            rotation.animateTo(
                targetValue = rotation.value + 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 14000, easing = LinearEasing)
                )
            )
        } else {
            rotation.stop()
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = rotation.value }
            .clip(CircleShape)
            .background(Color(0xFF16121C))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxRadius = size.minDimension / 2f
            val innerGrooveRadius = maxRadius * 0.48f
            val ringStep = 6.dp.toPx()
            var radius = innerGrooveRadius + ringStep
            var index = 0
            while (radius < maxRadius - 3.dp.toPx()) {
                drawCircle(
                    color = if (index % 3 == 0) {
                        Color(0xFF100D14)
                    } else {
                        Color(0xFF28232D)
                    },
                    radius = radius,
                    style = Stroke(width = 0.8.dp.toPx())
                )
                radius += ringStep
                index++
            }
            drawCircle(
                color = Color(0xFF100D14),
                radius = innerGrooveRadius,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        Box(
            modifier = Modifier
                .size(centerSize)
                .clip(CircleShape)
                .background(labelColor)
                .border(2.dp, Color.White.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE7E4EA))
                    .border(4.dp, Color(0xFF312C35), CircleShape)
            )
        }
    }
}
