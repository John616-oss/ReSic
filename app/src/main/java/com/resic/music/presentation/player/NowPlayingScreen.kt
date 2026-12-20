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
    val playback by viewModel.playbackState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val lyrics by viewModel.lyrics.collectAsState()
    val lyricsLoading by viewModel.lyricsLoading.collectAsState()
    val palette by viewModel.palette.collectAsState()
    val audioOutput by viewModel.audioOutputState.collectAsState()
    val song = playback.currentSong ?: return

    LaunchedEffect(Unit) {
        viewModel.refreshAudioDevices()
    }

    val isFavorite = song.id in favoriteIds
    val layout = settings.nowPlayingLayout
    val usesSideRail = layout == NowPlayingLayout.CLASSIC
    val showInlineLyricStrip = layout == NowPlayingLayout.CLASSIC || layout == NowPlayingLayout.VINYL

    val animatedPrimaryBg by animateColorAsState(
        targetValue = palette.primary,
        animationSpec = tween(durationMillis = if (settings.animationsEnabled) 650 else 0),
        label = "primaryBg"
    )
    val animatedSecondaryBg by animateColorAsState(
        targetValue = palette.secondary,
        animationSpec = tween(durationMillis = if (settings.animationsEnabled) 650 else 0),
        label = "secondaryBg"
    )

    val activeLyricIndex = remember(lyrics, playback.positionMs) {
        val synced = lyrics?.syncedLines.orEmpty()
        if (synced.isEmpty()) -1 else LrcParser.findActiveIndex(synced, playback.positionMs)
    }

    val inlineLyricPreview = remember(lyricsLoading, lyrics, activeLyricIndex) {
        when {
            lyricsLoading -> "Syncing lyrics..."
            lyrics == null -> "Tap to open lyrics"
            lyrics!!.syncedLines.isNotEmpty() -> {
                lyrics!!.syncedLines.getOrNull(activeLyricIndex)?.text
                    ?: lyrics!!.syncedLines.first().text
            }
            lyrics!!.instrumental -> "Instrumental track"
            !lyrics!!.plainLyrics.isNullOrBlank() -> {
                lyrics!!.plainLyrics!!.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
                    ?: "View synchronized lyrics"
            }
            else -> "Lyrics unavailable for this track"
        }
    }

    val sourceLabel = remember(song) {
        if (song.isYouTubeUri()) {
            "YouTube Music · Streaming"
        } else {
            val fmt = song.mimeType.substringAfter('/').uppercase().ifBlank { "AUDIO" }
            "Local Device · $fmt"
        }
    }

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
            .background(Color(0xFF040208))
    ) {
        // Full-Screen Dynamic / Artwork Atmospheric Backdrop (Moon, Cityscape, Sakura, Blurred Art)
        CinematicDynamicBackdrop(
            artworkUri = song.artworkUri,
            primaryColor = animatedPrimaryBg,
            secondaryColor = animatedSecondaryBg,
            layout = layout,
            dynamicArtworkBackground = settings.dynamicArtworkBackground,
            animationsEnabled = settings.animationsEnabled
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Transparent Floating Header with ReSic Logo, App Name, Minimize, Appearance & More
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ScaleGlassCircleButton(
                        size = 42.dp,
                        background = GlassSurface,
                        border = GlassBorder,
                        onClick = onClose
                    ) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize player",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    ReSicLogoHeader()
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clip(CircleShape)
                            .background(GlassSurface)
                            .border(1.dp, GlassBorder, CircleShape)
                            .clickable { showLayoutDialog = true }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ViewQuilt,
                            contentDescription = "Appearance mode",
                            tint = NeonPinkText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when (layout) {
                                NowPlayingLayout.CLASSIC -> "Classic"
                                NowPlayingLayout.VINYL -> "Vinyl"
                                NowPlayingLayout.FULLSCREEN -> "Dynamic"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                    ScaleGlassCircleButton(
                        size = 42.dp,
                        background = GlassSurface,
                        border = GlassBorder,
                        onClick = { showMoreDialog = true }
                    ) {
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
                val railReserve = 66.dp
                val artSize = min(
                    if (usesSideRail) (maxWidth - railReserve).coerceAtLeast(160.dp) else maxWidth,
                    (maxHeight - 24.dp).coerceAtLeast(160.dp)
                ).coerceAtMost(300.dp)
                val turntableWidth = min(maxWidth, (maxHeight * 1.04f)).coerceAtMost(326.dp)

                AnimatedContent(
                    targetState = Pair(song.id, layout),
                    transitionSpec = {
                        fadeIn(tween(if (settings.animationsEnabled) 280 else 0)) togetherWith
                            fadeOut(tween(if (settings.animationsEnabled) 200 else 0))
                    },
                    label = "stageTransition"
                ) { _ ->
                    when (layout) {
                        // MODE 01 – CLASSIC IMMERSION
                        NowPlayingLayout.CLASSIC -> {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AlbumArtWithReflection(
                                        artworkUri = song.artworkUri,
                                        album = song.album,
                                        artSize = artSize,
                                        glowColor = animatedPrimaryBg
                                    )
                                }
                                VerticalGlassControlRail(
                                    isPlaying = playback.isPlaying,
                                    isFavorite = isFavorite,
                                    onToggleFavorite = { viewModel.toggleFavorite(song.id) },
                                    onPrev = viewModel::previous,
                                    onTogglePlay = viewModel::togglePlayPause,
                                    onNext = viewModel::next
                                )
                            }
                        }

                        // MODE 02 – VINYL PLAY (Centered Audiophile Turntable Plinth)
                        NowPlayingLayout.VINYL -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                TurntableDeck(
                                    artworkUri = song.artworkUri,
                                    isPlaying = playback.isPlaying && settings.animationsEnabled,
                                    tonearmEngaged = playback.isPlaying,
                                    animationsEnabled = settings.animationsEnabled,
                                    glowColor = animatedPrimaryBg,
                                    secondaryGlowColor = animatedSecondaryBg,
                                    deckWidth = turntableWidth
                                )
                            }
                        }

                        // MODE 03 – FULL-SCREEN DYNAMIC
                        // Compact Artwork Pill + Floating Glassmorphism Lyrics Panel with Live Visualizer
                        NowPlayingLayout.FULLSCREEN -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Compact Album Art Badge + Visualizer Status Row
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(GlassSurface)
                                        .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ArtworkImage(
                                        artworkUri = song.artworkUri,
                                        contentDescription = song.album,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .size(54.dp)
                                            .shadow(14.dp, RoundedCornerShape(12.dp), ambientColor = NeonPink, spotColor = NeonPink)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.album,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = sourceLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NeonPinkText.copy(alpha = 0.90f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    AudioReactiveVisualizer(
                                        isPlaying = playback.isPlaying,
                                        animationsEnabled = settings.animationsEnabled
                                    )
                                }

                                // Floating Glassmorphism Synchronized Lyrics Panel
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(Color(0xFF12071F).copy(alpha = 0.56f))
                                        .border(1.dp, NeonGlassBorder.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.FormatQuote,
                                                contentDescription = null,
                                                tint = NeonPinkText,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Synchronized Lyrics",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color(0xFFF5D0FE)
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            IconButton(
                                                onClick = viewModel::retryLyrics,
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Refresh,
                                                    contentDescription = "Refresh lyrics",
                                                    tint = Color(0xFFD4D4D8),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { showLyricsDialog = true },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.OpenInFull,
                                                    contentDescription = "Expand lyrics",
                                                    tint = NeonPinkText,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(
                                        color = Color.White.copy(alpha = 0.08f),
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )

                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        LyricsStageContent(
                                            lyrics = lyrics,
                                            loading = lyricsLoading,
                                            activeIndex = activeLyricIndex,
                                            animateScroll = settings.animationsEnabled,
                                            onSeekMs = viewModel::seekTo,
                                            onRetry = viewModel::retryLyrics
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Lower Section: Song Info, Optional Classic/Vinyl Lyrics Strip, Progress, 5 Controls, Audio Output & Floating Nav
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Song Title (White), Artist Name (Neon Pink), Music Source Indicator, Favorite & More
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = NeonPinkText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$sourceLabel · ${song.album}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFC4B5FD).copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!usesSideRail) {
                        Spacer(Modifier.width(10.dp))
                        ScaleGlassCircleButton(
                            size = 44.dp,
                            background = if (isFavorite) NeonGlassBg else GlassSurface,
                            border = if (isFavorite) NeonGlassBorder else GlassBorder,
                            onClick = { viewModel.toggleFavorite(song.id) }
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) NeonPinkText else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Classic & Vinyl modes show compact synced lyric preview bar above progress
                if (showInlineLyricStrip) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(GlassSurface)
                            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                            .clickable { showLyricsDialog = true }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FormatQuote,
                            contentDescription = "Lyrics",
                            tint = if (activeLyricIndex >= 0) NeonPinkText else Color(0xFFA1A1AA),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = inlineLyricPreview,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (activeLyricIndex >= 0) Color(0xFFFFE4F3) else Color(0xFFD4D4D8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        AudioReactiveVisualizer(
                            isPlaying = playback.isPlaying,
                            animationsEnabled = settings.animationsEnabled
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open full lyrics",
                            tint = NeonPinkText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Seekable Progress Bar + Current & Total Timestamps
                Column {
                    val totalMs = playback.durationMs.coerceAtLeast(1L)
                    Slider(
                        value = (playback.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac -> viewModel.seekTo((frac * totalMs).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = NeonPinkSoft,
                            activeTrackColor = NeonPink,
                            inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                        ),
                        modifier = Modifier.height(24.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = TimeFormatter.formatMs(playback.positionMs),
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            color = Color(0xFFD4D4D8)
                        )
                        if (usesSideRail) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (playback.shuffleEnabled) NeonGlassBg else Color.Transparent)
                                        .clickable(onClick = viewModel::toggleShuffle),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = if (playback.shuffleEnabled) NeonPinkText else Color(0xFFA1A1AA),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (playback.repeatMode != RepeatModeSetting.OFF) NeonGlassBg
                                            else Color.Transparent
                                        )
                                        .clickable(onClick = viewModel::cycleRepeat),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (playback.repeatMode == RepeatModeSetting.ONE) Icons.Rounded.RepeatOne
                                        else Icons.Rounded.Repeat,
                                        contentDescription = "Repeat",
                                        tint = if (playback.repeatMode != RepeatModeSetting.OFF) NeonPinkText else Color(0xFFA1A1AA),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = TimeFormatter.formatMs(playback.durationMs),
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            color = Color(0xFFD4D4D8)
                        )
                    }
                }

                // 5 Circular Glass Playback Controls (Shuffle · Previous · Glowing Play/Pause · Next · Repeat)
                if (!usesSideRail) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ScaleGlassCircleButton(
                            size = 44.dp,
                            background = if (playback.shuffleEnabled) NeonGlassBg else GlassSurface,
                            border = if (playback.shuffleEnabled) NeonGlassBorder else GlassBorder,
                            onClick = viewModel::toggleShuffle
                        ) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playback.shuffleEnabled) NeonPinkText else Color(0xFFD4D4D8),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        ScaleGlassCircleButton(
                            size = 48.dp,
                            background = GlassSurface,
                            border = GlassBorder,
                            onClick = viewModel::previous
                        ) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                                tint = NeonPinkText,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .shadow(
                                    elevation = if (playback.isPlaying) 20.dp else 10.dp,
                                    shape = CircleShape,
                                    ambientColor = NeonPink,
                                    spotColor = NeonPink
                                )
                        ) {
                            ScaleGlassCircleButton(
                                size = 64.dp,
                                background = NeonPink,
                                border = NeonPinkSoft,
                                onClick = viewModel::togglePlayPause
                            ) {
                                Icon(
                                    if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                    tint = NeonPinkInk,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        ScaleGlassCircleButton(
                            size = 48.dp,
                            background = GlassSurface,
                            border = GlassBorder,
                            onClick = viewModel::next
                        ) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                tint = NeonPinkText,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        ScaleGlassCircleButton(
                            size = 44.dp,
                            background = if (playback.repeatMode != RepeatModeSetting.OFF) NeonGlassBg else GlassSurface,
                            border = if (playback.repeatMode != RepeatModeSetting.OFF) NeonGlassBorder else GlassBorder,
                            onClick = viewModel::cycleRepeat
                        ) {
                            Icon(
                                if (playback.repeatMode == RepeatModeSetting.ONE) Icons.Rounded.RepeatOne
                                else Icons.Rounded.Repeat,
                                contentDescription = "Repeat",
                                tint = if (playback.repeatMode != RepeatModeSetting.OFF) NeonPinkText else Color(0xFFD4D4D8),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Compact Centered Audio Output Button (NO bottom volume slider!)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(CircleShape)
                            .background(GlassSurface)
                            .border(
                                1.dp,
                                if (audioOutput.devices.any { it.isExternal }) NeonGlassBorder else GlassBorder,
                                CircleShape
                            )
                            .clickable {
                                viewModel.refreshAudioDevices()
                                showOutputDialog = true
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (audioOutput.devices.any { it.isExternal }) Icons.Rounded.Headphones else Icons.Rounded.Speaker,
                            contentDescription = null,
                            tint = NeonPinkText,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = outputButtonLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Floating Glass Bottom Navigation Bar (Home · Playlists · Library · Search)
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
                        activeIndex = activeLyricIndex,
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
                    itemsIndexed(playback.queue) { idx, qSong ->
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
