package com.resic.music.presentation.home

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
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
import com.resic.music.presentation.components.ReSicLogoHeader
import com.resic.music.presentation.search.YouTubeMusicPlayerSheet
import com.resic.music.presentation.theme.glassPanel
import com.resic.music.service.PlaybackController
import com.resic.music.utils.TimeFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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
    onOpenSettings: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onNavigateLocal: () -> Unit = {},
    onNavigateSearch: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var activeOnlineQueue by remember { mutableStateOf<List<OnlineVideoItem>>(emptyList()) }
    var activeOnlineIndex by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 170.dp, top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReSicLogoHeader()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onOpenEqualizer,
                        modifier = Modifier.glassPanel(CircleShape, 0.08f)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Audio Equalizer", tint = Color.White)
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.glassPanel(CircleShape, 0.08f)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White)
                    }
                }
            }
        }

        val continueSong = state.recentlyPlayed.firstOrNull()
        val topOnlinePick = state.recommendedOnline.firstOrNull()

        if (state.featuredSongs.isNotEmpty()) {
            item {
                Text(
                    text = if (state.recentlyPlayed.isNotEmpty()) "Continue Listening" else "Local Library",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(state.featuredSongs, key = { it.id }) { song ->
                        val onlineItem = song.toOnlineVideoItemOrNull()
                        Box(
                            modifier = Modifier
                                .width(290.dp)
                                .height(220.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable {
                                    if (onlineItem != null) {
                                        activeOnlineQueue = listOf(onlineItem)
                                        activeOnlineIndex = 0
                                    } else {
                                        viewModel.playLocalSong(song, state.allSongs)
                                    }
                                }
                        ) {
                            if (onlineItem != null && !song.artworkUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = song.artworkUri,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                ArtworkImage(
                                    artworkUri = song.artworkUri,
                                    contentDescription = song.album,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (onlineItem != null) "${song.artist} · YouTube Music" else "${song.artist} · ${song.album}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFD4D4D8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(onClick = {
                                    if (onlineItem != null) {
                                        activeOnlineQueue = listOf(onlineItem)
                                        activeOnlineIndex = 0
                                    } else {
                                        viewModel.playLocalSong(song, state.allSongs)
                                    }
                                }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (continueSong != null) "Resume Track" else "Play Track")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .glassPanel(RoundedCornerShape(24.dp), 0.08f)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Continue Listening",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    if (topOnlinePick != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = topOnlinePick.thumbnailUrl,
                                contentDescription = topOnlinePick.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = topOnlinePick.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${topOnlinePick.channelTitle} · YouTube Music",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFA1A1AA),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = {
                                activeOnlineQueue = state.recommendedOnline
                                activeOnlineIndex = 0
                            }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Play Online Pick")
                            }
                            OutlinedButton(onClick = onNavigateLocal) {
                                Text("Import Local")
                            }
                        }
                    } else {
                        Text(
                            text = "No local music imported yet. Stream a song on YouTube Music or scan device audio files when ready.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA1A1AA)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onNavigateSearch) {
                                Text("Search Music")
                            }
                            OutlinedButton(onClick = onNavigateLocal) {
                                Text("Import Local")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Recently Played",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(10.dp))
            if (state.recentlyPlayed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .glassPanel()
                        .padding(20.dp)
                ) {
                    Text(
                        text = "No tracks played yet. Play any YouTube Music song or imported local file to build Recently Played.",
                        color = Color(0xFFA1A1AA)
                    )
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.recentlyPlayed, key = { it.id }) { song ->
                        val onlineItem = song.toOnlineVideoItemOrNull()
                        Column(
                            modifier = Modifier
                                .width(140.dp)
                                .glassPanel(RoundedCornerShape(20.dp), 0.06f)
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
                            if (onlineItem != null && !song.artworkUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = song.artworkUri,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(120.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                ArtworkImage(
                                    artworkUri = song.artworkUri,
                                    contentDescription = song.album,
                                    modifier = Modifier
                                        .size(120.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }
                            Spacer(Modifier.height(8.dp))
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
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA1A1AA),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Online Recommended Music Section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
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
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA1A1AA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { viewModel.refreshOnlineRecommendations(force = true) },
                    enabled = !state.isLoadingRecommendations,
                    modifier = Modifier.glassPanel(CircleShape, 0.08f)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh recommendations", tint = Color.White)
                }
            }
        }

        state.recommendationNotice?.let { notice ->
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF272016))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { viewModel.refreshOnlineRecommendations(force = true) }) {
                        Text("Retry")
                    }
                }
            }
        }

        if (state.isLoadingRecommendations && state.recommendedOnline.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (state.recommendedOnline.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .glassPanel()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Online recommendations paused", color = Color.White, fontWeight = FontWeight.Medium)
                    Text(
                        "Connect to the internet or configure YOUTUBE_API_KEY to load personalized online picks.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA1A1AA)
                    )
                    OutlinedButton(onClick = { viewModel.refreshOnlineRecommendations(force = true) }) {
                        Text("Retry")
                    }
                }
            }
        } else {
            itemsIndexed(state.recommendedOnline, key = { _, it -> "rec_${it.videoId}" }) { idx, video ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .glassPanel(RoundedCornerShape(16.dp), 0.06f)
                        .clickable {
                            activeOnlineQueue = state.recommendedOnline
                            activeOnlineIndex = idx
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(video.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${video.channelTitle} · YouTube Music", color = Color(0xFFA1A1AA), style = MaterialTheme.typography.labelSmall)
                    }
                    Icon(Icons.Rounded.PlayCircle, contentDescription = "Play recommended", tint = Color.White)
                }
            }
        }

        item {
            Text(
                text = "Your Playlists",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.playlists.isEmpty()) {
                    Text(
                        text = "No playlists yet. Create one in Library.",
                        color = Color(0xFFA1A1AA)
                    )
                } else {
                    state.playlists.forEach { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassPanel(RoundedCornerShape(18.dp), 0.06f)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(playlist.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${playlist.songCount} songs · ${playlist.description.ifBlank { "Custom playlist" }}",
                                    color = Color(0xFFA1A1AA),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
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
