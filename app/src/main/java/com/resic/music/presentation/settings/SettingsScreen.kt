package com.resic.music.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.resic.music.domain.model.AccentTheme
import com.resic.music.domain.model.AppSettings
import com.resic.music.domain.repository.SettingsRepository
import com.resic.music.presentation.theme.glassPanel
import com.resic.music.service.AudioEffectsManager
import com.resic.music.service.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val audioEffectsManager: AudioEffectsManager,
    private val playbackController: PlaybackController
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings { prev ->
                val next = transform(prev)
                audioEffectsManager.applyConfig(next.equalizer)
                playbackController.setPlaybackSpeed(next.equalizer.playbackSpeed)
                next
            }
        }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text("Settings & Audio", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().glassPanel(RoundedCornerShape(22.dp), 0.06f).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Audio & Equalizer", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Equalizer & Effects", color = Color.White)
                    Switch(
                        checked = settings.equalizer.enabled,
                        onCheckedChange = { enabled ->
                            viewModel.update { it.copy(equalizer = it.equalizer.copy(enabled = enabled)) }
                        }
                    )
                }
                Text("Bass Boost (${settings.equalizer.bassBoostStrength / 10}%)", color = Color(0xFFA1A1AA))
                Slider(
                    value = settings.equalizer.bassBoostStrength.toFloat(),
                    onValueChange = { v ->
                        viewModel.update {
                            it.copy(equalizer = it.equalizer.copy(bassBoostStrength = v.toInt().toShort()))
                        }
                    },
                    valueRange = 0f..1000f
                )
                Text("Playback Speed (${String.format("%.2fx", settings.equalizer.playbackSpeed)})", color = Color(0xFFA1A1AA))
                Slider(
                    value = settings.equalizer.playbackSpeed,
                    onValueChange = { spd ->
                        viewModel.update { it.copy(equalizer = it.equalizer.copy(playbackSpeed = spd)) }
                    },
                    valueRange = 0.5f..2.0f
                )
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().glassPanel(RoundedCornerShape(22.dp), 0.06f).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pure Black AMOLED (#000000)", color = Color.White)
                    Switch(
                        checked = settings.pureBlackAmoled,
                        onCheckedChange = { v -> viewModel.update { it.copy(pureBlackAmoled = v) } }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentTheme.entries.forEach { accent ->
                        FilterChip(
                            selected = settings.accentTheme == accent,
                            onClick = { viewModel.update { it.copy(accentTheme = accent) } },
                            label = { Text(accent.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().glassPanel(RoundedCornerShape(22.dp), 0.06f).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("About ReSic", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("ReSic Music Player v1.0.0", color = Color(0xFFD4D4D8))
                Text(
                    "Built with Jetpack Compose, Media3 ExoPlayer, Room, DataStore, and YouTube Data API v3.",
                    color = Color(0xFFA1A1AA),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
