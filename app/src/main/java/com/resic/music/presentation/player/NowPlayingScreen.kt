package com.resic.music.presentation.player

import android.content.Context
import androidx.compose.animation.AnimatedContent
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch


internal val NeonPink = Color(0xFFFF2E93)
internal val NeonPinkSoft = Color(0xFFFF5CB8)
internal val NeonPinkText = Color(0xFFFF6EC7)
internal val NeonPinkInk = Color(0xFFFFFFFF)
internal val NeonGlassBg = Color(0x2BFF2E93)
internal val NeonGlassBorder = Color(0x66FF5CB8)
internal val GlassSurface = Color(0xFF140A20).copy(alpha = 0.56f)
internal val GlassBorder = Color.White.copy(alpha = 0.14f)

@HiltViewModel
class PlayerViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val playbackController: PlaybackController,
    private val settingsRepository: SettingsRepository,
    private val musicRepository: MusicRepository,
    private val lyricsRepository: LyricsRepository,
    private val audioOutputManager: AudioOutputManager
) : ViewModel() {
    val playbackState: StateFlow<PlaybackUiState> = playbackController.state
    val nowPlayingState: StateFlow<PlaybackUiState> = playbackController.state
        .map { it.copy(positionMs = 0L, durationMs = 0L) }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            playbackController.state.value.copy(positionMs = 0L, durationMs = 0L)
        )
    val playbackPositionMs: StateFlow<Long> = playbackController.state
        .map { it.positionMs }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            playbackController.state.value.positionMs
        )
    val playbackDurationMs: StateFlow<Long> = playbackController.state
        .map { it.durationMs }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            playbackController.state.value.durationMs
        )
    val youTubeCommands: SharedFlow<YouTubePlayerCommand> = playbackController.youTubeCommands
    val audioOutputState: StateFlow<AudioOutputUiState> = audioOutputManager.state
    val settings = settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
    val favoriteIds = musicRepository.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val playlists: StateFlow<List<Playlist>> = musicRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _lyrics = MutableStateFlow<SongLyrics?>(null)
    val lyrics: StateFlow<SongLyrics?> = _lyrics.asStateFlow()

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading.asStateFlow()

    private val _palette = MutableStateFlow(ArtworkColorExtractor.fallbackFor("resic"))
    val palette: StateFlow<ArtworkPalette> = _palette.asStateFlow()

    init {
        viewModelScope.launch {
            playbackState
                .map { it.currentSong }
                .distinctUntilChangedBy { it?.contentUri }
                .collectLatest { song ->
                    if (song == null) {
                        _lyrics.value = null
                        _lyricsLoading.value = false
                        _palette.value = ArtworkColorExtractor.fallbackFor("resic")
                    } else {
                        _palette.value = ArtworkColorExtractor.fallbackFor("${song.title} ${song.artist}")
                        launch {
                            _palette.value = ArtworkColorExtractor.extract(
                                context = appContext,
                                artworkUri = song.artworkUri,
                                seed = "${song.title} ${song.artist}"
                            )
                        }
                        fetchLyrics(song, forceRefresh = false)
                    }
                }
        }
    }

    private suspend fun fetchLyrics(song: Song, forceRefresh: Boolean) {
        _lyricsLoading.value = true
        _lyrics.value = runCatching {
            lyricsRepository.getLyricsForSong(song, forceRefresh = forceRefresh)
        }.getOrNull()
        _lyricsLoading.value = false
    }

    fun retryLyrics() {
        val song = playbackState.value.currentSong ?: return
        viewModelScope.launch {
            fetchLyrics(song, forceRefresh = true)
        }
    }

    fun refreshAudioDevices() = audioOutputManager.refresh()
    fun openSystemAudioSwitcher() = audioOutputManager.openSystemAudioSwitcher()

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

    fun onYouTubeStateChanged(videoId: String, ytStateCode: Int) =
        playbackController.onYouTubeStateChanged(videoId, ytStateCode)

    fun onYouTubeProgress(videoId: String, positionMs: Long, durationMs: Long) =
        playbackController.onYouTubeProgress(videoId, positionMs, durationMs)

    fun onYouTubeError(videoId: String, error: String? = null) =
        playbackController.onYouTubeError(videoId, error)

    fun clearPlaybackError() =
        playbackController.clearPlaybackError()

    fun pauseFromAudioFocus() =
        playbackController.pauseIfYouTube()
}

@Composable
fun NowPlayingScreen(
    activeTab: BottomTab = BottomTab.HOME,
    onClose: () -> Unit,
    onNavigateTab: (BottomTab) -> Unit = { onClose() },
    onOpenEqualizer: () -> Unit = {},
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val playback by viewModel.nowPlayingState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val lyricsLoading by viewModel.lyricsLoading.collectAsStateWithLifecycle()
    val palette by viewModel.palette.collectAsStateWithLifecycle()
    val audioOutput by viewModel.audioOutputState.collectAsStateWithLifecycle()
    val song = playback.currentSong ?: return

    LaunchedEffect(Unit) {
        viewModel.refreshAudioDevices()
    }

    val isFavorite = song.id in favoriteIds
    val layout = settings.nowPlayingLayout
    val fallbackPalette = remember(song.title, song.artist) {
        ArtworkColorExtractor.fallbackFor("${song.title} ${song.artist}")
    }
    val backdropPalette = if (settings.dynamicArtworkBackground) palette else fallbackPalette

    val outputButtonLabel = remember(audioOutput.activeDeviceName) {
        if (audioOutput.activeDeviceName.equals("This Device", ignoreCase = true) ||
            audioOutput.activeDeviceName.equals("This Phone", ignoreCase = true)
        ) {
            "Playing on This Device"
        } else {
            "Playing on ${audioOutput.activeDeviceName}"
        }
    }

    var showLayoutDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showMoreDialog by remember { mutableStateOf(false) }
    var showSongInfo by remember { mutableStateOf(false) }
    var showLyricsDialog by remember { mutableStateOf(false) }
    var showOutputDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF100C1C))
    ) {
        CinematicDynamicBackdrop(
            primaryColor = backdropPalette.primary,
            secondaryColor = backdropPalette.secondary,
            accentColor = backdropPalette.accent,
            animationsEnabled = settings.animationsEnabled
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize player",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                        letterSpacing = 1.4.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { showLayoutDialog = true }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ViewQuilt,
                            contentDescription = "Appearance mode",
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when (layout) {
                                NowPlayingLayout.CLASSIC -> "Classic"
                                NowPlayingLayout.VINYL -> "Vinyl"
                                NowPlayingLayout.FULLSCREEN -> "Fullscreen"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                    IconButton(onClick = { showMoreDialog = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.MoreHoriz,
                            contentDescription = "More options",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Center Stage: Mode 01 Classic Immersion, Mode 02 Vinyl Play, Mode 03 Full-Screen Dynamic
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                val artSize = min(maxWidth, (maxHeight - 16.dp).coerceAtLeast(160.dp))
                    .coerceAtMost(330.dp)
                val turntableWidth = min(
                    maxWidth,
                    (maxHeight - 96.dp).coerceAtLeast(180.dp)
                ).coerceAtMost(340.dp)

                AnimatedContent(
                    targetState = Pair(song.id, layout),
                    transitionSpec = {
                        fadeIn(tween(if (settings.animationsEnabled) 280 else 0)) togetherWith
                            fadeOut(tween(if (settings.animationsEnabled) 200 else 0))
                    },
                    label = "stageTransition"
                ) { _ ->
                    when (layout) {
                        NowPlayingLayout.CLASSIC -> {
                            val artShape = RoundedCornerShape(20.dp)
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                ArtworkImage(
                                    artworkUri = song.artworkUri,
                                    contentDescription = "${song.album} album cover",
                                    shape = artShape,
                                    modifier = Modifier
                                        .size(artSize)
                                        .shadow(
                                            elevation = 16.dp,
                                            shape = artShape,
                                            ambientColor = Color.Black.copy(alpha = 0.45f),
                                            spotColor = Color.Black.copy(alpha = 0.55f)
                                        )
                                )
                            }
                        }

                        NowPlayingLayout.VINYL -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(horizontal = 52.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = song.title,
                                            fontSize = 24.sp,
                                            lineHeight = 29.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                        Text(
                                            text = song.artist,
                                            fontSize = 14.sp,
                                            color = Color.White.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.toggleFavorite(song.id) },
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isFavorite) {
                                                Icons.Rounded.Favorite
                                            } else {
                                                Icons.Rounded.FavoriteBorder
                                            },
                                            contentDescription = if (isFavorite) {
                                                "Remove ${song.title} from favorites"
                                            } else {
                                                "Add ${song.title} to favorites"
                                            },
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                TurntableDeck(
                                    isPlaying = playback.isPlaying,
                                    tonearmEngaged = playback.isPlaying,
                                    animationsEnabled = settings.animationsEnabled,
                                    labelColor = backdropPalette.accent,
                                    deckWidth = turntableWidth
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { showLyricsDialog = true }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LyricsPreviewText(
                                        lyrics = lyrics,
                                        loading = lyricsLoading,
                                        positionMs = viewModel.playbackPositionMs,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "›",
                                        fontSize = 28.sp,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }

                        NowPlayingLayout.FULLSCREEN -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ArtworkImage(
                                        artworkUri = song.artworkUri,
                                        contentDescription = "${song.album} album cover",
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .size(52.dp)
                                            .shadow(8.dp, RoundedCornerShape(12.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.toggleFavorite(song.id) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isFavorite) {
                                                Icons.Rounded.Favorite
                                            } else {
                                                Icons.Rounded.FavoriteBorder
                                            },
                                            contentDescription = if (isFavorite) {
                                                "Remove ${song.title} from favorites"
                                            } else {
                                                "Add ${song.title} to favorites"
                                            },
                                            tint = Color.White,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = viewModel::retryLyrics,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = "Refresh lyrics",
                                            tint = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { showLyricsDialog = true },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.OpenInFull,
                                            contentDescription = "Expand lyrics",
                                            tint = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                FullscreenLyricsSpotlight(
                                    lyrics = lyrics,
                                    loading = lyricsLoading,
                                    positionMs = viewModel.playbackPositionMs,
                                    animationsEnabled = settings.animationsEnabled,
                                    onSeekMs = viewModel::seekTo,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (layout == NowPlayingLayout.CLASSIC) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                fontSize = 24.sp,
                                lineHeight = 29.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artist,
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleFavorite(song.id) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isFavorite) {
                                    Icons.Rounded.Favorite
                                } else {
                                    Icons.Rounded.FavoriteBorder
                                },
                                contentDescription = if (isFavorite) {
                                    "Remove ${song.title} from favorites"
                                } else {
                                    "Add ${song.title} to favorites"
                                },
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { showLyricsDialog = true }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FormatQuote,
                            contentDescription = "Open synchronized lyrics",
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(18.dp)
                        )
                        LyricsPreviewText(
                            lyrics = lyrics,
                            loading = lyricsLoading,
                            positionMs = viewModel.playbackPositionMs,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "›",
                            fontSize = 26.sp,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }

                NowPlayingProgressControls(
                    positionMs = viewModel.playbackPositionMs,
                    durationMs = viewModel.playbackDurationMs,
                    onSeekMs = viewModel::seekTo
                )

                NowPlayingControls(
                    isPlaying = playback.isPlaying,
                    shuffleEnabled = playback.shuffleEnabled,
                    repeatMode = playback.repeatMode,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onPrevious = viewModel::previous,
                    onTogglePlay = viewModel::togglePlayPause,
                    onNext = viewModel::next,
                    onCycleRepeat = viewModel::cycleRepeat
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            viewModel.refreshAudioDevices()
                            showOutputDialog = true
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (audioOutput.devices.any { it.isExternal }) {
                            Icons.Rounded.Headphones
                        } else {
                            Icons.Rounded.Speaker
                        },
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = outputButtonLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FloatingPlayerBottomNav(
                    activeTab = activeTab,
                    onHome = { onNavigateTab(BottomTab.HOME) },
                    onPlaylists = { onNavigateTab(BottomTab.LIBRARY) },
                    onLibrary = { onNavigateTab(BottomTab.LOCAL) },
                    onSearch = { onNavigateTab(BottomTab.SEARCH) }
                )
            }
        }
    }

    // Dedicated Full Synchronized Lyrics Modal
    if (showLyricsDialog) {
        Dialog(
            onDismissRequest = { showLyricsDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 420.dp, max = 640.dp)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF0C0514))
                    .border(1.dp, GlassBorder, RoundedCornerShape(28.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ArtworkImage(
                            artworkUri = song.artworkUri,
                            contentDescription = song.album,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(44.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    lyrics?.syncedLines?.isNotEmpty() == true -> "${song.artist} · Tap any line to seek"
                                    !lyrics?.plainLyrics.isNullOrBlank() -> "${song.artist} · Lyrics"
                                    else -> song.artist
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonPinkText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = viewModel::retryLyrics, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reload lyrics", tint = Color(0xFFD4D4D8))
                        }
                        IconButton(onClick = { showLyricsDialog = false }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close lyrics", tint = Color(0xFFD4D4D8))
                        }
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    LyricsStageContent(
                        lyrics = lyrics,
                        loading = lyricsLoading,
                        positionMs = viewModel.playbackPositionMs,
                        animateScroll = settings.animationsEnabled,
                        onSeekMs = viewModel::seekTo,
                        onRetry = viewModel::retryLyrics
                    )
                }
            }
        }
    }

    // Real Connected Audio Output Devices Dialog
    if (showOutputDialog) {
        Dialog(onDismissRequest = { showOutputDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF0C0514))
                    .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Headphones, contentDescription = null, tint = NeonPinkText, modifier = Modifier.size(20.dp))
                        Text("Audio Output", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    IconButton(onClick = { showOutputDialog = false }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFD4D4D8))
                    }
                }

                audioOutput.devices.forEach { dev ->
                    val isActive = dev.name == audioOutput.activeDeviceName
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isActive) NeonGlassBg else Color.White.copy(alpha = 0.04f))
                            .border(
                                1.dp,
                                if (isActive) NeonGlassBorder else Color.White.copy(alpha = 0.10f),
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (dev.isExternal) Icons.Rounded.Headphones else Icons.Rounded.Speaker,
                                contentDescription = null,
                                tint = if (isActive) NeonPinkText else Color(0xFFA1A1AA),
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(dev.name, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(dev.typeLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFFA1A1AA))
                            }
                        }
                        if (isActive) {
                            Icon(Icons.Rounded.Check, contentDescription = "Active", tint = NeonPinkText, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NeonPink)
                        .clickable {
                            showOutputDialog = false
                            viewModel.openSystemAudioSwitcher()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Cast, contentDescription = null, tint = NeonPinkInk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Switch System Output", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = NeonPinkInk)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GlassSurface)
                        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            showOutputDialog = false
                            onOpenEqualizer()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = NeonPinkText, modifier = Modifier.size(18.dp))
                        Text("Open 5-Band Equalizer", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color(0xFFA1A1AA), modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    // 3-Mode Appearance Selector Dialog
    if (showLayoutDialog) {
        var selected by remember { mutableStateOf(settings.nowPlayingLayout) }
        Dialog(
            onDismissRequest = { showLayoutDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF0C0514))
                    .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Player Appearance",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Switch modes smoothly without interrupting playback",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA1A1AA)
                        )
                    }
                    IconButton(onClick = { showLayoutDialog = false }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFD4D4D8))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val options = listOf(
                        Triple(NowPlayingLayout.CLASSIC, "Classic Immersion", "Art & rail"),
                        Triple(NowPlayingLayout.VINYL, "Vinyl Play", "Plinth & tonearm"),
                        Triple(NowPlayingLayout.FULLSCREEN, "Full-Screen Dynamic", "Lyrics & city")
                    )
                    options.forEach { (itemLayout, title, desc) ->
                        val isSel = selected == itemLayout
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSel) NeonGlassBg else Color.White.copy(alpha = 0.03f))
                                .border(
                                    1.dp,
                                    if (isSel) NeonGlassBorder else Color.White.copy(alpha = 0.10f),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { selected = itemLayout }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF06020B))
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                when (itemLayout) {
                                    NowPlayingLayout.CLASSIC -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                                ArtworkImage(
                                                    artworkUri = song.artworkUri,
                                                    contentDescription = "",
                                                    shape = RoundedCornerShape(6.dp),
                                                    modifier = Modifier.size(36.dp)
                                                )
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
                                                Box(Modifier.size(7.dp).clip(CircleShape).background(NeonPink))
                                                Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
                                            }
                                        }
                                    }
                                    NowPlayingLayout.VINYL -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp, 42.dp)
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(Color(0xFF140B1F))
                                                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(9.dp))
                                                    .padding(4.dp),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF09080C))
                                                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    ArtworkImage(
                                                        artworkUri = song.artworkUri,
                                                        contentDescription = "",
                                                        shape = CircleShape,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(top = 2.dp, end = 2.dp)
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFFD4D4D8))
                                                )
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.45f)))
                                                Box(Modifier.size(8.dp).clip(CircleShape).background(NeonPink))
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.45f)))
                                            }
                                        }
                                    }
                                    NowPlayingLayout.FULLSCREEN -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color(0xFF421048), Color(0xFF0A0314))
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(0.75f)
                                                        .height(26.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color.White.copy(alpha = 0.14f))
                                                        .border(1.dp, NeonGlassBorder, RoundedCornerShape(6.dp))
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.7f)))
                                                    Box(Modifier.size(10.dp).clip(CircleShape).background(NeonPink))
                                                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.7f)))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(desc, style = MaterialTheme.typography.labelSmall, color = Color(0xFFA1A1AA), maxLines = 1)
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
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(NeonPink)
                            .clickable {
                                viewModel.applyLayout(selected)
                                showLayoutDialog = false
                            }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Apply", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = NeonPinkInk)
                    }
                }
            }
        }
    }

    // Queue Modal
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
                    .background(Color(0xFF0C0514))
                    .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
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
                    itemsIndexed(
                        items = playback.queue,
                        key = { index, queuedSong -> "${queuedSong.id}:$index" },
                        contentType = { _, _ -> "queued-song" }
                    ) { idx, qSong ->
                        val active = idx == playback.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) NeonGlassBg else Color.Transparent)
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
                                    color = if (active) NeonPinkText else Color.White,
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

    // Track & Navigation More Options Modal
    if (showMoreDialog) {
        Dialog(onDismissRequest = { showMoreDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF0C0514))
                    .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("More Options", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    IconButton(onClick = { showMoreDialog = false }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFD4D4D8))
                    }
                }
                MoreActionRow(
                    icon = Icons.Rounded.QueueMusic,
                    label = "Up Next Queue (${playback.queue.size})",
                    onClick = {
                        showMoreDialog = false
                        showQueueDialog = true
                    }
                )
                MoreActionRow(
                    icon = Icons.Rounded.Info,
                    label = "Audio File Information",
                    onClick = {
                        showMoreDialog = false
                        showSongInfo = true
                    }
                )
                MoreActionRow(
                    icon = Icons.Rounded.Tune,
                    label = "Equalizer & Audio DSP",
                    onClick = {
                        showMoreDialog = false
                        onOpenEqualizer()
                    }
                )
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
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = NeonPinkText, modifier = Modifier.size(16.dp))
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
