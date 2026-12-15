package com.resic.music.presentation.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.resic.music.domain.model.NowPlayingLayout
import com.resic.music.domain.model.RepeatModeSetting
import com.resic.music.domain.repository.SettingsRepository
import com.resic.music.presentation.components.ArtworkImage
import com.resic.music.presentation.theme.glassPanel
import com.resic.music.service.PlaybackController
import com.resic.music.service.PlaybackUiState
import com.resic.music.utils.TimeFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playbackController: PlaybackController,
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    val playbackState: StateFlow<PlaybackUiState> = playbackController.state
    val settings = settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.resic.music.domain.model.AppSettings())

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun next() = playbackController.next()
    fun previous() = playbackController.previous()
    fun seekTo(ms: Long) = playbackController.seekTo(ms)
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeat() = playbackController.cycleRepeat()

    fun applyLayout(layout: NowPlayingLayout) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(nowPlayingLayout = layout) }
        }
    }
}

@Composable
fun NowPlayingScreen(
    onClose: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val playback by viewModel.playbackState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val song = playback.currentSong ?: return

    var showLayoutDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (settings.nowPlayingLayout == NowPlayingLayout.POSTER) {
            ArtworkImage(
                artworkUri = song.artworkUri,
                contentDescription = song.album,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(0.45f), Color.Black.copy(0.92f))
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.glassPanel(CircleShape, 0.1f)) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White)
                }
                Text(song.album, color = Color(0xFFD4D4D8), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { showLayoutDialog = true }, modifier = Modifier.glassPanel(CircleShape, 0.1f)) {
                    Icon(Icons.Rounded.ViewQuilt, contentDescription = "Select Layout", tint = Color.White)
                }
            }

            when (settings.nowPlayingLayout) {
                NowPlayingLayout.DEFAULT -> {
                    ArtworkImage(
                        artworkUri = song.artworkUri,
                        contentDescription = song.album,
                        modifier = Modifier
                            .size(300.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(28.dp))
                    )
                }
                NowPlayingLayout.VINYL -> {
                    VinylDisc(
                        artworkUri = song.artworkUri,
                        isPlaying = playback.isPlaying,
                        modifier = Modifier
                            .size(290.dp)
                            .align(Alignment.CenterHorizontally)
                    )
                }
                NowPlayingLayout.POSTER -> {
                    Spacer(Modifier.weight(1f))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD4D4D8),
                    maxLines = 1
                )

                val totalMs = playback.durationMs.coerceAtLeast(1L)
                Slider(
                    value = (playback.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac -> viewModel.seekTo((frac * totalMs).toLong()) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(TimeFormatter.formatMs(playback.positionMs), color = Color(0xFFA1A1AA))
                    Text(TimeFormatter.formatMs(playback.durationMs), color = Color(0xFFA1A1AA))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = viewModel::toggleShuffle) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playback.shuffleEnabled) MaterialTheme.colorScheme.primary else Color(0xFFA1A1AA)
                        )
                    }
                    IconButton(onClick = viewModel::previous) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White)
                    }
                    IconButton(
                        onClick = viewModel::togglePlayPause,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    ) {
                        Icon(
                            if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = Color.Black,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    IconButton(onClick = viewModel::next) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                    }
                    IconButton(onClick = viewModel::cycleRepeat) {
                        Icon(
                            if (playback.repeatMode == RepeatModeSetting.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Repeat",
                            tint = if (playback.repeatMode != RepeatModeSetting.OFF) MaterialTheme.colorScheme.primary else Color(0xFFA1A1AA)
                        )
                    }
                }
            }
        }
    }

    if (showLayoutDialog) {
        var selected by remember { mutableStateOf(settings.nowPlayingLayout) }
        AlertDialog(
            onDismissRequest = { showLayoutDialog = false },
            title = { Text("Now Playing Layout") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NowPlayingLayout.entries.forEach { layout ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected == layout) Color.White.copy(alpha = 0.14f)
                                    else Color.White.copy(alpha = 0.04f)
                                )
                                .clickable { selected = layout }
                                .padding(12.dp)
                        ) {
                            Text(layout.name.lowercase().replaceFirstChar { it.uppercase() }, color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.applyLayout(selected)
                    showLayoutDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showLayoutDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VinylDisc(
    artworkUri: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    var currentRotation by remember { mutableFloatStateOf(0f) }
    val rotation = remember { Animatable(currentRotation) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            rotation.animateTo(
                targetValue = currentRotation + 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 12000, easing = LinearEasing)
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
            .background(Color(0xFF09090B))
            .border(2.dp, Color.White.copy(alpha = 0.15f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        ArtworkImage(
            artworkUri = artworkUri,
            contentDescription = "Vinyl record center art",
            modifier = Modifier
                .size(124.dp)
                .clip(CircleShape)
        )
    }
}
