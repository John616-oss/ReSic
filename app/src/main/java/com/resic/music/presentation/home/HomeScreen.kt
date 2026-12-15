package com.resic.music.presentation.home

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.resic.music.data.local.datastore.CachedOnlineRecommendations
import com.resic.music.data.local.datastore.SettingsDataStore
import com.resic.music.domain.model.OnlineVideoItem
import com.resic.music.domain.model.Playlist
import com.resic.music.domain.model.Song
import com.resic.music.domain.repository.DiscoveryRepository
import com.resic.music.domain.repository.MusicRepository
import com.resic.music.presentation.components.ArtworkImage
import com.resic.music.presentation.components.ReSicAccentPillButton
import com.resic.music.presentation.components.ReSicGlassPillButton
import com.resic.music.presentation.components.ReSicLogoHeader
import com.resic.music.presentation.components.ReSicPlaylistDetailDialog
import com.resic.music.presentation.search.YouTubeMusicPlayerSheet
import com.resic.music.presentation.theme.MonoTextStyle
import com.resic.music.presentation.theme.ReSicThemeTokens
import com.resic.music.presentation.theme.adaptiveGlassCard
import com.resic.music.service.PlaybackController
import com.resic.music.utils.TimeFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val featuredSongs: List<Song> = emptyList(),
    val recentlyPlayed: List<Song> = emptyList(),
    val allSongs: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val recommendedOnline: List<OnlineVideoItem> = emptyList(),
    val recommendationLabel: String = "Personalized on YouTube Music",
    val isLoadingRecommendations: Boolean = false,
    val recommendationNotice: String? = null
)

private data class RecommendationsState(
    val items: List<OnlineVideoItem> = emptyList(),
    val label: String = "Trending on YouTube Music",
    val isLoading: Boolean = false,
    val notice: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val discoveryRepository: DiscoveryRepository,
    private val settingsDataStore: SettingsDataStore,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val recState = MutableStateFlow(RecommendationsState())

    val uiState: StateFlow<HomeUiState> = combine(
        musicRepository.observeLocalSongs(),
        musicRepository.observeRecentlyPlayed(),
        musicRepository.observePlaylists(),
        recState
    ) { songs, recent, playlists, recs ->
        HomeUiState(
            featuredSongs = recent.ifEmpty { songs }.take(5),
            recentlyPlayed = recent,
            allSongs = songs,
            playlists = playlists,
            recommendedOnline = recs.items,
            recommendationLabel = recs.label,
            isLoadingRecommendations = recs.isLoading,
            recommendationNotice = recs.notice
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    init {
        viewModelScope.launch {
            settingsDataStore.loadRecommendationsCache()?.let { cached ->
                recState.value = recState.value.copy(
                    items = cached.items,
                    label = cached.seedLabel
                )
            }
            combine(
                musicRepository.observeRecentlyPlayed(),
                musicRepository.observeSearchHistory()
            ) { recent, searches ->
                buildSeedPlan(recent, searches)
            }
                .distinctUntilChanged { a, b -> a.first == b.first }
                .collect {
                    refreshOnlineRecommendations(force = false)
                }
        }
    }

    private fun buildSeedPlan(
        recent: List<Song>,
        searches: List<String>
    ): Triple<String, List<String>, String> {
        val candidates = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        fun push(raw: String) {
            val cleaned = raw.trim()
            if (cleaned.length >= 2 && seen.add(cleaned.lowercase())) {
                candidates.add(cleaned)
            }
        }

        recent.forEach { song ->
            if (candidates.size < 2) {
                val term = song.artist.takeIf {
                    it.isNotBlank() && !it.equals("YouTube Music", ignoreCase = true)
                } ?: song.title
                push(term)
            }
        }
        searches.forEach { q ->
            if (candidates.size < 2) push(q)
        }

        return if (candidates.isEmpty()) {
            Triple(
                "default-music-charts",
                listOf("top global music hits official audio", "chill electronic pop official audio"),
                "Trending on YouTube Music"
            )
        } else {
            Triple(
                candidates.joinToString("|") { it.lowercase() },
                candidates.map { "$it official audio" },
                "Based on ${candidates.joinToString(" · ")}"
            )
        }
    }

    fun refreshOnlineRecommendations(force: Boolean = true) {
        viewModelScope.launch {
            val recent = musicRepository.observeRecentlyPlayed().first()
            val searches = musicRepository.observeSearchHistory().first()
            val (seedKey, queries, label) = buildSeedPlan(recent, searches)
            val cached = settingsDataStore.loadRecommendationsCache()
            val cacheFresh = !force &&
                cached != null &&
                cached.items.isNotEmpty() &&
                cached.seedKey == seedKey &&
                (System.currentTimeMillis() - cached.fetchedAtMs) < 30 * 60 * 1000L

            if (cacheFresh && cached != null) {
                recState.value = RecommendationsState(
                    items = cached.items,
                    label = cached.seedLabel,
                    isLoading = false,
                    notice = null
                )
                return@launch
            }

            recState.value = recState.value.copy(isLoading = true, notice = null, label = label)
            val excludeIds = recent
                .filter { it.contentUri.startsWith("youtube://") }
                .map { it.contentUri.removePrefix("youtube://") }
                .toSet()

            val result = discoveryRepository.getPersonalizedRecommendations(queries, excludeIds)
            result.fold(
                onSuccess = { items ->
                    settingsDataStore.saveRecommendationsCache(
                        CachedOnlineRecommendations(
                            seedKey = seedKey,
                            seedLabel = label,
                            items = items,
                            fetchedAtMs = System.currentTimeMillis()
                        )
                    )
                    recState.value = RecommendationsState(
                        items = items,
                        label = label,
                        isLoading = false,
                        notice = null
                    )
                },
                onFailure = { err ->
                    val existing = recState.value.items
                    val msg = err.message ?: "Offline or quota limit reached."
                    recState.value = recState.value.copy(
                        isLoading = false,
                        notice = if (existing.isNotEmpty()) "$msg Showing cached picks." else msg
                    )
                }
            )
        }
    }

    fun observePlaylistSongs(playlistId: Long): Flow<List<Song>> =
        musicRepository.observePlaylistSongs(playlistId)

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            musicRepository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    fun playLocalSong(song: Song, queue: List<Song>) {
        val localQueue = queue.filter { !it.contentUri.startsWith("youtube://") }
        val idx = localQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        if (localQueue.isNotEmpty()) {
            playbackController.playQueue(localQueue, idx)
        }
        viewModelScope.launch {
            musicRepository.recordPlayback(song.id, song.durationMs)
        }
    }

    fun recordYouTubePlay(video: OnlineVideoItem) {
        viewModelScope.launch {
            musicRepository.recordYouTubePlayback(video)
        }
    }
}

private fun Song.toOnlineVideoItemOrNull(): OnlineVideoItem? {
    if (!contentUri.startsWith("youtube://")) return null
    return OnlineVideoItem(
        videoId = contentUri.removePrefix("youtube://"),
        title = title,
        channelTitle = artist,
        thumbnailUrl = artworkUri ?: "",
        publishedAt = "",
        description = ""
    )
}

@Composable
fun HomeScreen(
    bottomClearance: Dp = 156.dp,
    onOpenSettings: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onNavigateLocal: () -> Unit = {},
    onNavigateSearch: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val accent = ReSicThemeTokens.accent
    var activeOnlineQueue by remember { mutableStateOf<List<OnlineVideoItem>>(emptyList()) }
    var activeOnlineIndex by remember { mutableStateOf<Int?>(null) }
    var carouselIdx by remember { mutableIntStateOf(0) }
    var inspectedPlaylist by remember { mutableStateOf<Playlist?>(null) }

    val activeFeatured = if (state.featuredSongs.isNotEmpty()) {
        state.featuredSongs[carouselIdx % state.featuredSongs.size]
    } else null
    val continueSong = state.recentlyPlayed.firstOrNull()
    val topOnlinePick = state.recommendedOnline.firstOrNull()

    val popularArtists = remember(state.allSongs) {
        state.allSongs.groupBy { it.artist }.entries.take(6).map { (artist, tracks) ->
            Triple(artist, tracks.first(), tracks)
        }
    }
    val popularAlbums = remember(state.allSongs) {
        state.allSongs.groupBy { it.album }.entries.take(6).map { (album, tracks) ->
            Triple(album, tracks.first(), tracks)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReSicLogoHeader()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onOpenEqualizer,
                        modifier = Modifier
                            .size(44.dp)
                            .adaptiveGlassCard(shape = CircleShape)
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = "Audio Equalizer",
                            tint = Color(0xFFD4D4D8),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(44.dp)
                            .adaptiveGlassCard(shape = CircleShape)
                    ) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = Color(0xFFD4D4D8),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Featured Hero Card + Continue Listening Card (matching Web split layout stacked cleanly for mobile)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when {
                    activeFeatured != null -> {
                        val onlineFeatured = activeFeatured.toOnlineVideoItemOrNull()
                        val formatLabel = activeFeatured.mimeType.substringAfter('/').uppercase().ifBlank { "AUDIO" }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(264.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                                .clickable {
                                    if (onlineFeatured != null) {
                                        activeOnlineQueue = listOf(onlineFeatured)
                                        activeOnlineIndex = 0
                                    } else {
                                        viewModel.playLocalSong(activeFeatured, state.allSongs)
                                    }
                                }
                        ) {
                            if (onlineFeatured != null && !activeFeatured.artworkUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = activeFeatured.artworkUri,
                                    contentDescription = activeFeatured.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                ArtworkImage(
                                    artworkUri = activeFeatured.artworkUri,
                                    contentDescription = activeFeatured.album,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.15f),
                                                Color.Black.copy(alpha = 0.58f),
                                                Color.Black
                                            )
                                        )
                                    )
                            )

                            if (state.featuredSongs.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f))
                                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                                            .clickable {
                                                val safeIdx = carouselIdx % state.featuredSongs.size
                                                carouselIdx = (safeIdx - 1 + state.featuredSongs.size) % state.featuredSongs.size
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.ChevronLeft,
                                            contentDescription = "Previous featured track",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f))
                                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                                            .clickable {
                                                val safeIdx = carouselIdx % state.featuredSongs.size
                                                carouselIdx = (safeIdx + 1) % state.featuredSongs.size
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            contentDescription = "Next featured track",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (onlineFeatured != null) {
                                        "YouTube Music · Ready to Stream"
                                    } else {
                                        "Local Library · $formatLabel · ${activeFeatured.album}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFD4D4D8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeFeatured.title,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeFeatured.artist} · ${activeFeatured.genre}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFD4D4D8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                ReSicAccentPillButton(
                                    text = "Continue Listening",
                                    icon = Icons.Rounded.PlayArrow,
                                    onClick = {
                                        if (onlineFeatured != null) {
                                            activeOnlineQueue = listOf(onlineFeatured)
                                            activeOnlineIndex = 0
                                        } else {
                                            viewModel.playLocalSong(activeFeatured, state.allSongs)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    topOnlinePick != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(256.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                                .clickable {
                                    activeOnlineQueue = state.recommendedOnline
                                    activeOnlineIndex = 0
                                }
                        ) {
                            AsyncImage(
                                model = topOnlinePick.thumbnailUrl,
                                contentDescription = topOnlinePick.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.2f),
                                                Color.Black.copy(alpha = 0.62f),
                                                Color.Black
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Online Pick · YouTube Music",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFD4D4D8)
                                )
                                Text(
                                    text = topOnlinePick.title,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = topOnlinePick.channelTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFD4D4D8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                ReSicAccentPillButton(
                                    text = "Play Online Pick",
                                    icon = Icons.Rounded.PlayArrow,
                                    onClick = {
                                        activeOnlineQueue = state.recommendedOnline
                                        activeOnlineIndex = 0
                                    }
                                )
                            }
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(256.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            accent.softBg,
                                            Color(0xFF101018),
                                            Color.Black
                                        )
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                                .padding(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "ReSic Audio Studio",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFD4D4D8)
                                )
                                Text(
                                    text = "Your Music Starts Here",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "Stream songs from YouTube Music or import your local audio files when ready.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD4D4D8)
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ReSicAccentPillButton(
                                        text = "Search Music",
                                        icon = Icons.Rounded.Search,
                                        onClick = onNavigateSearch
                                    )
                                    ReSicGlassPillButton(
                                        text = "Import Local",
                                        icon = Icons.Rounded.FolderOpen,
                                        onClick = onNavigateLocal
                                    )
                                }
                            }
                        }
                    }
                }

                // Dedicated Continue Listening Card (mirrors Web's side panel)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(24.dp), elevated = true)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when {
                        continueSong != null -> {
                            val onlineContinue = continueSong.toOnlineVideoItemOrNull()
                            val formatLabel = continueSong.mimeType.substringAfter('/').uppercase().ifBlank { "AUDIO" }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Continue Listening",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFE4E4E7)
                                )
                                Text(
                                    text = TimeFormatter.formatMs(continueSong.durationMs),
                                    style = MonoTextStyle.copy(fontSize = 12.sp),
                                    color = Color(0xFFA1A1AA)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                ArtworkImage(
                                    artworkUri = continueSong.artworkUri,
                                    contentDescription = continueSong.album,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.size(68.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = continueSong.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = continueSong.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFA1A1AA),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (onlineContinue != null) "YouTube Music" else "${continueSong.album} · $formatLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF71717A),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ReSicGlassPillButton(
                                    text = "Resume Track",
                                    icon = Icons.Rounded.PlayArrow,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (onlineContinue != null) {
                                            activeOnlineQueue = listOf(onlineContinue)
                                            activeOnlineIndex = 0
                                        } else {
                                            viewModel.playLocalSong(continueSong, state.recentlyPlayed)
                                        }
                                    }
                                )
                                ReSicGlassPillButton(
                                    text = "Local Files",
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = onNavigateLocal
                                )
                            }
                        }

                        topOnlinePick != null -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Continue Listening",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFE4E4E7)
                                )
                                Text(
                                    text = "YT Music",
                                    style = MonoTextStyle.copy(fontSize = 11.sp),
                                    color = Color(0xFFA1A1AA)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                AsyncImage(
                                    model = topOnlinePick.thumbnailUrl,
                                    contentDescription = topOnlinePick.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = topOnlinePick.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = topOnlinePick.channelTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFA1A1AA),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "YouTube Music · Online Pick",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF71717A)
                                    )
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ReSicGlassPillButton(
                                    text = "Play Online",
                                    icon = Icons.Rounded.PlayArrow,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        activeOnlineQueue = state.recommendedOnline
                                        activeOnlineIndex = 0
                                    }
                                )
                                ReSicGlassPillButton(
                                    text = "Import Local",
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = onNavigateLocal
                                )
                            }
                        }

                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Continue Listening",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFE4E4E7)
                                )
                                Text(
                                    text = "Nothing played yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "No local music has been imported yet. Play a track on YouTube Music or import your local audio files.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFA1A1AA)
                                )
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ReSicGlassPillButton(
                                    text = "Search Music",
                                    icon = Icons.Rounded.Search,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                    onClick = onNavigateSearch
                                )
                                ReSicGlassPillButton(
                                    text = "Import Local",
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = onNavigateLocal
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently Played Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recently Played",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "${state.recentlyPlayed.size} ${if (state.recentlyPlayed.size == 1) "track" else "tracks"}",
                    style = MonoTextStyle.copy(fontSize = 12.sp),
                    color = Color(0xFF71717A)
                )
            }
            Spacer(Modifier.height(12.dp))
            if (state.recentlyPlayed.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(18.dp))
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "No recently played tracks yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = "Any YouTube Music song or imported local track you play will appear here automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA1A1AA)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    ReSicGlassPillButton(
                        text = "Find Music",
                        onClick = onNavigateSearch,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.recentlyPlayed.take(8), key = { it.id }) { song ->
                        val onlineItem = song.toOnlineVideoItemOrNull()
                        Column(
                            modifier = Modifier
                                .width(148.dp)
                                .adaptiveGlassCard(shape = RoundedCornerShape(18.dp))
                                .clickable {
                                    if (onlineItem != null) {
                                        val ytList = state.recentlyPlayed.mapNotNull { it.toOnlineVideoItemOrNull() }
                                        val idx = ytList.indexOfFirst { it.videoId == onlineItem.videoId }.coerceAtLeast(0)
                                        activeOnlineQueue = ytList
                                        activeOnlineIndex = idx
                                    } else {
                                        viewModel.playLocalSong(song, state.recentlyPlayed)
                                    }
                                }
                                .padding(10.dp)
                        ) {
                            ArtworkImage(
                                artworkUri = song.artworkUri,
                                contentDescription = song.album,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(128.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (onlineItem != null) "${song.artist} · YT Music" else "${song.artist} · ${TimeFormatter.formatMs(song.durationMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFA1A1AA),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Recommended Music (Online YouTube Music)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Recommended Music",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = state.recommendationLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA1A1AA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                ReSicGlassPillButton(
                    text = "Refresh",
                    icon = Icons.Rounded.Refresh,
                    enabled = !state.isLoadingRecommendations,
                    onClick = { viewModel.refreshOnlineRecommendations(force = true) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        state.recommendationNotice?.let { notice ->
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x1AF59E0B))
                        .border(1.dp, Color(0x33FBBF24), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    ReSicGlassPillButton(
                        text = "Retry",
                        onClick = { viewModel.refreshOnlineRecommendations(force = true) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (state.isLoadingRecommendations && state.recommendedOnline.isEmpty()) {
            items(4) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                        )
                    }
                }
            }
        } else if (state.recommendedOnline.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(18.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Online recommendations paused",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = "Connect to the internet or search YouTube Music to build your personalized picks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA1A1AA)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReSicGlassPillButton(
                            text = "Retry",
                            onClick = { viewModel.refreshOnlineRecommendations(force = true) },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        )
                        ReSicAccentPillButton(
                            text = "Search Music",
                            icon = Icons.Rounded.Search,
                            onClick = onNavigateSearch,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        } else {
            itemsIndexed(state.recommendedOnline, key = { _, it -> "rec_${it.videoId}" }) { idx, video ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(16.dp))
                        .clickable {
                            activeOnlineQueue = state.recommendedOnline
                            activeOnlineIndex = idx
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${video.channelTitle} · YouTube Music",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA1A1AA),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Play recommended",
                        tint = Color(0xFFD4D4D8),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Popular Artists & Albums (when local songs exist, matching Web)
        if (popularArtists.isNotEmpty()) {
            item {
                Text(
                    text = "Popular Artists",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(popularArtists, key = { it.first }) { (artist, leadSong, tracks) ->
                        Column(
                            modifier = Modifier
                                .width(128.dp)
                                .adaptiveGlassCard(shape = RoundedCornerShape(18.dp))
                                .clickable { viewModel.playLocalSong(leadSong, tracks) }
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ArtworkImage(
                                artworkUri = leadSong.artworkUri,
                                contentDescription = artist,
                                shape = CircleShape,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${tracks.size} tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFA1A1AA)
                            )
                        }
                    }
                }
            }
        }

        if (popularAlbums.isNotEmpty()) {
            item {
                Text(
                    text = "Popular Albums",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(popularAlbums, key = { it.first }) { (album, leadSong, tracks) ->
                        Column(
                            modifier = Modifier
                                .width(148.dp)
                                .adaptiveGlassCard(shape = RoundedCornerShape(18.dp))
                                .clickable { viewModel.playLocalSong(leadSong, tracks) }
                                .padding(10.dp)
                        ) {
                            ArtworkImage(
                                artworkUri = leadSong.artworkUri,
                                contentDescription = album,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(128.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = album,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = leadSong.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFA1A1AA),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Your Playlists
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Your Playlists",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "${state.playlists.size} ${if (state.playlists.size == 1) "playlist" else "playlists"}",
                    style = MonoTextStyle.copy(fontSize = 12.sp),
                    color = Color(0xFF71717A)
                )
            }
            Spacer(Modifier.height(12.dp))
            if (state.playlists.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(18.dp))
                        .padding(18.dp)
                ) {
                    Text(
                        text = "No playlists yet. Create one in Library once you add or play songs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA1A1AA)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.playlists.forEach { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveGlassCard(shape = RoundedCornerShape(18.dp))
                                .clickable { inspectedPlaylist = playlist }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Album,
                                    contentDescription = null,
                                    tint = Color(0xFFA1A1AA),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = playlist.description.ifBlank { "Custom playlist" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFA1A1AA),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${playlist.songCount} songs",
                                    style = MonoTextStyle.copy(fontSize = 11.sp),
                                    color = Color(0xFF71717A)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedPlaylist?.let { playlist ->
        val plSongs by remember(playlist.id) {
            viewModel.observePlaylistSongs(playlist.id)
        }.collectAsState(initial = emptyList())
        ReSicPlaylistDetailDialog(
            playlist = playlist,
            songs = plSongs,
            onClose = { inspectedPlaylist = null },
            onPlaySong = { song, queue ->
                viewModel.playLocalSong(song, queue)
                inspectedPlaylist = null
            },
            onRemoveSong = { songId ->
                viewModel.removeSongFromPlaylist(playlist.id, songId)
            }
        )
    }

    val openIdx = activeOnlineIndex
    if (openIdx != null && openIdx in activeOnlineQueue.indices) {
        YouTubeMusicPlayerSheet(
            queue = activeOnlineQueue,
            currentIndex = openIdx,
            onIndexChange = { activeOnlineIndex = it },
            onTrackStarted = { viewModel.recordYouTubePlay(it) },
            onDismiss = { activeOnlineIndex = null }
        )
    }
}
