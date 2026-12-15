package com.resic.music.presentation.search

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val searchOnlineMusic: SearchOnlineMusicUseCase,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(SearchFilterOption.ALL)
    private val onlineFlow = MutableStateFlow<Triple<List<OnlineVideoItem>, Boolean, String?>>(
        Triple(emptyList(), false, null)
    )

    private val localInputs = combine(
        queryFlow,
        filterFlow,
        musicRepository.observeLocalSongs()
    ) { q, filter, allSongs -> Triple(q, filter, allSongs) }

    private val libraryInputs = combine(
        musicRepository.observePlaylists(),
        musicRepository.observeSearchHistory(),
        onlineFlow
    ) { playlists, history, online -> Triple(playlists, history, online) }

    val uiState: StateFlow<SearchUiState> = combine(
        localInputs,
        libraryInputs
    ) { local, lib ->
        val (q, filter, allSongs) = local
        val (playlists, history, online) = lib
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
            playlists
        } else {
            playlists.filter {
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
            searchHistory = history,
            onlineResults = online.first,
            isLoading = online.second,
            error = online.third
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    fun updateQuery(q: String) {
        queryFlow.value = q
        if (q.isBlank()) {
            onlineFlow.value = Triple(emptyList(), false, null)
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
        viewModelScope.launch {
            onlineFlow.value = Triple(onlineFlow.value.first, true, null)
            val result = searchOnlineMusic(q)
            result.fold(
                onSuccess = { (items, _) ->
                    onlineFlow.value = Triple(items, false, null)
                },
                onFailure = { err ->
                    onlineFlow.value = Triple(emptyList(), false, err.message)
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
        val idx = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playbackController.playQueue(list, idx)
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    bottomClearance: Dp = 156.dp,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val accent = ReSicThemeTokens.accent
    var activeTrackIndex by remember { mutableStateOf<Int?>(null) }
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
                    text = "Search local library tracks and official YouTube Music songs, videos, and playlists",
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE4E4E7)
                    )
                    if (state.query.isNotBlank()) {
                        ReSicGlassPillButton(
                            text = "Search \"${state.query.trim()}\" on YouTube Music",
                            icon = Icons.Rounded.OpenInNew,
                            onClick = {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://music.youtube.com/search?q=${Uri.encode(state.query.trim())}")
                                )
                                context.startActivity(intent)
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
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
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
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
                                text = "Official YouTube Music tracks & audiovisual player",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA1A1AA)
                            )
                        }
                    }
                    if (state.query.isNotBlank()) {
                        IconButton(
                            onClick = {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://music.youtube.com/search?q=${Uri.encode(state.query.trim())}")
                                )
                                context.startActivity(intent)
                            }
                        ) {
                            Icon(
                                Icons.Rounded.OpenInNew,
                                contentDescription = "Open in YouTube Music",
                                tint = Color(0xFFD4D4D8),
                                modifier = Modifier.size(18.dp)
                            )
                        }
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveGlassCard(shape = RoundedCornerShape(16.dp))
                        .clickable { activeTrackIndex = index }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                    ) {
                        AsyncImage(
                            model = video.thumbnailUrl,
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.30f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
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
                    IconButton(
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://music.youtube.com/watch?v=${video.videoId}")
                            )
                            context.startActivity(intent)
                        }
                    ) {
                        Icon(
                            Icons.Rounded.OpenInNew,
                            contentDescription = "Open in YouTube Music",
                            tint = Color(0xFFA1A1AA),
                            modifier = Modifier.size(18.dp)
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

    val currentIndex = activeTrackIndex
    if (currentIndex != null && currentIndex in state.onlineResults.indices) {
        YouTubeMusicPlayerSheet(
            queue = state.onlineResults,
            currentIndex = currentIndex,
            onIndexChange = { activeTrackIndex = it },
            onTrackStarted = { viewModel.recordYouTubePlay(it) },
            onDismiss = { activeTrackIndex = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeMusicPlayerSheet(
    queue: List<OnlineVideoItem>,
    currentIndex: Int,
    onIndexChange: (Int) -> Unit,
    onTrackStarted: (OnlineVideoItem) -> Unit,
    onDismiss: () -> Unit
) {
    val activeVideo = queue.getOrNull(currentIndex) ?: return
    val context = LocalContext.current
    val accent = ReSicThemeTokens.accent
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showVideo by remember(activeVideo.videoId) { mutableStateOf(false) }
    var playbackStarted by remember(activeVideo.videoId) { mutableStateOf(false) }
    var playbackBlocked by remember(activeVideo.videoId) { mutableStateOf(false) }
    var isBuffering by remember(activeVideo.videoId) { mutableStateOf(true) }

    LaunchedEffect(activeVideo.videoId) {
        onTrackStarted(activeVideo)
    }

    LaunchedEffect(activeVideo.videoId, playbackStarted) {
        if (!playbackStarted) {
            delay(4000)
            if (!playbackStarted) {
                playbackBlocked = true
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF09090B),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeVideo.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${activeVideo.channelTitle} · YouTube Music",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA1A1AA)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            val showPlayerSurface = showVideo || playbackBlocked
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (showPlayerSurface) Modifier.aspectRatio(16f / 9f)
                        else Modifier.height(228.dp)
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0E0E13))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                YouTubeEmbedPlayerBox(
                    videoId = activeVideo.videoId,
                    modifier = if (showPlayerSurface) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier.size(width = 240.dp, height = 135.dp).alpha(0.01f)
                    },
                    onStateChanged = { ytState ->
                        when (ytState) {
                            1 -> {
                                playbackStarted = true
                                playbackBlocked = false
                                isBuffering = false
                            }
                            3 -> {
                                isBuffering = true
                            }
                            0 -> {
                                if (currentIndex < queue.lastIndex) {
                                    onIndexChange(currentIndex + 1)
                                }
                            }
                        }
                    },
                    onPlaybackError = {
                        playbackBlocked = true
                        isBuffering = false
                    }
                )

                if (!showPlayerSurface) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = activeVideo.thumbnailUrl,
                            contentDescription = activeVideo.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(168.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                        )
                        Text(
                            text = when {
                                playbackStarted -> "Playing audio via YouTube Music"
                                isBuffering -> "Starting audio..."
                                else -> "Ready · YouTube Music"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA1A1AA)
                        )
                    }
                }
            }

            if (playbackBlocked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x1AF59E0B))
                        .border(1.dp, Color(0x33FBBF24), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Playback blocked — tap video above or open YT Music",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.weight(1f),
                        maxLines = 2
                    )
                    IconButton(
                        onClick = { playbackBlocked = false },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Dismiss prompt",
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReSicGlassPillButton(
                    text = "Prev",
                    icon = Icons.Rounded.SkipPrevious,
                    enabled = currentIndex > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    onClick = { onIndexChange(currentIndex - 1) }
                )

                val videoBorder = if (showVideo) accent.softBorder else Color.White.copy(alpha = 0.14f)
                val videoBg = if (showVideo) accent.softBg else Color.White.copy(alpha = 0.08f)
                val videoFg = if (showVideo) accent.highlight else Color.White
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(videoBg)
                        .border(1.dp, videoBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            if (showVideo) {
                                showVideo = false
                                playbackBlocked = false
                            } else {
                                showVideo = true
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (showVideo) Icons.Rounded.MusicNote else Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = videoFg,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (showVideo) "Music" else "Video",
                        style = MaterialTheme.typography.labelMedium,
                        color = videoFg,
                        maxLines = 1
                    )
                }

                ReSicGlassPillButton(
                    text = "YT Music",
                    icon = Icons.Rounded.OpenInNew,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://music.youtube.com/watch?v=${activeVideo.videoId}")
                        )
                        context.startActivity(intent)
                    }
                )

                ReSicGlassPillButton(
                    text = "Next",
                    icon = Icons.Rounded.SkipNext,
                    enabled = currentIndex < queue.lastIndex,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    onClick = { onIndexChange(currentIndex + 1) }
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

private class ReSicYouTubeBridge(
    private val onState: (Int) -> Unit,
    private val onError: () -> Unit
) {
    @JavascriptInterface
    fun onPlayerState(state: Int) {
        onState(state)
    }

    @JavascriptInterface
    fun onPlayerError() {
        onError()
    }
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
private fun YouTubeEmbedPlayerBox(
    videoId: String,
    modifier: Modifier = Modifier,
    onStateChanged: (Int) -> Unit,
    onPlaybackError: () -> Unit
) {
    val safeVideoId = remember(videoId) {
        videoId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    }
    val embedHtml = remember(safeVideoId) {
        """
        <!DOCTYPE html>
        <html>
          <body style="margin:0;padding:0;background:#000;overflow:hidden;">
            <div id="player" style="position:fixed;inset:0;width:100%;height:100%;"></div>
            <script src="https://www.youtube.com/iframe_api"></script>
            <script>
              function onYouTubeIframeAPIReady() {
                new YT.Player('player', {
                  width: '100%',
                  height: '100%',
                  host: 'https://www.youtube-nocookie.com',
                  videoId: '$safeVideoId',
                  playerVars: { autoplay: 1, rel: 0, modestbranding: 1, playsinline: 1 },
                  events: {
                    onReady: function(ev) { try { ev.target.playVideo(); } catch (e) {} },
                    onStateChange: function(ev) {
                      if (window.ReSicBridge) { window.ReSicBridge.onPlayerState(ev.data); }
                    },
                    onError: function() {
                      if (window.ReSicBridge) { window.ReSicBridge.onPlayerError(); }
                    }
                  }
                });
              }
            </script>
          </body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            onPlaybackError()
                        }
                    }
                }
                addJavascriptInterface(
                    ReSicYouTubeBridge(
                        onState = { code -> post { onStateChanged(code) } },
                        onError = { post { onPlaybackError() } }
                    ),
                    "ReSicBridge"
                )
            }
        },
        update = { webView ->
            if (webView.tag != videoId) {
                webView.tag = videoId
                webView.loadDataWithBaseURL(
                    "https://www.youtube-nocookie.com",
                    embedHtml,
                    "text/html",
                    "utf-8",
                    null
                )
            }
        }
    )
}
