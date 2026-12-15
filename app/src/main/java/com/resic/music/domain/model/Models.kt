package com.resic.music.domain.model

enum class NowPlayingLayout {
    DEFAULT,
    VINYL,
    POSTER
}

enum class RepeatModeSetting {
    OFF,
    ALL,
    ONE
}

enum class SortOrder {
    TITLE,
    ARTIST,
    ALBUM,
    RECENTLY_ADDED
}

enum class AccentTheme {
    VIOLET,
    BLUE,
    SILVER
}

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: String,
    val artworkUri: String?,
    val mimeType: String,
    val bitrate: Int = 0,
    val sizeBytes: Long = 0,
    val folderPath: String = "",
    val dateAddedSec: Long = 0L,
    val genre: String = "Local Audio"
)

data class Playlist(
    val id: Long,
    val name: String,
    val description: String,
    val songCount: Int,
    val createdAt: Long
)

data class ListeningStats(
    val totalMinutes: Long,
    val totalSongsPlayed: Int,
    val uniqueArtists: Int,
    val topArtist: String
)

data class OnlineVideoItem(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val publishedAt: String,
    val description: String
)

data class EqualizerConfig(
    val enabled: Boolean = true,
    val presetIndex: Int = 0,
    val bandLevelsMb: List<Short> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Short = 250,
    val virtualizerStrength: Short = 250,
    val playbackSpeed: Float = 1.0f
)

data class AppSettings(
    val autoPlay: Boolean = true,
    val resumeLastPlayed: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val crossfadeSec: Int = 2,
    val defaultShuffle: Boolean = false,
    val defaultRepeat: RepeatModeSetting = RepeatModeSetting.OFF,
    val pureBlackAmoled: Boolean = true,
    val glassIntensity: Float = 0.68f,
    val accentTheme: AccentTheme = AccentTheme.VIOLET,
    val dynamicArtworkBackground: Boolean = true,
    val animationsEnabled: Boolean = true,
    val nowPlayingLayout: NowPlayingLayout = NowPlayingLayout.VINYL,
    val excludedFolders: Set<String> = emptySet(),
    val equalizer: EqualizerConfig = EqualizerConfig()
)
