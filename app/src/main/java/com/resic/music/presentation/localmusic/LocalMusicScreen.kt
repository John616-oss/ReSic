package com.resic.music.presentation.localmusic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.resic.music.domain.model.Song
import com.resic.music.domain.model.SortOrder
import com.resic.music.domain.repository.MusicRepository
import com.resic.music.domain.repository.SettingsRepository
import com.resic.music.domain.usecase.GetSortedLocalSongsUseCase
import com.resic.music.presentation.components.ArtworkImage
import com.resic.music.presentation.theme.glassPanel
import com.resic.music.service.PlaybackController
import com.resic.music.utils.TimeFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LocalMusicUiState(
    val songs: List<Song> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val sortOrder: SortOrder = SortOrder.TITLE,
    val query: String = "",
    val isScanning: Boolean = false
)

@HiltViewModel
class LocalMusicViewModel @Inject constructor(
    private val getSortedLocalSongs: GetSortedLocalSongsUseCase,
    private val musicRepository: MusicRepository,
    private val settingsRepository: SettingsRepository,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val sortOrder = MutableStateFlow(SortOrder.TITLE)
    private val query = MutableStateFlow("")
    private val isScanning = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<LocalMusicUiState> = combine(
        sortOrder,
        query,
        settingsRepository.observeSettings()
    ) { order, q, settings ->
        Triple(order, q, settings.excludedFolders)
    }.flatMapLatest { (order, q, excluded) ->
        combine(
            getSortedLocalSongs(order, q, excluded),
            musicRepository.observeFavoriteIds(),
            isScanning
        ) { songs, favs, scanning ->
            LocalMusicUiState(songs, favs, order, q, scanning)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalMusicUiState())

    fun setSortOrder(order: SortOrder) { sortOrder.value = order }
    fun setQuery(q: String) { query.value = q }

    fun rescan() {
        viewModelScope.launch {
            isScanning.value = true
            musicRepository.scanDeviceMusic()
            isScanning.value = false
        }
    }

    fun playSong(song: Song, queue: List<Song>) {
        val idx = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playbackController.playQueue(queue, idx)
        viewModelScope.launch { musicRepository.recordPlayback(song.id, song.durationMs) }
    }

    fun playAll(shuffle: Boolean) {
        val list = uiState.value.songs
        if (list.isEmpty()) return
        val queue = if (shuffle) list.shuffled() else list
        playbackController.playQueue(queue, 0)
    }

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch { musicRepository.toggleFavorite(songId) }
    }
}

@Composable
fun LocalMusicScreen(viewModel: LocalMusicViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Local Music", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                    Text("${state.songs.size} tracks on device", color = Color(0xFFA1A1AA))
                }
                IconButton(onClick = { viewModel.rescan() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan device music", tint = Color.White)
                }
            }
        }

        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = { Text("Search local songs, artists, albums...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SortOrder.entries) { order ->
                    FilterChip(
                        selected = state.sortOrder == order,
                        onClick = { viewModel.setSortOrder(order) },
                        label = {
                            Text(
                                when (order) {
                                    SortOrder.TITLE -> "Title"
                                    SortOrder.ARTIST -> "Artist"
                                    SortOrder.ALBUM -> "Album"
                                    SortOrder.RECENTLY_ADDED -> "Recently Added"
                                }
                            )
                        }
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { viewModel.playAll(false) }, enabled = state.songs.isNotEmpty()) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Play All")
                }
                OutlinedButton(onClick = { viewModel.playAll(true) }, enabled = state.songs.isNotEmpty()) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }
        }

        if (state.songs.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassPanel(RoundedCornerShape(20.dp), 0.06f)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "No local music imported yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Add MP3, FLAC, WAV, M4A, or OGG files to your device Music folder and tap Scan Device Music.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA1A1AA)
                    )
                    Button(onClick = { viewModel.rescan() }, enabled = !state.isScanning) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.isScanning) "Scanning..." else "Scan Device Music")
                    }
                }
            }
        }

        items(state.songs, key = { it.id }) { song ->
            val isFav = song.id in state.favoriteIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(RoundedCornerShape(16.dp), 0.05f)
                    .clickable { viewModel.playSong(song, state.songs) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkImage(
                    artworkUri = song.artworkUri,
                    contentDescription = song.album,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(song.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${song.artist} · ${song.album} · ${TimeFormatter.formatMs(song.durationMs)}",
                        color = Color(0xFFA1A1AA),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { viewModel.toggleFavorite(song.id) }) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFav) Color(0xFFF43F5E) else Color(0xFFA1A1AA)
                    )
                }
            }
        }
    }
}
