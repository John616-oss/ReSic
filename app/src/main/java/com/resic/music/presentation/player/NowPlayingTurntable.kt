package com.resic.music.presentation.player

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.resic.music.domain.model.AppSettings
import com.resic.music.domain.model.NowPlayingLayout
import com.resic.music.domain.model.Playlist
import com.resic.music.domain.model.RepeatModeSetting
import com.resic.music.domain.model.Song
import com.resic.music.domain.model.SongLyrics
import com.resic.music.domain.repository.LyricsRepository
import com.resic.music.domain.repository.MusicRepository
import com.resic.music.domain.repository.SettingsRepository
import com.resic.music.presentation.components.ArtworkImage
import com.resic.music.presentation.components.BottomTab
import com.resic.music.presentation.components.ReSicGlassPillButton
import com.resic.music.presentation.components.ReSicLogoHeader
import com.resic.music.presentation.components.ReSicSongInfoDialog
import com.resic.music.presentation.theme.MonoTextStyle
import com.resic.music.service.AudioOutputManager
import com.resic.music.service.AudioOutputUiState
import com.resic.music.service.PlaybackController
import com.resic.music.service.PlaybackUiState
import com.resic.music.service.YouTubePlayerCommand
import com.resic.music.service.isYouTubeUri
import com.resic.music.utils.ArtworkColorExtractor
import com.resic.music.utils.ArtworkPalette
import com.resic.music.utils.LrcParser
import com.resic.music.utils.TimeFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch


@Composable
internal fun TurntableDeck(
    artworkUri: String?,
    isPlaying: Boolean,
    tonearmEngaged: Boolean,
    animationsEnabled: Boolean,
    glowColor: Color,
    secondaryGlowColor: Color,
    deckWidth: Dp
) {
    val armAngle by animateFloatAsState(
        targetValue = if (tonearmEngaged) 22f else -4f,
        animationSpec = tween(durationMillis = if (animationsEnabled) 560 else 0),
        label = "tonearmAngle"
    )
    val deckHeight = deckWidth / 1.06f
    val platterSize = deckHeight * 0.86f
    val vinylSize = platterSize * 0.91f

    Box(
        modifier = Modifier
            .width(deckWidth)
            .aspectRatio(1.06f)
            .shadow(
                elevation = if (tonearmEngaged) 26.dp else 14.dp,
                shape = RoundedCornerShape(30.dp),
                ambientColor = glowColor.copy(alpha = 0.65f),
                spotColor = secondaryGlowColor.copy(alpha = 0.55f)
            )
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF1B1126),
                        Color(0xFF0B0612),
                        Color(0xFF140B20)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(30.dp))
    ) {
        // Plinth hardware screws, strobe ring, speed lamp, and arm cradle
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle corner screws
            val inset = 12.dp.toPx()
            val screwR = 2.5.dp.toPx()
            listOf(
                Offset(inset, inset),
                Offset(w - inset, inset),
                Offset(inset, h - inset),
                Offset(w - inset, h - inset)
            ).forEach { pt ->
                drawCircle(color = Color.White.copy(alpha = 0.22f), radius = screwR, center = pt)
            }

            // Static rose pitch/speed indicator pill (no blink)
            drawRoundRect(
                color = if (tonearmEngaged) NeonPinkSoft else Color(0xFF52525B),
                topLeft = Offset(14.dp.toPx(), h - 22.dp.toPx()),
                size = Size(4.dp.toPx(), 10.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )

            // Recessed Strobe Platter Well centered at (47% w, 50% h)
            val platterCenter = Offset(w * 0.443f, h * 0.50f)
            val platterRadius = h * 0.43f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF060409), Color(0xFF241B2E), Color(0xFF100B17)),
                    center = platterCenter,
                    radius = platterRadius
                ),
                radius = platterRadius,
                center = platterCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = platterRadius,
                center = platterCenter,
                style = Stroke(width = 1.dp.toPx())
            )
            // Stroboscopic perimeter ticks
            drawCircle(
                color = Color.White.copy(alpha = 0.34f),
                radius = platterRadius - 2.5.dp.toPx(),
                center = platterCenter,
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()), 0f)
                )
            )

            // Arm rest cradle post
            val restCenter = Offset(w * 0.845f, h * 0.57f)
            drawCircle(color = Color(0xFF18181B), radius = 6.dp.toPx(), center = restCenter)
            drawCircle(
                color = Color.White.copy(alpha = 0.25f),
                radius = 6.dp.toPx(),
                center = restCenter,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(color = Color(0xFF71717A), radius = 2.5.dp.toPx(), center = restCenter)
        }

        // Spinning Vinyl LP centered over the platter well
        Box(
            modifier = Modifier
                .offset(x = deckWidth * 0.038f)
                .align(Alignment.CenterStart)
                .size(platterSize),
            contentAlignment = Alignment.Center
        ) {
            VinylDisc(
                artworkUri = artworkUri,
                isPlaying = isPlaying,
                centerSize = vinylSize * 0.42f,
                modifier = Modifier.size(vinylSize)
            )
        }

        // 33⅓ engraving label on bottom-left
        Text(
            text = "33⅓",
            style = MonoTextStyle.copy(fontSize = 9.sp, letterSpacing = 1.sp),
            color = Color(0xFFA1A1AA),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 22.dp, bottom = 11.dp)
        )

        // Articulated Counterweighted S-Tonearm Canvas Overlay (Pivot at 89/106 w, 17/100 h)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pivot = Offset(w * (89f / 106f), h * 0.17f)
            val ux = w / 106f
            val uy = h / 100f

            // Gimbal turret base
            drawCircle(color = Color(0xFF14111A), radius = 8.2f * ux, center = pivot)
            drawCircle(
                color = Color.White.copy(alpha = 0.25f),
                radius = 8.2f * ux,
                center = pivot,
                style = Stroke(width = 0.9f * ux)
            )
            drawCircle(color = Color(0xFF272230), radius = 5.4f * ux, center = pivot)

            rotate(degrees = armAngle, pivot = pivot) {
                // Rear brass/titanium counterweight
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF52525B), Color(0xFFE4E4E7), Color(0xFF3F3F46)),
                        startX = pivot.x - 3.2f * ux,
                        endX = pivot.x + 3.2f * ux
                    ),
                    topLeft = Offset(pivot.x - 3.2f * ux, 6.2f * uy),
                    size = Size(6.4f * ux, 7.4f * uy),
                    cornerRadius = CornerRadius(1.6f * ux, 1.6f * ux)
                )

                // S-curved metallic tonearm tube
                val armPath = Path().apply {
                    moveTo(pivot.x, 13.5f * uy)
                    lineTo(pivot.x, 27f * uy)
                    cubicTo(
                        pivot.x, 34f * uy,
                        92f * ux, 38f * uy,
                        91.2f * ux, 44.5f * uy
                    )
                    cubicTo(
                        90.6f * ux, 49.5f * uy,
                        89.2f * ux, 52f * uy,
                        pivot.x, 55f * uy
                    )
                }
                drawPath(
                    path = armPath,
                    color = Color.Black.copy(alpha = 0.6f),
                    style = Stroke(width = 3.2f * ux, cap = StrokeCap.Round)
                )
                drawPath(
                    path = armPath,
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFFD4D4D8), Color(0xFFFAFAFA), Color(0xFF71717A)),
                        startX = pivot.x - 2f * ux,
                        endX = pivot.x + 4f * ux
                    ),
                    style = Stroke(width = 2.1f * ux, cap = StrokeCap.Round)
                )

                // Pivot bearing cap
                drawCircle(color = Color(0xFFE4E4E7), radius = 2.7f * ux, center = pivot)
                drawCircle(
                    color = Color(0xFF18181B),
                    radius = 2.7f * ux,
                    center = pivot,
                    style = Stroke(width = 0.7f * ux)
                )

                // Angled carbon headshell & stylus LED
                val headshellPivot = Offset(pivot.x, 55f * uy)
                rotate(degrees = 12f, pivot = headshellPivot) {
                    drawLine(
                        color = Color(0xFFD4D4D8),
                        start = Offset(headshellPivot.x + 1.8f * ux, headshellPivot.y + 1.5f * uy),
                        end = Offset(headshellPivot.x + 5.2f * ux, headshellPivot.y + 0.2f * uy),
                        strokeWidth = 0.9f * ux,
                        cap = StrokeCap.Round
                    )
                    drawRoundRect(
                        color = Color(0xFF18141F),
                        topLeft = Offset(headshellPivot.x - 2.5f * ux, headshellPivot.y - 0.5f * uy),
                        size = Size(5f * ux, 8.6f * uy),
                        cornerRadius = CornerRadius(1.3f * ux, 1.3f * ux)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.30f),
                        topLeft = Offset(headshellPivot.x - 2.5f * ux, headshellPivot.y - 0.5f * uy),
                        size = Size(5f * ux, 8.6f * uy),
                        cornerRadius = CornerRadius(1.3f * ux, 1.3f * ux),
                        style = Stroke(width = 0.6f * ux)
                    )
                    drawCircle(
                        color = if (tonearmEngaged) NeonPinkSoft else Color(0xFF71717A),
                        radius = 1.35f * ux,
                        center = Offset(headshellPivot.x, headshellPivot.y + 6f * uy)
                    )
                }
            }
        }
    }
}


@Composable
internal fun VinylDisc(
    artworkUri: String?,
    isPlaying: Boolean,
    centerSize: Dp,
    modifier: Modifier = Modifier
) {
    var currentRotation by remember { mutableFloatStateOf(0f) }
    val rotation = remember { Animatable(currentRotation) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            rotation.snapTo(currentRotation)
            rotation.animateTo(
                targetValue = currentRotation + 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 14000, easing = LinearEasing)
                )
            ) {
                currentRotation = value % 360f
            }
        } else {
            rotation.stop()
            currentRotation = rotation.value % 360f
        }
    }

    Box(
        modifier = modifier
            .rotate(rotation.value)
            .clip(CircleShape)
            .background(Color(0xFF08070B))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2f
            val deadwaxR = maxR * 0.52f
            var r = deadwaxR + 4f
            while (r < maxR - 4f) {
                val isBandGap = (kotlin.math.abs(r - maxR * 0.70f) < 4f) ||
                    (kotlin.math.abs(r - maxR * 0.84f) < 4f)
                drawCircle(
                    color = if (isBandGap) Color(0xFF060508) else Color(0xFF1A1621),
                    radius = r,
                    style = Stroke(width = if (isBandGap) 2.5f else 1.4f)
                )
                r += 6f
            }
            // Glossy run-out deadwax zone around center label
            drawCircle(
                color = Color(0xFF0D0B12),
                radius = deadwaxR
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = deadwaxR,
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.sweepGradient(
                        listOf(
                            Color.Transparent,
                            NeonPinkText.copy(alpha = 0.22f),
                            Color.White.copy(alpha = 0.15f),
                            Color.Transparent,
                            Color.Transparent,
                            Color.White.copy(alpha = 0.14f),
                            NeonPink.copy(alpha = 0.18f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .size(centerSize)
                .clip(CircleShape)
                .border(3.dp, Color(0xFF191520), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            ArtworkImage(
                artworkUri = artworkUri,
                contentDescription = "Vinyl record center art",
                shape = CircleShape,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
            )
            // Machined metallic center spindle
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFFF4F4F5), Color(0xFFA1A1AA), Color(0xFF52525B))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF09060D))
                        .border(1.dp, NeonPinkSoft.copy(alpha = 0.45f), CircleShape)
                )
            }
        }
    }
}
