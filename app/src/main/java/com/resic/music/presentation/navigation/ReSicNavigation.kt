package com.resic.music.presentation.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.resic.music.presentation.components.BottomTab
import com.resic.music.presentation.components.FloatingBottomNav
import com.resic.music.presentation.components.FloatingMiniPlayer
import com.resic.music.presentation.home.HomeScreen
import com.resic.music.presentation.library.LibraryScreen
import com.resic.music.presentation.localmusic.LocalMusicScreen
import com.resic.music.presentation.player.NowPlayingScreen
import com.resic.music.presentation.player.PlayerViewModel
import com.resic.music.presentation.search.SearchScreen
import com.resic.music.presentation.settings.SettingsScreen

@Composable
fun ReSicRootShell(playerViewModel: PlayerViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    var activeTab by remember { mutableStateOf(BottomTab.HOME) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    val playback by playerViewModel.playbackState.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (showSettings) {
            SettingsScreen(onBack = { showSettings = false })
        } else {
            NavHost(
                navController = navController,
                startDestination = BottomTab.HOME.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(BottomTab.HOME.route) {
                    HomeScreen(
                        onOpenSettings = { showSettings = true },
                        onOpenEqualizer = { showSettings = true },
                        onNavigateLocal = {
                            activeTab = BottomTab.LOCAL
                            navController.navigate(BottomTab.LOCAL.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onNavigateSearch = {
                            activeTab = BottomTab.SEARCH
                            navController.navigate(BottomTab.SEARCH.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
                composable(BottomTab.LIBRARY.route) { LibraryScreen() }
                composable(BottomTab.LOCAL.route) { LocalMusicScreen() }
                composable(BottomTab.SEARCH.route) { SearchScreen() }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                val progress = if (playback.durationMs > 0L) {
                    playback.positionMs.toFloat() / playback.durationMs.toFloat()
                } else 0f

                FloatingMiniPlayer(
                    song = playback.currentSong,
                    isPlaying = playback.isPlaying,
                    progress = progress,
                    onTogglePlay = playerViewModel::togglePlayPause,
                    onNext = playerViewModel::next,
                    onExpand = { showNowPlaying = true }
                )

                FloatingBottomNav(
                    activeTab = activeTab,
                    onSelectTab = { tab ->
                        activeTab = tab
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }

        if (showNowPlaying && playback.currentSong != null) {
            NowPlayingScreen(onClose = { showNowPlaying = false })
        }
    }
}
