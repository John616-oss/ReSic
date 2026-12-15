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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.resic.music.domain.model.OnlineVideoItem
import com.resic.music.domain.model.Song
import com.resic.music.domain.repository.MusicRepository
import com.resic.music.domain.usecase.SearchOnlineMusicUseCase
import com.resic.music.presentation.components.ArtworkImage
import com.resic.music.presentation.theme.glassPanel
import com.resic.music.service.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val localResults: List<Song> = emptyList(),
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

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    fun updateQuery(q: String) {
        _uiState.value = _uiState.value.copy(query = q)
        viewModelScope.launch {
            val all = musicRepository.observeLocalSongs().first()
            val matches = if (q.isBlank()) emptyList() else all.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }
            _uiState.value = _uiState.value.copy(localResults = matches)
        }
    }

    fun executeOnlineSearch() {
        val q = _uiState.value.query.trim()
        if (q.isEmpty()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = searchOnlineMusic(q)
            result.fold(
                onSuccess = { (items, _) ->
                    _uiState.value = _uiState.value.copy(onlineResults = items, isLoading = false)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(isLoading = false, error = err.message)
                }
            )
        }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var activeTrackIndex by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Search", style = MaterialTheme.typography.headlineLarge, color = Color.White)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::updateQuery,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Songs, artists, YouTube Music...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.executeOnlineSearch() }),
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { viewModel.executeOnlineSearch() }) {
                    Text("Go")
                }
            }
        }

        if (state.localResults.isNotEmpty()) {
            item {
                Text("Local Matches", style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
            items(state.localResults, key = { it.id }) { song ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassPanel(RoundedCornerShape(16.dp), 0.05f)
                        .clickable { viewModel.playLocalSong(song, state.localResults) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkImage(
                        artworkUri = song.artworkUri,
                        contentDescription = song.album,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(song.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, color = Color(0xFFA1A1AA), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        item {
            Text("YouTube Music", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(
                "Tap any track to play audio inside ReSic (video stays hidden unless enabled)",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFA1A1AA)
            )
        }

        if (state.isLoading) {
            item { CircularProgressIndicator() }
        }

        state.error?.let { err ->
            item {
                Text(err, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.bodyMedium)
            }
        }

        itemsIndexed(state.onlineResults, key = { _, it -> it.videoId }) { index, video ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(RoundedCornerShape(16.dp), 0.06f)
                    .clickable { activeTrackIndex = index }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(video.title, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(video.channelTitle, color = Color(0xFFA1A1AA), style = MaterialTheme.typography.labelSmall)
                }
                Icon(Icons.Rounded.PlayCircle, contentDescription = "Play track", tint = Color.White)
            }
        }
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
        containerColor = Color(0xFF0A0A0E)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA1A1AA)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            // Music-Only Album Art Stage by default; reveals official player when Video toggled or blocked
            val showPlayerSurface = showVideo || playbackBlocked
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (showPlayerSurface) Modifier.aspectRatio(16f / 9f)
                        else Modifier.height(212.dp)
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF121218)),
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = activeVideo.thumbnailUrl,
                            contentDescription = activeVideo.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(164.dp)
                                .clip(RoundedCornerShape(20.dp))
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF272016))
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
                        modifier = Modifier.size(32.dp)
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
                OutlinedButton(
                    enabled = currentIndex > 0,
                    onClick = { onIndexChange(currentIndex - 1) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Prev", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        if (showVideo) {
                            showVideo = false
                            playbackBlocked = false
                        } else {
                            showVideo = true
                        }
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(
                        if (showVideo) Icons.Rounded.MusicNote else Icons.Rounded.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (showVideo) "Music" else "Video", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://music.youtube.com/watch?v=${activeVideo.videoId}")
                        )
                        context.startActivity(intent)
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text("YT Music", maxLines = 1)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                }

                OutlinedButton(
                    enabled = currentIndex < queue.lastIndex,
                    onClick = { onIndexChange(currentIndex + 1) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text("Next", maxLines = 1)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(16.dp))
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
    val embedHtml = remember(videoId) {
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
                  videoId: '$videoId',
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
