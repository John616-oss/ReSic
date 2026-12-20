package com.resic.music.presentation.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CinematicDynamicBackdrop(
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    animationsEnabled: Boolean
) {
    val paletteProgress = remember { Animatable(1f) }
    val atmosphereProgress = remember { Animatable(0f) }
    var fromPrimary by remember { mutableStateOf(primaryColor) }
    var targetPrimary by remember { mutableStateOf(primaryColor) }
    var fromSecondary by remember { mutableStateOf(secondaryColor) }
    var targetSecondary by remember { mutableStateOf(secondaryColor) }
    var fromAccent by remember { mutableStateOf(accentColor) }
    var targetAccent by remember { mutableStateOf(accentColor) }

    LaunchedEffect(primaryColor, secondaryColor, accentColor, animationsEnabled) {
        val progress = paletteProgress.value
        fromPrimary = interpolate(fromPrimary, targetPrimary, progress)
        fromSecondary = interpolate(fromSecondary, targetSecondary, progress)
        fromAccent = interpolate(fromAccent, targetAccent, progress)
        targetPrimary = primaryColor
        targetSecondary = secondaryColor
        targetAccent = accentColor

        if (animationsEnabled) {
            paletteProgress.snapTo(0f)
            paletteProgress.animateTo(1f, tween(durationMillis = 650))
        } else {
            fromPrimary = primaryColor
            fromSecondary = secondaryColor
            fromAccent = accentColor
            paletteProgress.snapTo(1f)
        }
    }

    LaunchedEffect(animationsEnabled) {
        if (animationsEnabled) {
            atmosphereProgress.animateTo(
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 18000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                )
            )
        } else {
            atmosphereProgress.snapTo(0f)
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val blend = paletteProgress.value
        val primary = interpolate(fromPrimary, targetPrimary, blend)
        val secondary = interpolate(fromSecondary, targetSecondary, blend)
        val accent = interpolate(fromAccent, targetAccent, blend)
        val motion = if (animationsEnabled) atmosphereProgress.value else 0f
        val width = size.width
        val height = size.height
        val radius = size.maxDimension * 0.72f
        val drift = sin((motion * 2f * PI).toDouble()).toFloat()

        drawRect(Color(0xFF100C1C))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.72f), accent.copy(alpha = 0f)),
                center = Offset(width * (0.18f + drift * 0.035f), height * 0.22f),
                radius = radius
            ),
            radius = radius,
            center = Offset(width * (0.18f + drift * 0.035f), height * 0.22f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.65f), primary.copy(alpha = 0f)),
                center = Offset(width * 0.84f, height * 0.53f),
                radius = radius * 0.9f
            ),
            radius = radius * 0.9f,
            center = Offset(width * 0.84f, height * 0.53f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = 0.58f), secondary.copy(alpha = 0f)),
                center = Offset(width * 0.46f, height * 0.98f),
                radius = radius
            ),
            radius = radius,
            center = Offset(width * 0.46f, height * 0.98f)
        )
        drawRect(Color(0x80100C1C))
    }
}

@Composable
fun AudioReactiveVisualizer(
    isPlaying: Boolean,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val barCount = 14
    val phase = remember { Animatable(0f) }
    val roseBrush = remember {
        Brush.verticalGradient(listOf(Color(0xFFFF79C6), Color(0xFFFF2E93)))
    }
    val lilacBrush = remember {
        Brush.verticalGradient(listOf(Color(0xFFF5D0FE), Color(0xFFE879F9)))
    }

    LaunchedEffect(isPlaying, animationsEnabled) {
        if (isPlaying && animationsEnabled) {
            phase.animateTo(
                targetValue = (2f * PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1200, easing = LinearEasing)
                )
            )
        } else {
            phase.snapTo(0f)
        }
    }

    Canvas(modifier = modifier.width(74.dp).height(20.dp)) {
        val currentPhase = if (isPlaying && animationsEnabled) phase.value else 0f
        val barWidth = 2.5.dp.toPx()
        val gap = 3.dp.toPx()

        repeat(barCount) { index ->
            val fraction = if (isPlaying && animationsEnabled) {
                val wave = 0.46f +
                    0.34f * sin((currentPhase + index * 0.68f).toDouble()).toFloat() +
                    0.18f * cos((currentPhase * 1.7f - index * 0.45f).toDouble()).toFloat()
                wave.coerceIn(0.18f, 1f)
            } else if (isPlaying) {
                0.55f
            } else {
                0.18f
            }
            val barHeight = 18.dp.toPx() * fraction
            drawRoundRect(
                brush = if (index % 2 == 0) roseBrush else lilacBrush,
                topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth, barWidth)
            )
        }
    }
}

private fun interpolate(start: Color, end: Color, fraction: Float): Color {
    val progress = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * progress,
        green = start.green + (end.green - start.green) * progress,
        blue = start.blue + (end.blue - start.blue) * progress,
        alpha = start.alpha + (end.alpha - start.alpha) * progress
    )
}
