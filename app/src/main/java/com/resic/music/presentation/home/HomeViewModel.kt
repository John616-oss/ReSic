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
import com.resic.music.data.remote.ApiProtectionManager
import com.resic.music.data.remote.ApiProtectionUtils
import com.resic.music.data.remote.ApiProvider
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
    private val protectionManager: ApiProtectionManager,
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

            val cooldownMs = protectionManager.coordinator.getCooldownRemainingMs(ApiProvider.YOUTUBE_MUSIC)
            if (cooldownMs > 0L) {
                val msg = ApiProtectionUtils.formatFriendlyCooldownMessage(ApiProvider.YOUTUBE_MUSIC, cooldownMs)
                val existing = recState.value.items
                recState.value = recState.value.copy(
                    isLoading = false,
                    notice = if (existing.isNotEmpty()) "$msg Showing cached picks." else msg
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

    fun playSong(song: Song, queue: List<Song>) {
        val rawIdx = queue.indexOfFirst { it.id == song.id }
        val targetQueue = if (rawIdx >= 0) queue else listOf(song) + queue
        val idx = if (rawIdx >= 0) rawIdx else 0
        playbackController.playQueue(targetQueue, idx)
        viewModelScope.launch {
            musicRepository.recordPlayback(song.id, song.durationMs)
        }
    }

    fun playOnlineQueue(videos: List<OnlineVideoItem>, startIndex: Int = 0) {
        if (videos.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, videos.lastIndex)
        val songQueue = videos.map { it.toSong() }
        playbackController.playQueue(songQueue, safeIdx)
        viewModelScope.launch {
            musicRepository.recordYouTubePlayback(videos[safeIdx])
        }
    }
}

internal fun Song.toOnlineVideoItemOrNull(): OnlineVideoItem? {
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

