package com.resic.music.presentation.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.resic.music.domain.model.LyricLine
import com.resic.music.domain.model.SongLyrics
import com.resic.music.presentation.components.ReSicGlassPillButton
import com.resic.music.utils.LrcParser
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
internal fun LyricsStageContent(
    lyrics: SongLyrics?,
    loading: Boolean,
    positionMs: StateFlow<Long>,
    animateScroll: Boolean,
    onSeekMs: (Long) -> Unit,
    onRetry: () -> Unit
) {
    val lines = lyrics?.syncedLines.orEmpty()
    val activeIndex by rememberActiveLyricIndex(lines, positionMs)
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex, lines.size) {
        if (activeIndex >= 0 && lines.isNotEmpty()) {
            val target = (activeIndex - 1).coerceAtLeast(0)
            if (animateScroll) {
                listState.animateScrollToItem(target)
            } else {
                listState.scrollToItem(target)
            }
        }
    }

    when {
        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.dp
                )
                Text(
                    text = "Searching synchronized lyrics...",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.75f)
                )
            }
        }

        lines.isNotEmpty() -> LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            itemsIndexed(
                items = lines,
                key = { index, line -> "${line.timeMs}:$index" },
                contentType = { _, _ -> "lyric-line" }
            ) { idx, line ->
                val isActive = idx == activeIndex
                Text(
                    text = line.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSeekMs(line.timeMs) },
                    style = if (isActive) {
                        MaterialTheme.typography.titleMedium.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 25.sp
                        )
                    } else {
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 21.sp
                        )
                    },
                    color = if (isActive) Color.White else Color.White.copy(alpha = 0.70f)
                )
            }
        }

        !lyrics?.plainLyrics.isNullOrBlank() -> Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = lyrics?.plainLyrics.orEmpty(),
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                color = Color.White.copy(alpha = 0.85f)
            )
        }

        lyrics?.instrumental == true -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White)
                Text("Instrumental Recording", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    "No vocals detected for this track.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.75f)
                )
            }
        }

        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.FormatQuote, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                Text("Lyrics unavailable", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Text(
                    "Tap retry once connected or switch songs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.75f)
                )
                ReSicGlassPillButton(
                    text = "Retry Lyrics",
                    icon = Icons.Rounded.Refresh,
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
internal fun LyricsPreviewText(
    lyrics: SongLyrics?,
    loading: Boolean,
    positionMs: StateFlow<Long>,
    modifier: Modifier = Modifier
) {
    val lines = lyrics?.syncedLines.orEmpty()
    val activeIndex by rememberActiveLyricIndex(lines, positionMs)
    val preview = when {
        loading -> "Syncing lyrics..."
        lyrics == null -> "Tap to open lyrics"
        lines.isNotEmpty() -> lines.getOrNull(activeIndex)?.text ?: lines.first().text
        lyrics.instrumental -> "Instrumental track"
        !lyrics.plainLyrics.isNullOrBlank() -> lyrics.plainLyrics
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: "View synchronized lyrics"
        else -> "Lyrics unavailable for this track"
    }

    Text(
        text = preview,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.78f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
internal fun FullscreenLyricsSpotlight(
    lyrics: SongLyrics?,
    loading: Boolean,
    positionMs: StateFlow<Long>,
    animationsEnabled: Boolean,
    onSeekMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val lines = lyrics?.syncedLines.orEmpty()
    val activeIndex by rememberActiveLyricIndex(lines, positionMs)

    when {
        loading -> Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(26.dp),
                strokeWidth = 2.dp
            )
        }

        lines.isNotEmpty() -> Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val currentIndex = activeIndex.coerceIn(0, lines.lastIndex)
            lines.getOrNull(currentIndex - 1)?.let { previous ->
                Text(
                    text = previous.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSeekMs(previous.timeMs) },
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    color = Color.White.copy(alpha = 0.50f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            AnimatedContent(
                targetState = currentIndex,
                transitionSpec = {
                    fadeIn(tween(if (animationsEnabled) 260 else 0)) togetherWith
                        fadeOut(tween(if (animationsEnabled) 180 else 0))
                },
                label = "fullscreenLyricLine"
            ) { lineIndex ->
                val current = lines[lineIndex]
                Text(
                    text = current.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSeekMs(current.timeMs) },
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            lines.getOrNull(currentIndex + 1)?.let { next ->
                Text(
                    text = next.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSeekMs(next.timeMs) },
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    color = Color.White.copy(alpha = 0.70f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        !lyrics?.plainLyrics.isNullOrBlank() -> Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = lyrics?.plainLyrics.orEmpty(),
                modifier = Modifier.fillMaxWidth(),
                fontSize = 24.sp,
                lineHeight = 32.sp,
                color = Color.White,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        else -> Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = if (lyrics?.instrumental == true) "Instrumental track" else "Lyrics unavailable",
                fontSize = 20.sp,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun rememberActiveLyricIndex(
    lines: List<LyricLine>,
    positionMs: StateFlow<Long>
): State<Int> {
    val indexFlow = remember(lines, positionMs) {
        positionMs
            .map { timeMs -> LrcParser.findActiveIndex(lines, timeMs) }
            .distinctUntilChanged()
    }
    return indexFlow.collectAsStateWithLifecycle(
        initialValue = LrcParser.findActiveIndex(lines, positionMs.value)
    )
}
