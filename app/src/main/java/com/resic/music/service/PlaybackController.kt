package com.resic.music.service

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.resic.music.domain.model.RepeatModeSetting
import com.resic.music.domain.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isYouTubeTrack: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeSetting = RepeatModeSetting.OFF,
    val playbackSpeed: Float = 1.0f,
    val playbackError: String? = null
)

sealed interface YouTubePlayerCommand {
    data class SetPlaying(val playing: Boolean) : YouTubePlayerCommand
    data class SeekTo(val seconds: Float) : YouTubePlayerCommand
    data class SetPlaybackRate(val rate: Float) : YouTubePlayerCommand
}

fun Song.isYouTubeUri(): Boolean = contentUri.startsWith("youtube://")

fun Song.youtubeVideoIdOrNull(): String? =
    if (isYouTubeUri()) contentUri.removePrefix("youtube://").trim().takeIf { it.isNotEmpty() } else null

internal fun youtubePlaybackErrorMessage(error: String?): String {
    return when (error?.trim()?.toIntOrNull()) {
        2 -> "YouTube returned an invalid video ID."
        5 -> "YouTube couldn't play this video in the current player."
        100 -> "This video is unavailable, private, or removed."
        101, 150 -> "This video doesn't allow playback in the app. Try another result."
        153 -> "YouTube couldn't verify the player. Update Android System WebView and try again."
        else -> when {
            error?.contains("unexpected pause", ignoreCase = true) == true ->
                "YouTube stopped playback unexpectedly. Tap Play to retry or choose another result."
            error?.contains("ERR_INTERNET_DISCONNECTED", ignoreCase = true) == true ->
                "No internet connection to play YouTube Music."
            error?.contains("ERR_NAME_NOT_RESOLVED", ignoreCase = true) == true ->
                "Couldn't connect to YouTube. Check your internet connection."
            else -> "YouTube couldn't play this result. Try another result or check your connection."
        }
    }
}

@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var controller: MediaController? = null
    private var isMixedQueue: Boolean = false
    private var consecutiveYouTubeErrors: Int = 0

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val _youTubeCommands = MutableSharedFlow<YouTubePlayerCommand>(extraBufferCapacity = 32)
    val youTubeCommands: SharedFlow<YouTubePlayerCommand> = _youTubeCommands.asSharedFlow()

    init {
        val token = SessionToken(context, ComponentName(context, MediaPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            controller = future.get().apply {
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (!_state.value.isYouTubeTrack) {
                            _state.value = _state.value.copy(isPlaying = isPlaying, isBuffering = false)
                        }
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        if (_state.value.isYouTubeTrack || isMixedQueue) return
                        val idx = currentMediaItemIndex
                        val list = _state.value.queue
                        _state.value = _state.value.copy(
                            currentIndex = idx,
                            currentSong = list.getOrNull(idx),
                            durationMs = duration.coerceAtLeast(list.getOrNull(idx)?.durationMs ?: 0L)
                        )
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED && !_state.value.isYouTubeTrack && isMixedQueue) {
                            next(fromTrackEnd = true)
                        }
                    }
                })
            }
        }, MoreExecutors.directExecutor())

        scope.launch {
            while (true) {
                if (!_state.value.isYouTubeTrack) {
                    controller?.let { c ->
                        if (c.isPlaying) {
                            _state.value = _state.value.copy(
                                positionMs = c.currentPosition.coerceAtLeast(0L),
                                durationMs = c.duration.coerceAtLeast(_state.value.currentSong?.durationMs ?: 0L)
                            )
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        consecutiveYouTubeErrors = 0
        _state.value = _state.value.copy(playbackError = null)
        isMixedQueue = songs.any { it.isYouTubeUri() }

        if (!isMixedQueue) {
            val items = songs.map { it.toMediaItem() }
            val target = songs[safeIndex]
            _state.value = _state.value.copy(
                queue = songs,
                currentIndex = safeIndex,
                currentSong = target,
                isYouTubeTrack = false,
                isBuffering = false,
                isPlaying = true,
                positionMs = 0L,
                durationMs = target.durationMs,
                playbackError = null
            )
            controller?.apply {
                setMediaItems(items, safeIndex, 0L)
                prepare()
                play()
            }
        } else {
            _state.value = _state.value.copy(queue = songs)
            activateMixedQueueIndex(safeIndex)
        }
    }

    private fun activateMixedQueueIndex(index: Int) {
        val list = _state.value.queue
        val target = list.getOrNull(index) ?: return
        val isYt = target.isYouTubeUri()

        if (isYt) {
            controller?.apply {
                pause()
                clearMediaItems()
            }
            _state.value = _state.value.copy(
                currentIndex = index,
                currentSong = target,
                isYouTubeTrack = true,
                isPlaying = true,
                isBuffering = true,
                positionMs = 0L,
                durationMs = target.durationMs.coerceAtLeast(1000L),
                playbackError = null
            )
        } else {
            _state.value = _state.value.copy(
                currentIndex = index,
                currentSong = target,
                isYouTubeTrack = false,
                isPlaying = true,
                isBuffering = false,
                positionMs = 0L,
                durationMs = target.durationMs,
                playbackError = null
            )
            controller?.apply {
                setMediaItems(listOf(target.toMediaItem()), 0, 0L)
                prepare()
                play()
            }
        }
    }

    fun togglePlayPause() {
        if (_state.value.isYouTubeTrack) {
            val nextPlaying = !_state.value.isPlaying
            _state.value = _state.value.copy(isPlaying = nextPlaying)
            _youTubeCommands.tryEmit(YouTubePlayerCommand.SetPlaying(nextPlaying))
        } else {
            controller?.let { c ->
                if (c.isPlaying) c.pause() else c.play()
            }
        }
    }

    fun pauseIfYouTube() {
        if (_state.value.isYouTubeTrack && _state.value.isPlaying) {
            _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
            _youTubeCommands.tryEmit(YouTubePlayerCommand.SetPlaying(false))
        }
    }

    fun next() = next(fromTrackEnd = false)

    private fun next(fromTrackEnd: Boolean) {
        val curState = _state.value
        if (!curState.isYouTubeTrack && !isMixedQueue) {
            controller?.seekToNextMediaItem()
            return
        }
        val list = curState.queue
        if (list.isEmpty()) return

        if (fromTrackEnd && curState.repeatMode == RepeatModeSetting.ONE) {
            seekTo(0L)
            if (curState.isYouTubeTrack) {
                _state.value = _state.value.copy(isPlaying = true)
                _youTubeCommands.tryEmit(YouTubePlayerCommand.SetPlaying(true))
            } else {
                controller?.play()
            }
            return
        }

        val nextIdx = when {
            curState.shuffleEnabled && list.size > 1 -> {
                val candidates = list.indices.filter { it != curState.currentIndex }
                candidates[Random.nextInt(candidates.size)]
            }
            curState.currentIndex < list.lastIndex -> curState.currentIndex + 1
            curState.repeatMode == RepeatModeSetting.ALL -> 0
            else -> null
        }

        if (nextIdx != null) {
            activateMixedQueueIndex(nextIdx)
        } else {
            _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
            if (curState.isYouTubeTrack) {
                _youTubeCommands.tryEmit(YouTubePlayerCommand.SetPlaying(false))
            } else {
                controller?.pause()
            }
        }
    }

    fun previous() {
        val curState = _state.value
        if (!curState.isYouTubeTrack && !isMixedQueue) {
            controller?.seekToPreviousMediaItem()
            return
        }
        val list = curState.queue
        if (list.isEmpty()) return

        if (curState.positionMs > 3000L) {
            seekTo(0L)
            return
        }

        val prevIdx = when {
            curState.currentIndex > 0 -> curState.currentIndex - 1
            curState.repeatMode == RepeatModeSetting.ALL -> list.lastIndex
            else -> 0
        }
        activateMixedQueueIndex(prevIdx)
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _state.value = _state.value.copy(positionMs = clamped)
        if (_state.value.isYouTubeTrack) {
            _youTubeCommands.tryEmit(YouTubePlayerCommand.SeekTo(clamped / 1000f))
        } else {
            controller?.seekTo(clamped)
        }
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        if (!_state.value.isYouTubeTrack && !isMixedQueue) {
            controller?.shuffleModeEnabled = next
        }
        _state.value = _state.value.copy(shuffleEnabled = next)
    }

    fun cycleRepeat() {
        val next = when (_state.value.repeatMode) {
            RepeatModeSetting.OFF -> RepeatModeSetting.ALL
            RepeatModeSetting.ALL -> RepeatModeSetting.ONE
            RepeatModeSetting.ONE -> RepeatModeSetting.OFF
        }
        if (!_state.value.isYouTubeTrack && !isMixedQueue) {
            controller?.repeatMode = when (next) {
                RepeatModeSetting.OFF -> Player.REPEAT_MODE_OFF
                RepeatModeSetting.ALL -> Player.REPEAT_MODE_ALL
                RepeatModeSetting.ONE -> Player.REPEAT_MODE_ONE
            }
        }
        _state.value = _state.value.copy(repeatMode = next)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.value = _state.value.copy(playbackSpeed = clamped)
        controller?.setPlaybackSpeed(clamped)
        if (_state.value.isYouTubeTrack) {
            _youTubeCommands.tryEmit(YouTubePlayerCommand.SetPlaybackRate(clamped))
        }
    }

    fun onYouTubeStateChanged(videoId: String, ytStateCode: Int) {
        val activeId = _state.value.currentSong?.youtubeVideoIdOrNull() ?: return
        if (videoId != activeId) return

        when (ytStateCode) {
            1 -> {
                consecutiveYouTubeErrors = 0
                _state.value = _state.value.copy(
                    isPlaying = true,
                    isBuffering = false,
                    playbackError = null
                )
            }
            2 -> {
                _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
            }
            3 -> {
                _state.value = _state.value.copy(isBuffering = true)
            }
            0 -> {
                next(fromTrackEnd = true)
            }
        }
    }

    fun onYouTubeProgress(videoId: String, positionMs: Long, durationMs: Long) {
        val activeId = _state.value.currentSong?.youtubeVideoIdOrNull() ?: return
        if (videoId != activeId) return
        _state.value = _state.value.copy(
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = if (durationMs > 0L) durationMs else _state.value.durationMs
        )
    }

    fun onYouTubeError(videoId: String, error: String? = null) {
        val curState = _state.value
        val activeId = curState.currentSong?.youtubeVideoIdOrNull() ?: return
        if (videoId != activeId) return

        consecutiveYouTubeErrors += 1
        if (!error.isNullOrBlank()) {
            Log.w("ReSicPlayback", "YouTube playback error for $videoId: $error")
        }
        val hasNext = curState.currentIndex < curState.queue.lastIndex ||
            (curState.shuffleEnabled && curState.queue.size > 1) ||
            curState.repeatMode == RepeatModeSetting.ALL
        if (hasNext && consecutiveYouTubeErrors < curState.queue.size) {
            next(fromTrackEnd = false)
        } else {
            _state.value = curState.copy(
                isPlaying = false,
                isBuffering = false,
                playbackError = youtubePlaybackErrorMessage(error)
            )
            _youTubeCommands.tryEmit(YouTubePlayerCommand.SetPlaying(false))
        }
    }

    fun clearPlaybackError() {
        _state.value = _state.value.copy(playbackError = null)
    }

    private fun Song.toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(artworkUri?.let(Uri::parse))
                    .build()
            )
            .build()
}
