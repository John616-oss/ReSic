package com.resic.music.presentation.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.resic.music.presentation.player.PlayerViewModel
import com.resic.music.service.YouTubePlayerCommand
import com.resic.music.service.youtubeVideoIdOrNull
import kotlin.math.roundToLong

private class YouTubeAudioBridge(
    private val onState: (String, Int) -> Unit,
    private val onProgress: (String, Long, Long) -> Unit,
    private val onError: (String, String) -> Unit
) {
    @JavascriptInterface
    fun onPlayerState(videoId: String, state: Int) {
        onState(videoId, state)
    }

    @JavascriptInterface
    fun onProgress(videoId: String, currentSec: Double, durationSec: Double) {
        if (!currentSec.isNaN() && !currentSec.isInfinite() &&
            !durationSec.isNaN() && !durationSec.isInfinite() && durationSec > 0.0
        ) {
            onProgress(
                videoId,
                (currentSec * 1000.0).roundToLong().coerceAtLeast(0L),
                (durationSec * 1000.0).roundToLong().coerceAtLeast(0L)
            )
        }
    }

    @JavascriptInterface
    fun onPlayerError(videoId: String, error: String) {
        onError(videoId, error)
    }
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface", "ClickableViewAccessibility")
@Composable
fun YouTubeWebPlayerHost(
    playerViewModel: PlayerViewModel,
    modifier: Modifier = Modifier
) {
    val playback by playerViewModel.playbackState.collectAsState()
    val activeVideoId = playback.currentSong?.youtubeVideoIdOrNull()
    val safeActiveVideoId = remember(activeVideoId) {
        activeVideoId?.filter { it.isLetterOrDigit() || it == '-' || it == '_' }?.takeIf { it.isNotEmpty() }
    }

    var hasInitializedYouTube by remember { mutableStateOf(false) }
    LaunchedEffect(safeActiveVideoId) {
        if (safeActiveVideoId != null) {
            hasInitializedYouTube = true
        }
    }

    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val focusListener = remember(playerViewModel) {
        AudioManager.OnAudioFocusChangeListener { focusChange ->
            if (focusChange == AudioManager.AUDIOFOCUS_LOSS ||
                focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
            ) {
                playerViewModel.pauseFromAudioFocus()
            }
        }
    }
    val focusRequest = remember(focusListener) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener)
            .build()
    }

    LaunchedEffect(playback.isYouTubeTrack, playback.isPlaying) {
        if (playback.isYouTubeTrack && playback.isPlaying) {
            audioManager.requestAudioFocus(focusRequest)
        } else {
            audioManager.abandonAudioFocusRequest(focusRequest)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioManager.abandonAudioFocusRequest(focusRequest)
        }
    }

    if (!hasInitializedYouTube || safeActiveVideoId == null) return

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedVideoId by remember { mutableStateOf<String?>(null) }
    var initialHtmlLoaded by remember { mutableStateOf(false) }

    val initialVideoId = remember { safeActiveVideoId ?: "" }
    val embedHtml = remember(initialVideoId) {
        """
        <!DOCTYPE html>
        <html>
          <body style="margin:0;padding:0;background:#000;overflow:hidden;">
            <div id="player" style="position:fixed;inset:0;width:100%;height:100%;"></div>
            <script src="https://www.youtube.com/iframe_api"></script>
            <script>
              var ytPlayer = null;
              var playerReady = false;
              var activeVid = '$initialVideoId';
              var wantsPlay = true;
              var targetRate = 1.0;
              var pauseRecoveryPending = false;
              var lastPauseRecoveryAt = 0;

              function emitState(code) {
                if (window.ReSicBridge && activeVid) {
                  window.ReSicBridge.onPlayerState(activeVid, code);
                }
              }

              function reportPlayerError(context, err) {
                var detail = context + ': ' + (err && err.message ? err.message : String(err));
                console.error('[ReSicYT] ' + detail);
                if (window.ReSicBridge && activeVid) {
                  window.ReSicBridge.onPlayerError(activeVid, detail);
                }
              }

              function recoverUnexpectedPause() {
                if (pauseRecoveryPending || !wantsPlay) return;
                if (Date.now() - lastPauseRecoveryAt < 10000) {
                  reportPlayerError('unexpected pause', 'YouTube paused while playback was requested');
                  return;
                }

                pauseRecoveryPending = true;
                var recoveryVideoId = activeVid;
                window.setTimeout(function() {
                  pauseRecoveryPending = false;
                  if (activeVid !== recoveryVideoId || !wantsPlay || !playerReady || !ytPlayer) return;
                  try {
                    if (!ytPlayer.getPlayerState || ytPlayer.getPlayerState() !== 2) return;
                    lastPauseRecoveryAt = Date.now();
                    console.warn('[ReSicYT] Unexpected pause; requesting playback once more');
                    ytPlayer.playVideo();
                    window.setTimeout(function() {
                      if (activeVid === recoveryVideoId && wantsPlay &&
                          ytPlayer && ytPlayer.getPlayerState &&
                          ytPlayer.getPlayerState() === 2) {
                        reportPlayerError('unexpected pause', 'YouTube remained paused after a playback retry');
                      }
                    }, 1500);
                  } catch (e) {
                    reportPlayerError('unexpected pause recovery', e);
                  }
                }, 500);
              }

              function onYouTubeIframeAPIReady() {
                ytPlayer = new YT.Player('player', {
                  width: '100%',
                  height: '100%',
                  host: 'https://www.youtube-nocookie.com',
                  videoId: activeVid,
                  playerVars: {
                    autoplay: 1,
                    enablejsapi: 1,
                    origin: 'https://www.youtube-nocookie.com',
                    rel: 0,
                    modestbranding: 1,
                    playsinline: 1
                  },
                  events: {
                    onReady: function(ev) {
                      playerReady = true;
                      try { ev.target.setPlaybackRate(targetRate); }
                      catch (e) { console.warn('[ReSicYT] playback rate:', e); }
                      if (wantsPlay && activeVid) {
                        try { ev.target.playVideo(); }
                        catch (e) { reportPlayerError('onReady play', e); }
                      } else {
                        try { ev.target.pauseVideo(); }
                        catch (e) { console.warn('[ReSicYT] initial pause:', e); }
                      }
                    },
                    onStateChange: function(ev) {
                      if (ev.data === 1) pauseRecoveryPending = false;
                      if (ev.data === 2 && wantsPlay) {
                        recoverUnexpectedPause();
                        return;
                      }
                      emitState(ev.data);
                      if ((ev.data === 5 || ev.data === -1) && wantsPlay && activeVid) {
                        try { ev.target.playVideo(); } catch (e) { reportPlayerError('onStateChange', e); }
                      }
                    },
                    onError: function(ev) {
                      if (window.ReSicBridge && activeVid) {
                        window.ReSicBridge.onPlayerError(activeVid, String(ev.data));
                      }
                    }
                  }
                });
              }

              window.resicLoad = function(vid, shouldPlay, rate) {
                activeVid = vid || '';
                wantsPlay = !!shouldPlay;
                targetRate = rate || 1.0;
                pauseRecoveryPending = false;
                lastPauseRecoveryAt = 0;
                if (!playerReady || !ytPlayer) return;
                try {
                  if (!activeVid) {
                    ytPlayer.pauseVideo();
                    return;
                  }
                  try { ytPlayer.loadVideoById(activeVid); }
                  catch (e) { reportPlayerError('resicLoad', e); return; }
                  try { ytPlayer.setPlaybackRate(targetRate); }
                  catch (e) { console.warn('[ReSicYT] playback rate:', e); }
                  if (wantsPlay) {
                    try { ytPlayer.playVideo(); }
                    catch (e) { reportPlayerError('resicLoad play', e); }
                  } else {
                    try { ytPlayer.pauseVideo(); }
                    catch (e) { console.warn('[ReSicYT] pause:', e); }
                  }
                } catch (e) { reportPlayerError('resicLoad', e); }
              };

              window.resicPlay = function() {
                wantsPlay = true;
                pauseRecoveryPending = false;
                lastPauseRecoveryAt = 0;
                if (playerReady && ytPlayer) {
                  try { ytPlayer.playVideo(); } catch (e) { reportPlayerError('resicPlay', e); }
                }
              };

              window.resicPause = function() {
                wantsPlay = false;
                pauseRecoveryPending = false;
                if (playerReady && ytPlayer) {
                  try { ytPlayer.pauseVideo(); }
                  catch (e) { console.warn('[ReSicYT] pause:', e); }
                }
              };

              window.resicSeek = function(sec) {
                if (playerReady && ytPlayer) {
                  try { ytPlayer.seekTo(sec, true); }
                  catch (e) { console.warn('[ReSicYT] seek:', e); }
                }
              };

              window.resicSetRate = function(rate) {
                targetRate = rate || 1.0;
                if (playerReady && ytPlayer) {
                  try { ytPlayer.setPlaybackRate(targetRate); }
                  catch (e) { console.warn('[ReSicYT] playback rate:', e); }
                }
              };

              setInterval(function() {
                if (!playerReady || !ytPlayer || !activeVid) return;
                try {
                  if (ytPlayer.getPlayerState && ytPlayer.getPlayerState() === 1) {
                    var cur = ytPlayer.getCurrentTime ? ytPlayer.getCurrentTime() : 0;
                    var dur = ytPlayer.getDuration ? ytPlayer.getDuration() : 0;
                    if (window.ReSicBridge && dur > 0) {
                      window.ReSicBridge.onProgress(activeVid, cur, dur);
                    }
                  }
                } catch (e) {
                  console.warn('[ReSicYT] progress poll:', e && e.message ? e.message : e);
                }
              }, 500);
            </script>
          </body>
        </html>
        """.trimIndent()
    }

    LaunchedEffect(safeActiveVideoId, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (safeActiveVideoId == null) {
            if (lastLoadedVideoId != null) {
                lastLoadedVideoId = null
                wv.evaluateJavascript("window.resicPause && window.resicPause();", null)
            }
            return@LaunchedEffect
        }
        if (!initialHtmlLoaded) {
            initialHtmlLoaded = true
            lastLoadedVideoId = safeActiveVideoId
        } else if (lastLoadedVideoId != safeActiveVideoId) {
            lastLoadedVideoId = safeActiveVideoId
            val shouldPlay = playback.isPlaying
            val speed = playback.playbackSpeed
            wv.evaluateJavascript(
                "window.resicLoad && window.resicLoad('$safeActiveVideoId', $shouldPlay, $speed);",
                null
            )
        }
    }

    LaunchedEffect(webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        playerViewModel.youTubeCommands.collect { cmd ->
            when (cmd) {
                is YouTubePlayerCommand.SetPlaying -> {
                    val fn = if (cmd.playing) "window.resicPlay && window.resicPlay();"
                    else "window.resicPause && window.resicPause();"
                    wv.evaluateJavascript(fn, null)
                }
                is YouTubePlayerCommand.SeekTo -> {
                    wv.evaluateJavascript("window.resicSeek && window.resicSeek(${cmd.seconds});", null)
                }
                is YouTubePlayerCommand.SetPlaybackRate -> {
                    wv.evaluateJavascript("window.resicSetRate && window.resicSetRate(${cmd.rate});", null)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    // Visible, unobstructed embedded YouTube player surface (>= 200x200dp per YouTube embed policy)
    val playerShape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(width = 240.dp, height = 200.dp)
            .clip(playerShape)
            .background(Color.Black)
            .border(1.dp, Color.White.copy(alpha = 0.14f), playerShape)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    isFocusable = true
                    isFocusableInTouchMode = true
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    webChromeClient = object : WebChromeClient() {
                        override fun getDefaultVideoPoster(): Bitmap =
                            Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                val currentId = lastLoadedVideoId
                                if (currentId != null) {
                                    val detail = error?.let {
                                        "WebView ${it.errorCode}: ${it.description}"
                                    } ?: "WebView failed to load the player."
                                    playerViewModel.onYouTubeError(currentId, detail)
                                }
                            }
                        }
                    }
                    addJavascriptInterface(
                        YouTubeAudioBridge(
                            onState = { vid, code ->
                                post { playerViewModel.onYouTubeStateChanged(vid, code) }
                            },
                            onProgress = { vid, posMs, durMs ->
                                post { playerViewModel.onYouTubeProgress(vid, posMs, durMs) }
                            },
                            onError = { vid, error ->
                                post { playerViewModel.onYouTubeError(vid, error) }
                            }
                        ),
                        "ReSicBridge"
                    )
                    loadDataWithBaseURL(
                        "https://www.youtube-nocookie.com",
                        embedHtml,
                        "text/html",
                        "utf-8",
                        null
                    )
                    webViewRef = this
                }
            }
        )
    }
}
