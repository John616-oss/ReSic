package com.resic.music.presentation.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.resic.music.presentation.components.BottomTab
import com.resic.music.presentation.components.FloatingBottomNav
import com.resic.music.presentation.components.FloatingMiniPlayer
import com.resic.music.presentation.components.YouTubeWebPlayerHost
import com.resic.music.presentation.home.HomeScreen
import com.resic.music.presentation.library.LibraryScreen
import com.resic.music.presentation.localmusic.LocalMusicScreen
import com.resic.music.presentation.player.NowPlayingScreen
import com.resic.music.presentation.player.PlayerViewModel
import com.resic.music.presentation.search.SearchScreen
import com.resic.music.presentation.settings.SettingsScreen
import com.resic.music.presentation.settings.SettingsSection

@Composable
fun ReSicRootShell(playerViewModel: PlayerViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    var activeTab by remember { mutableStateOf(BottomTab.HOME) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var settingsSection by remember { mutableStateOf(SettingsSection.AUDIO) }

    val playback by playerViewModel.nowPlayingState.collectAsStateWithLifecycle()
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomClearance = navBarInset +
        (if (playback.currentSong != null) 156.dp else 96.dp) +
        (if (playback.playbackError != null) 64.dp else 0.dp)

    val navigateToTab: (BottomTab) -> Unit = { tab ->
        activeTab = tab
        navController.navigate(tab.route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (showSettings) {
            SettingsScreen(
                initialSection = settingsSection,
                onBack = { showSettings = false },
                onOpenLocalScanner = {
                    showSettings = false
                    navigateToTab(BottomTab.LOCAL)
                }
            )
        } else {
            NavHost(
                navController = navController,
                startDestination = BottomTab.HOME.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(BottomTab.HOME.route) {
                    HomeScreen(
                        bottomClearance = bottomClearance,
                        onOpenSettings = {
                            settingsSection = SettingsSection.APPEARANCE
                            showSettings = true
                        },
                        onOpenEqualizer = {
                            settingsSection = SettingsSection.AUDIO
                            showSettings = true
                        },
                        onNavigateLocal = { navigateToTab(BottomTab.LOCAL) },
                        onNavigateSearch = { navigateToTab(BottomTab.SEARCH) }
                    )
                }
                composable(BottomTab.LIBRARY.route) {
                    LibraryScreen(bottomClearance = bottomClearance)
                }
                composable(BottomTab.LOCAL.route) {
                    LocalMusicScreen(bottomClearance = bottomClearance)
                }
                composable(BottomTab.SEARCH.route) {
                    SearchScreen(bottomClearance = bottomClearance)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                playback.playbackError?.let { error ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = error,
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = playerViewModel::clearPlaybackError
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss playback error",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                FloatingMiniPlayerWithProgress(
                    playerViewModel = playerViewModel,
                    song = playback.currentSong,
                    isPlaying = playback.isPlaying,
                    onTogglePlay = playerViewModel::togglePlayPause,
                    onNext = playerViewModel::next,
                    onExpand = { showNowPlaying = true }
                )

                if (playback.currentSong != null) {
                    Spacer(Modifier.height(4.dp))
                }

                FloatingBottomNav(
                    activeTab = activeTab,
                    onSelectTab = navigateToTab
                )
            }
        }

        if (showNowPlaying && playback.currentSong != null) {
            NowPlayingScreen(
                activeTab = activeTab,
                onClose = { showNowPlaying = false },
                onNavigateTab = { tab ->
                    showNowPlaying = false
                    navigateToTab(tab)
                },
                onOpenEqualizer = {
                    showNowPlaying = false
                    settingsSection = SettingsSection.AUDIO
                    showSettings = true
                }
            )
        }

        // Rendered above screen content so the YouTube embed stays visible and unobstructed.
        YouTubeWebPlayerHost(
            playerViewModel = playerViewModel,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 56.dp, end = 12.dp)
        )
    }
}

@Composable
private fun FloatingMiniPlayerWithProgress(
    playerViewModel: PlayerViewModel,
    song: com.resic.music.domain.model.Song?,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit
) {
    val positionMs by playerViewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val durationMs by playerViewModel.playbackDurationMs.collectAsStateWithLifecycle()
    val progress = if (durationMs > 0L) {
        positionMs.toFloat() / durationMs.toFloat()
    } else {
        0f
    }

    FloatingMiniPlayer(
        song = song,
        isPlaying = isPlaying,
        progress = progress,
        onTogglePlay = onTogglePlay,
        onNext = onNext,
        onExpand = onExpand
    )
}
