package com.resic.music.presentation.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewQuilt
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.resic.music.domain.repository.MusicRepository
import com.resic.music.domain.repository.SettingsRepository
import com.resic.music.presentation.components.ArtworkImage
import com.resic.music.presentation.components.ReSicAccentPillButton
import com.resic.music.presentation.components.ReSicGlassPillButton
import com.resic.music.presentation.components.ReSicSongInfoDialog
import com.resic.music.presentation.theme.MonoTextStyle
import com.resic.music.presentation.theme.ReSicThemeTokens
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
    private val settingsRepository: SettingsRepository,
    private val musicRepository: MusicRepository
) : ViewModel() {
    val playbackState: StateFlow<PlaybackUiState> = playbackController.state
    val settings = settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
    val favoriteIds = musicRepository.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val playlists: StateFlow<List<Playlist>> = musicRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun next() = playbackController.next()
    fun previous() = playbackController.previous()
    fun seekTo(ms: Long) = playbackController.seekTo(ms)
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeat() = playbackController.cycleRepeat()

    fun playAtIndex(index: Int) {
        val queue = playbackState.value.queue
        if (index in queue.indices) {
            playbackController.playQueue(queue, index)
        }
    }

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch { musicRepository.toggleFavorite(songId) }
    }

    fun addToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { musicRepository.addSongToPlaylist(playlistId, songId) }
    }

    fun applyLayout(layout: NowPlayingLayout) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(nowPlayingLayout = layout) }
        }
    }
}

@Composable
fun NowPlayingScreen(
    onClose: () -> Unit,
    onOpenEqualizer: () -> Unit = {},
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val playback by viewModel.playbackState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val song = playback.currentSong ?: return

    val accent = ReSicThemeTokens.accent
    val isFavorite = song.id in favoriteIds
    val formatLabel = song.mimeType.substringAfter('/').uppercase().ifBlank { "AUDIO" }

    var showLayoutDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showMoreDialog by remember { mutableStateOf(false) }
    var showSongInfo by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Dynamic Artwork Backdrop
        if (settings.nowPlayingLayout == NowPlayingLayout.POSTER) {
            ArtworkImage(
                artworkUri = song.artworkUri,
                contentDescription = song.album,
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.55f),
                                Color.Black
                            )
                        )
                    )
            )
        } else if (settings.dynamicArtworkBackground) {
            ArtworkImage(
                artworkUri = song.artworkUri,
                contentDescription = "",
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.28f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.84f),
                                Color.Black
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Chrome
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Now Playing",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA1A1AA)
                    )
                    Text(
                        text = song.album,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFE4E4E7),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { showLayoutDialog = true }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ViewQuilt,
                            contentDescription = "Choose Now Playing Layout",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Layout",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { showMoreDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = "Track options", tint = Color.White)
                    }
                }
            }

            // Center Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                when (settings.nowPlayingLayout) {
                    NowPlayingLayout.DEFAULT -> {
                        ArtworkImage(
                            artworkUri = song.artworkUri,
                            contentDescription = song.album,
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier
                                .size(300.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(28.dp))
                        )
                    }
                    NowPlayingLayout.VINYL -> {
                        VinylDisc(
                            artworkUri = song.artworkUri,
                            isPlaying = playback.isPlaying && settings.animationsEnabled,
                            modifier = Modifier.size(292.dp)
                        )
                    }
                    NowPlayingLayout.POSTER -> {
                        Spacer(Modifier.fillMaxSize())
                    }
                }
            }

            // Song Metadata, Slider, Transport & Utilities
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${song.artist} · $formatLabel",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD4D4D8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isFavorite) Color(0x26F43F5E) else Color.White.copy(alpha = 0.08f)
                            )
                            .clickable { viewModel.toggleFavorite(song.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Toggle Favorite",
                            tint = if (isFavorite) Color(0xFFFB7185) else Color(0xFFD4D4D8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Crisp white Seek Slider
                Column {
                    val totalMs = playback.durationMs.coerceAtLeast(1L)
                    Slider(
                        value = (playback.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac -> viewModel.seekTo((frac * totalMs).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.20f)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = TimeFormatter.formatMs(playback.positionMs),
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            color = Color(0xFFA1A1AA)
                        )
                        Text(
                            text = TimeFormatter.formatMs(playback.durationMs),
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            color = Color(0xFFA1A1AA)
                        )
                    }
                }

                // Primary Transport Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.nowPlayingLayout != NowPlayingLayout.POSTER) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (playback.shuffleEnabled) Color.White.copy(alpha = 0.10f) else Color.Transparent
                                )
                                .clickable(onClick = viewModel::toggleShuffle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playback.shuffleEnabled) accent.highlight else Color(0xFFA1A1AA),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.size(44.dp))
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = viewModel::previous, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = viewModel::togglePlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play or Pause",
                                tint = Color.Black,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        IconButton(onClick = viewModel::next, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    if (settings.nowPlayingLayout != NowPlayingLayout.POSTER) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (playback.repeatMode != RepeatModeSetting.OFF) Color.White.copy(alpha = 0.10f) else Color.Transparent
                                )
                                .clickable(onClick = viewModel::cycleRepeat),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (playback.repeatMode == RepeatModeSetting.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = "Repeat",
                                tint = if (playback.repeatMode != RepeatModeSetting.OFF) accent.highlight else Color(0xFFA1A1AA),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.size(44.dp))
                    }
                }

                // Bottom Utility Row
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenEqualizer)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = Color(0xFFD4D4D8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Equalizer",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFD4D4D8)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showQueueDialog = true }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = Color(0xFFD4D4D8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Queue (${playback.queue.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFD4D4D8)
                        )
                    }
                }
            }
        }
    }

    // Web-matched Layout Selector Modal with Miniature Previews & Apply
    if (showLayoutDialog) {
        var selected by remember { mutableStateOf(settings.nowPlayingLayout) }
        Dialog(
            onDismissRequest = { showLayoutDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF09090B))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Now Playing Layout",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Choose your preferred presentation and tap Apply",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA1A1AA)
                        )
                    }
                    IconButton(onClick = { showLayoutDialog = false }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFD4D4D8))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val options = listOf(
                        Triple(NowPlayingLayout.DEFAULT, "Default", "Crisp studio art"),
                        Triple(NowPlayingLayout.VINYL, "Vinyl", "Spinning platter"),
                        Triple(NowPlayingLayout.POSTER, "Poster", "Full-bleed art")
                    )
                    options.forEach { (layout, title, desc) ->
                        val isSel = selected == layout
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isSel) Color.White.copy(alpha = 0.10f)
                                    else Color.White.copy(alpha = 0.03f)
                                )
                                .border(
                                    1.dp,
                                    if (isSel) accent.softBorder else Color.White.copy(alpha = 0.10f),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { selected = layout }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(84.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black)
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                when (layout) {
                                    NowPlayingLayout.DEFAULT -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            ArtworkImage(
                                                artworkUri = song.artworkUri,
                                                contentDescription = "",
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.size(38.dp)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .width(34.dp)
                                                    .height(4.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.7f))
                                            )
                                        }
                                    }
                                    NowPlayingLayout.VINYL -> {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF18181B))
                                                .border(2.dp, Color(0xFF52525B), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ArtworkImage(
                                                artworkUri = song.artworkUri,
                                                contentDescription = "",
                                                shape = CircleShape,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    NowPlayingLayout.POSTER -> {
                                        ArtworkImage(
                                            artworkUri = song.artworkUri,
                                            contentDescription = "",
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .alpha(0.75f)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA1A1AA),
                                maxLines = 2
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    ReSicGlassPillButton(
                        text = "Cancel",
                        shape = RoundedCornerShape(12.dp),
                        onClick = { showLayoutDialog = false },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    ReSicAccentPillButton(
                        text = "Apply",
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            viewModel.applyLayout(selected)
                            showLayoutDialog = false
                        },
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    // Queue Drawer Modal
    if (showQueueDialog) {
        Dialog(
            onDismissRequest = { showQueueDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF09090B))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Up Next · ${playback.queue.size} songs",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    IconButton(onClick = { showQueueDialog = false }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close queue", tint = Color(0xFFD4D4D8))
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    itemsIndexed(playback.queue) { idx, qSong ->
                        val active = idx == playback.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) Color.White.copy(alpha = 0.07f) else Color.Transparent)
                                .clickable {
                                    viewModel.playAtIndex(idx)
                                    showQueueDialog = false
                                }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkImage(
                                artworkUri = qSong.artworkUri,
                                contentDescription = qSong.album,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = qSong.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (active) accent.highlight else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = qSong.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFA1A1AA),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    }
                }
            }
        }
    }

    // Track Options Modal
    if (showMoreDialog) {
        Dialog(onDismissRequest = { showMoreDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF09090B))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Track Options", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    IconButton(onClick = { showMoreDialog = false }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFD4D4D8))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .clickable {
                            showMoreDialog = false
                            showSongInfo = true
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = Color(0xFFA1A1AA), modifier = Modifier.size(18.dp))
                    Text("Audio File Information", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
                if (playlists.isNotEmpty()) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    Text("Add to Playlist", style = MaterialTheme.typography.labelMedium, color = Color(0xFFA1A1AA))
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.addToPlaylist(pl.id, song.id)
                                    showMoreDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color(0xFFA1A1AA), modifier = Modifier.size(16.dp))
                            Text(pl.name, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE4E4E7))
                        }
                    }
                }
            }
        }
    }

    if (showSongInfo) {
        ReSicSongInfoDialog(song = song, onClose = { showSongInfo = false })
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
            .background(Color(0xFF09090B))
            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2f
            var r = maxR * 0.48f
            while (r < maxR - 4f) {
                drawCircle(
                    color = Color(0xFF1A1A20),
                    radius = r,
                    style = Stroke(width = 1.5f)
                )
                r += 7f
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.sweepGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.10f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .size(124.dp)
                .clip(CircleShape)
                .border(4.dp, Color(0xFF18181B), CircleShape),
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
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
            )
        }
    }
}
