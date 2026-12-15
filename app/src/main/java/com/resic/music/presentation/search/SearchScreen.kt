package com.resic.music.presentation.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.resic.music.data.remote.ApiProtectionManager
import com.resic.music.data.remote.ApiProtectionUtils
import com.resic.music.data.remote.ApiProvider
import com.resic.music.domain.model.OnlineVideoItem
import com.resic.music.domain.model.Playlist
import com.resic.music.domain.model.Song
import com.resic.music.domain.repository.MusicRepository
import com.resic.music.domain.usecase.SearchOnlineMusicUseCase
import com.resic.music.presentation.components.ArtworkImage
import com.resic.music.presentation.components.ReSicGlassPillButton
import com.resic.music.presentation.components.ReSicPlaylistDetailDialog
import com.resic.music.presentation.components.ReSicSearchInput
import com.resic.music.presentation.components.ReSicSegmentedChip
import com.resic.music.presentation.theme.MonoTextStyle
import com.resic.music.presentation.theme.ReSicThemeTokens
import com.resic.music.presentation.theme.adaptiveGlassCard
import com.resic.music.service.PlaybackController
import com.resic.music.utils.TimeFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SearchFilterOption(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    VIDEOS("Music Videos")
}

private val TRENDING_SEARCHES = listOf(
    "Top Global Hits",
    "Lo-Fi Beats",
    "Acoustic Session",
    "Chill Electronic",
    "Classic Rock",
    "Late Night Pop"
)

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilterOption = SearchFilterOption.ALL,
    val localResults: List<Song> = emptyList(),
    val localArtists: List<Pair<String, List<Song>>> = emptyList(),
    val localAlbums: List<Pair<String, List<Song>>> = emptyList(),
    val matchingPlaylists: List<Playlist> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val onlineResults: List<OnlineVideoItem> = emptyList(),
    val nextPageToken: String? = null,
    val isLoadingMore: Boolean = false,
    val activeSongUri: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

private data class OnlineSearchState(
    val items: List<OnlineVideoItem> = emptyList(),
    val nextPageToken: String? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val searchOnlineMusic: SearchOnlineMusicUseCase,
    private val protectionManager: ApiProtectionManager,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(SearchFilterOption.ALL)
    private val onlineFlow = MutableStateFlow(OnlineSearchState())

    private var debounceJob: Job? = null
    private var activeSearchJob: Job? = null
    private var lastCompletedNormalizedKey: String? = null
    private var lastSearchQuery: String = ""
    private val loadedPageTokens = mutableSetOf<String>()

    private val localInputs = combine(
        queryFlow,
        filterFlow,
        musicRepository.observeLocalSongs()
    ) { q, filter, allSongs -> Triple(q, filter, allSongs) }

    private val libraryInputs = combine(
        musicRepository.observePlaylists(),
        musicRepository.observeSearchHistory(),
        onlineFlow,
        playbackController.state.map { it.currentSong?.contentUri }
    ) { playlists, history, online, activeUri ->
        LibraryInputs(playlists, history, online, activeUri)
    }

    private data class LibraryInputs(
        val playlists: List<Playlist>,
        val history: List<String>,
        val online: OnlineSearchState,
        val activeUri: String?
    )

    val uiState: StateFlow<SearchUiState> = combine(
        localInputs,
        libraryInputs
    ) { local, lib ->
        val (q, filter, allSongs) = local
        val trimmed = q.trim()
        val matchedSongs = if (trimmed.isEmpty()) {
            allSongs.take(6)
        } else {
            allSongs.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.artist.contains(trimmed, ignoreCase = true) ||
                    it.album.contains(trimmed, ignoreCase = true) ||
                    it.genre.contains(trimmed, ignoreCase = true)
            }
        }
        val matchedArtists = allSongs
            .filter { trimmed.isEmpty() || it.artist.contains(trimmed, ignoreCase = true) }
            .groupBy { it.artist }
            .entries.map { it.key to it.value }
        val matchedAlbums = allSongs
            .filter {
                trimmed.isEmpty() ||
                    it.album.contains(trimmed, ignoreCase = true) ||
                    it.artist.contains(trimmed, ignoreCase = true)
            }
            .groupBy { it.album }
            .entries.map { it.key to it.value }
        val matchedPlaylists = if (trimmed.isEmpty()) {
            lib.playlists
        } else {
            lib.playlists.filter {
                it.name.contains(trimmed, ignoreCase = true) ||
                    it.description.contains(trimmed, ignoreCase = true)
            }
        }

        SearchUiState(
            query = q,
            filter = filter,
            localResults = matchedSongs,
            localArtists = matchedArtists,
            localAlbums = matchedAlbums,
            matchingPlaylists = matchedPlaylists,
            searchHistory = lib.history,
            onlineResults = lib.online.items,
            nextPageToken = lib.online.nextPageToken,
            isLoadingMore = lib.online.isLoadingMore,
            activeSongUri = lib.activeUri,
            isLoading = lib.online.isLoading,
            error = lib.online.error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    fun updateQuery(q: String) {
        queryFlow.value = q
        debounceJob?.cancel()
        if (q.isBlank()) {
            activeSearchJob?.cancel()
            lastCompletedNormalizedKey = null
            loadedPageTokens.clear()
            onlineFlow.value = OnlineSearchState()
            return
        }

        val trimmed = q.trim()
        if (trimmed.length >= 3) {
            val norm = ApiProtectionUtils.normalizeSearchKey(trimmed)
            if (norm == lastCompletedNormalizedKey && onlineFlow.value.items.isNotEmpty()) {
                return
            }
            if (protectionManager.coordinator.getCooldownRemainingMs(ApiProvider.YOUTUBE_MUSIC) > 0L) {
                return
            }
            debounceJob = viewModelScope.launch {
                delay(900L)
                executeOnlineSearchInternal(trimmed, recordHistory = false)
            }
        }
    }

    fun setFilter(filter: SearchFilterOption) {
        filterFlow.value = filter
    }

    fun executeOnlineSearch(overrideQuery: String? = null) {
        val q = (overrideQuery ?: queryFlow.value).trim()
        if (overrideQuery != null) {
            queryFlow.value = q
        }
        if (q.isEmpty()) return
        debounceJob?.cancel()
        executeOnlineSearchInternal(q, recordHistory = true)
    }

    private fun executeOnlineSearchInternal(q: String, recordHistory: Boolean) {
        val norm = ApiProtectionUtils.normalizeSearchKey(q)
        val cooldownMs = protectionManager.coordinator.getCooldownRemainingMs(ApiProvider.YOUTUBE_MUSIC)
        if (
            norm == lastCompletedNormalizedKey &&
            onlineFlow.value.items.isNotEmpty() &&
            cooldownMs == 0L
        ) {
            return
        }

        activeSearchJob?.cancel()
        loadedPageTokens.clear()
        lastSearchQuery = q

        activeSearchJob = viewModelScope.launch {
            onlineFlow.value = onlineFlow.value.copy(isLoading = true, isLoadingMore = false, error = null)
            try {
                val result = if (recordHistory) {
                    searchOnlineMusic(q)
                } else {
                    searchOnlineMusic.withoutRecording(q)
                }
                result.fold(
                    onSuccess = { (items, nextToken) ->
                        lastCompletedNormalizedKey = norm
                        val cooldownNotice = protectionManager.coordinator
                            .getCooldownRemainingMs(ApiProvider.YOUTUBE_MUSIC)
                            .takeIf { it > 0L }
                            ?.let { ApiProtectionUtils.formatFriendlyCooldownMessage(ApiProvider.YOUTUBE_MUSIC, it) }
                        onlineFlow.value = OnlineSearchState(
                            items = items,
                            nextPageToken = nextToken,
                            isLoading = false,
                            error = cooldownNotice
                        )
                    },
                    onFailure = { err ->
                        onlineFlow.value = onlineFlow.value.copy(
                            isLoading = false,
                            nextPageToken = null,
                            error = err.message
                        )
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    fun loadMoreOnlineResults() {
        val cur = onlineFlow.value
        val token = cur.nextPageToken ?: return
        if (cur.isLoading || cur.isLoadingMore || lastSearchQuery.isBlank()) return
        val tokenKey = "${ApiProtectionUtils.normalizeSearchKey(lastSearchQuery)}|$token"
        if (!loadedPageTokens.add(tokenKey)) return

        val cooldownMs = protectionManager.coordinator.getCooldownRemainingMs(ApiProvider.YOUTUBE_MUSIC)
        if (cooldownMs > 0L) {
            loadedPageTokens.remove(tokenKey)
            onlineFlow.value = cur.copy(
                error = ApiProtectionUtils.formatFriendlyCooldownMessage(ApiProvider.YOUTUBE_MUSIC, cooldownMs)
            )
            return
        }

        viewModelScope.launch {
            onlineFlow.value = onlineFlow.value.copy(isLoadingMore = true, error = null)
            val result = searchOnlineMusic.withoutRecording(lastSearchQuery, token)
            result.fold(
                onSuccess = { (moreItems, nextToken) ->
                    val existingIds = onlineFlow.value.items.mapTo(HashSet()) { it.videoId }
                    val merged = onlineFlow.value.items + moreItems.filter { existingIds.add(it.videoId) }
                    onlineFlow.value = onlineFlow.value.copy(
                        items = merged,
                        nextPageToken = nextToken,
                        isLoadingMore = false
                    )
                },
                onFailure = { err ->
                    loadedPageTokens.remove(tokenKey)
                    onlineFlow.value = onlineFlow.value.copy(
                        isLoadingMore = false,
                        error = err.message
                    )
                }
            )
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { musicRepository.clearSearchHistory() }
    }

    fun observePlaylistSongs(playlistId: Long): Flow<List<Song>> =
        musicRepository.observePlaylistSongs(playlistId)

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { musicRepository.removeSongFromPlaylist(playlistId, songId) }
    }

    fun playLocalSong(song: Song, list: List<Song>) {
        val rawIdx = list.indexOfFirst { it.id == song.id }
        val targetQueue = if (rawIdx >= 0) list else listOf(song) + list
        val idx = if (rawIdx >= 0) rawIdx else 0
        playbackController.playQueue(targetQueue, idx)
        viewModelScope.launch {
            musicRepository.recordPlayback(song.id, song.durationMs)
        }
    }

    fun playOnlineTrack(videos: List<OnlineVideoItem>, index: Int) {
        if (videos.isEmpty()) return
        val safeIdx = index.coerceIn(0, videos.lastIndex)
        val songQueue = videos.map { it.toSong() }
        playbackController.playQueue(songQueue, safeIdx)
        viewModelScope.launch {
            musicRepository.recordYouTubePlayback(videos[safeIdx])
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    bottomClearance: Dp = 156.dp,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val accent = ReSicThemeTokens.accent
    var inspectedPlaylist by remember { mutableStateOf<Playlist?>(null) }

    val showYouTubeSection = state.filter == SearchFilterOption.ALL ||
        state.filter == SearchFilterOption.SONGS ||
        state.filter == SearchFilterOption.VIDEOS

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Search & YouTube Music",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White
                )
                Text(
                    text = "Search local library tracks and YouTube Music songs directly in your player",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA1A1AA)
                )
            }
        }

        item {
            ReSicSearchInput(
                value = state.query,
                onValueChange = viewModel::updateQuery,
                placeholder = "Search songs, artists, albums, or YouTube Music...",
                onSearchAction = { viewModel.executeOnlineSearch() },
                trailingActionText = "Search",
                onTrailingActionClick = { viewModel.executeOnlineSearch() }
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SearchFilterOption.entries) { option ->
                    ReSicSegmentedChip(
                        label = option.label,
                        selected = state.filter == option,
                        onClick = { viewModel.setFilter(option) }
                    )
                }
            }
        }

        if (state.query.isBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveGlassCard(shape = RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Searches",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFE4E4E7)
                            )
                            if (state.searchHistory.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.clearSearchHistory() }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Clear search history",
                                        tint = Color(0xFFA1A1AA),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Clear",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFA1A1AA)
                                    )
                                }
                            }
                        }
                        if (state.searchHistory.isEmpty()) {
                            Text(
                                text = "Your recent searches will appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF71717A)
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.searchHistory.forEach { term ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(alpha = 0.06f))
                                            .clickable { viewModel.executeOnlineSearch(term) }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = Color(0xFFA1A1AA),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = term,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFE4E4E7)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveGlassCard(shape = RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Trending Searches",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFFE4E4E7)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TRENDING_SEARCHES.forEach { term ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .clickable { viewModel.executeOnlineSearch(term) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = term,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFE4E4E7)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        state.error?.let { err ->
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE4E4E7),
                        modifier = Modifier.weight(1f)
                    )
                    if (state.query.isNotBlank()) {
                        Spacer(Modifier.width(10.dp))
                        ReSicGlassPillButton(
                            text = "Retry",
                            icon = Icons.Rounded.Refresh,
                            onClick = { viewModel.executeOnlineSearch() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (showYouTubeSection) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0x33EF4444))
                            .border(1.dp, Color(0x59F87171), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Album,
                            contentDescription = null,
                            tint = Color(0xFFF87171),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "YouTube Music",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Tap any track to play audio inside ReSic",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA1A1AA)
                        )
                    }
                }
            }

            if (state.isLoading) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = accent.highlight
                        )
                        Text(
                            text = "Searching YouTube Music...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA1A1AA)
                        )
                    }
                }
            }

            itemsIndexed(state.onlineResults, key = { _, it -> it.videoId }) { index, video ->
                val isCurrent = state.activeSongUri == "youtube://${video.videoId}"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(16.dp))
                        .clickable { viewModel.playOnlineTrack(state.onlineResults, index) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                1.dp,
                                if (isCurrent) accent.softBorder else Color.White.copy(alpha = 0.10f),
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        AsyncImage(
                            model = video.thumbnailUrl,
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (isCurrent) accent.highlight else Color.White,
                            maxLines = 2,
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
                        contentDescription = "Play track",
                        tint = if (isCurrent) accent.highlight else Color(0xFFD4D4D8),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (state.nextPageToken != null) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ReSicGlassPillButton(
                            text = if (state.isLoadingMore) "Loading more..." else "Load More Results",
                            onClick = { viewModel.loadMoreOnlineResults() },
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Local Library Songs
        if ((state.filter == SearchFilterOption.ALL || state.filter == SearchFilterOption.SONGS) && state.localResults.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Local Library Songs", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(
                        "${state.localResults.size} results",
                        style = MonoTextStyle.copy(fontSize = 12.sp),
                        color = Color(0xFF71717A)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(18.dp))
                ) {
                    state.localResults.forEachIndexed { idx, song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.playLocalSong(song, state.localResults) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkImage(
                                artworkUri = song.artworkUri,
                                contentDescription = song.album,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${song.artist} · ${song.album}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFA1A1AA),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = TimeFormatter.formatMs(song.durationMs),
                                style = MonoTextStyle.copy(fontSize = 11.sp),
                                color = Color(0xFF71717A)
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color(0xFFD4D4D8),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (idx < state.localResults.lastIndex) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        }
                    }
                }
            }
        }

        // Local Artists
        if ((state.filter == SearchFilterOption.ALL || state.filter == SearchFilterOption.ARTISTS) && state.localArtists.isNotEmpty()) {
            item {
                Text("Local Artists", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.localArtists, key = { it.first }) { (artist, tracks) ->
                        Row(
                            modifier = Modifier
                                .adaptiveGlassCard(shape = RoundedCornerShape(16.dp))
                                .clickable { viewModel.playLocalSong(tracks.first(), tracks) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ArtworkImage(
                                artworkUri = tracks.first().artworkUri,
                                contentDescription = artist,
                                shape = CircleShape,
                                modifier = Modifier.size(42.dp)
                            )
                            Column {
                                Text(artist, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = Color.White)
                                Text("${tracks.size} songs", style = MaterialTheme.typography.bodySmall, color = Color(0xFFA1A1AA))
                            }
                        }
                    }
                }
            }
        }

        // Local Albums
        if ((state.filter == SearchFilterOption.ALL || state.filter == SearchFilterOption.ALBUMS) && state.localAlbums.isNotEmpty()) {
            item {
                Text("Local Albums", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.localAlbums, key = { it.first }) { (album, tracks) ->
                        Column(
                            modifier = Modifier
                                .width(140.dp)
                                .adaptiveGlassCard(shape = RoundedCornerShape(16.dp))
                                .clickable { viewModel.playLocalSong(tracks.first(), tracks) }
                                .padding(10.dp)
                        ) {
                            ArtworkImage(
                                artworkUri = tracks.first().artworkUri,
                                contentDescription = album,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(120.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(album, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tracks.first().artist, style = MaterialTheme.typography.bodySmall, color = Color(0xFFA1A1AA), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Library Playlists
        if ((state.filter == SearchFilterOption.ALL || state.filter == SearchFilterOption.PLAYLISTS) && state.matchingPlaylists.isNotEmpty()) {
            item {
                Text("Library Playlists", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.matchingPlaylists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveGlassCard(shape = RoundedCornerShape(16.dp))
                                .clickable { inspectedPlaylist = pl }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Album, contentDescription = null, tint = Color(0xFFA1A1AA))
                            }
                            Column {
                                Text(pl.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Text("${pl.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = Color(0xFFA1A1AA))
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
}
