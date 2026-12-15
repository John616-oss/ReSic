package com.resic.music.presentation.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.resic.music.domain.model.ListeningStats
import com.resic.music.domain.model.Playlist
import com.resic.music.domain.model.Song
import com.resic.music.domain.repository.MusicRepository
import com.resic.music.presentation.components.ArtworkImage
import com.resic.music.presentation.theme.glassPanel
import com.resic.music.service.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val stats: ListeningStats = ListeningStats(0L, 0, 0, "—"),
    val favorites: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList()
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val playbackController: PlaybackController
) : ViewModel() {
    val uiState: StateFlow<LibraryUiState> = combine(
        musicRepository.observeListeningStats(),
        musicRepository.observeFavorites(),
        musicRepository.observePlaylists()
    ) { stats, favorites, playlists ->
        LibraryUiState(stats, favorites, playlists)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    fun playSong(song: Song, queue: List<Song>) {
        val idx = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playbackController.playQueue(queue, idx)
    }

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch { musicRepository.toggleFavorite(songId) }
    }

    fun createPlaylist(name: String, description: String) {
        viewModelScope.launch { musicRepository.createPlaylist(name, description) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { musicRepository.deletePlaylist(playlistId) }
    }
}

@Composable
fun LibraryScreen(viewModel: LibraryViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Library", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                Button(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Playlist")
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(RoundedCornerShape(24.dp), 0.07f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Listening Statistics", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatBlock("Minutes", state.stats.totalMinutes.toString())
                    StatBlock("Plays", state.stats.totalSongsPlayed.toString())
                    StatBlock("Artists", state.stats.uniqueArtists.toString())
                    StatBlock("Top Artist", state.stats.topArtist)
                }
            }
        }

        item {
            Text("Playlists", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        items(state.playlists, key = { it.id }) { pl ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(RoundedCornerShape(18.dp), 0.06f)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(pl.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("${pl.songCount} songs", color = Color(0xFFA1A1AA), style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = { viewModel.deletePlaylist(pl.id) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete playlist", tint = Color(0xFFA1A1AA))
                }
            }
        }

        item {
            Text("Favorites", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        items(state.favorites, key = { it.id }) { song ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(RoundedCornerShape(16.dp), 0.05f)
                    .clickable { viewModel.playSong(song, state.favorites) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkImage(
                    artworkUri = song.artworkUri,
                    contentDescription = song.album,
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(song.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = Color(0xFFA1A1AA), style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = { viewModel.toggleFavorite(song.id) }) {
                    Icon(Icons.Rounded.Favorite, contentDescription = "Remove favorite", tint = Color(0xFFF43F5E))
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            viewModel.createPlaylist(name.trim(), desc.trim())
                            showCreateDialog = false
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFA1A1AA))
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
    }
}
