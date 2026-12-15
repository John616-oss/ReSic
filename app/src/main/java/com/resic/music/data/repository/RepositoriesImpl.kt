package com.resic.music.data.repository

import com.resic.music.BuildConfig
import com.resic.music.data.local.datastore.SettingsDataStore
import com.resic.music.data.local.db.FavoriteDao
import com.resic.music.data.local.db.FavoriteEntity
import com.resic.music.data.local.db.HistoryDao
import com.resic.music.data.local.db.PlaybackHistoryEntity
import com.resic.music.data.local.db.PlaylistDao
import com.resic.music.data.local.db.PlaylistEntity
import com.resic.music.data.local.db.PlaylistSongCrossRef
import com.resic.music.data.local.db.RecentlyPlayedEntity
import com.resic.music.data.local.db.SearchHistoryEntity
import com.resic.music.data.local.db.SongDao
import com.resic.music.data.local.db.SongEntity
import com.resic.music.data.local.mediastore.LocalMusicScanner
import com.resic.music.data.remote.YouTubeApiService
import com.resic.music.domain.model.AppSettings
import com.resic.music.domain.model.ListeningStats
import com.resic.music.domain.model.OnlineVideoItem
import com.resic.music.domain.model.Playlist
import com.resic.music.domain.model.Song
import com.resic.music.domain.model.SortOrder
import com.resic.music.domain.repository.DiscoveryRepository
import com.resic.music.domain.repository.MusicRepository
import com.resic.music.domain.repository.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private fun SongEntity.toDomain(): Song = Song(
    id = id,
    title = title,
    artist = artist,
    album = album,
    albumId = albumId,
    durationMs = durationMs,
    contentUri = contentUri,
    artworkUri = artworkUri,
    mimeType = mimeType,
    bitrate = bitrate,
    sizeBytes = sizeBytes,
    folderPath = folderPath,
    dateAddedSec = dateAddedSec,
    genre = genre
)

@Singleton
class MusicRepositoryImpl @Inject constructor(
    private val songDao: SongDao,
    private val playlistDao: PlaylistDao,
    private val favoriteDao: FavoriteDao,
    private val historyDao: HistoryDao,
    private val localScanner: LocalMusicScanner
) : MusicRepository {

    override fun observeLocalSongs(sortOrder: SortOrder): Flow<List<Song>> {
        val source = when (sortOrder) {
            SortOrder.TITLE -> songDao.observeAllByTitle()
            SortOrder.ARTIST -> songDao.observeAllByArtist()
            SortOrder.ALBUM -> songDao.observeAllByAlbum()
            SortOrder.RECENTLY_ADDED -> songDao.observeAllByRecentlyAdded()
        }
        return source.map { list -> list.map { it.toDomain() } }
    }

    override suspend fun scanDeviceMusic(): Result<Int> = runCatching {
        val scanned = localScanner.scanAudioFiles()
        songDao.upsertAll(scanned)
        if (scanned.isNotEmpty()) {
            songDao.deleteMissing(scanned.map { it.id })
        }
        scanned.size
    }

    override fun observeFavorites(): Flow<List<Song>> =
        favoriteDao.observeFavoriteSongs().map { list -> list.map { it.toDomain() } }

    override fun observeFavoriteIds(): Flow<Set<Long>> =
        favoriteDao.observeFavoriteIds().map { it.toSet() }

    override suspend fun toggleFavorite(songId: Long) {
        if (favoriteDao.isFavorite(songId)) {
            favoriteDao.delete(songId)
        } else {
            favoriteDao.insert(FavoriteEntity(songId = songId))
        }
    }

    override fun observePlaylists(): Flow<List<Playlist>> =
        playlistDao.observePlaylists().map { entities ->
            entities.map { entity ->
                val count = playlistDao.observeSongCount(entity.id).first()
                Playlist(
                    id = entity.id,
                    name = entity.name,
                    description = entity.description,
                    songCount = count,
                    createdAt = entity.createdAt
                )
            }
        }

    override fun observePlaylistSongs(playlistId: Long): Flow<List<Song>> =
        playlistDao.observePlaylistSongs(playlistId).map { list -> list.map { it.toDomain() } }

    override suspend fun createPlaylist(name: String, description: String): Long =
        playlistDao.insertPlaylist(PlaylistEntity(name = name, description = description))

    override suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        playlistDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = playlistId, songId = songId))
    }

    override suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        playlistDao.removeSongFromPlaylist(playlistId, songId)
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    override fun observeRecentlyPlayed(): Flow<List<Song>> =
        historyDao.observeRecentlyPlayed().map { list -> list.map { it.toDomain() } }

    override fun observeListeningStats(): Flow<ListeningStats> =
        combine(historyDao.observeHistory(), songDao.observeAllByTitle()) { history, songs ->
            val songMap = songs.associateBy { it.id }
            val totalMinutes = history.sumOf { it.durationListenedMs } / 60_000L
            val artistCounts = mutableMapOf<String, Int>()
            history.forEach { entry ->
                songMap[entry.songId]?.artist?.let { artist ->
                    artistCounts[artist] = (artistCounts[artist] ?: 0) + 1
                }
            }
            val topArtist = artistCounts.maxByOrNull { it.value }?.key ?: "—"
            ListeningStats(
                totalMinutes = totalMinutes,
                totalSongsPlayed = history.size,
                uniqueArtists = artistCounts.size,
                topArtist = topArtist
            )
        }

    override suspend fun recordPlayback(songId: Long, durationListenedMs: Long) {
        val now = System.currentTimeMillis()
        historyDao.insertHistory(
            PlaybackHistoryEntity(
                songId = songId,
                playedAt = now,
                durationListenedMs = durationListenedMs
            )
        )
        historyDao.upsertRecentlyPlayed(
            RecentlyPlayedEntity(songId = songId, lastPlayedAt = now)
        )
    }

    override suspend fun recordYouTubePlayback(video: OnlineVideoItem) {
        val onlineId = -(abs(video.videoId.hashCode().toLong()) + 10_000L)
        val nowSec = System.currentTimeMillis() / 1000L
        songDao.upsertSong(
            SongEntity(
                id = onlineId,
                title = video.title,
                artist = video.channelTitle,
                album = "YouTube Music",
                albumId = 0L,
                durationMs = 210_000L,
                contentUri = "youtube://${video.videoId}",
                artworkUri = video.thumbnailUrl,
                mimeType = "audio/youtube",
                bitrate = 0,
                sizeBytes = 0L,
                folderPath = "/YouTube Music",
                dateAddedSec = nowSec,
                genre = "YouTube Music"
            )
        )
        recordPlayback(onlineId, 210_000L)
    }

    override fun observeSearchHistory(): Flow<List<String>> = historyDao.observeSearchHistory()

    override suspend fun recordSearchQuery(query: String) {
        historyDao.upsertSearch(SearchHistoryEntity(query = query, searchedAt = System.currentTimeMillis()))
    }

    override suspend fun clearSearchHistory() {
        historyDao.clearSearchHistory()
    }
}

@Singleton
class DiscoveryRepositoryImpl @Inject constructor(
    private val apiService: YouTubeApiService
) : DiscoveryRepository {

    override suspend fun searchYouTubeMusic(
        query: String,
        pageToken: String?
    ): Result<Pair<List<OnlineVideoItem>, String?>> = runCatching {
        val key = BuildConfig.YOUTUBE_API_KEY
        require(key.isNotBlank()) { "YouTube API key not configured in local.properties or CI secrets." }
        val response = apiService.searchVideos(
            query = query,
            pageToken = pageToken,
            apiKey = key
        )
        val videoIds = response.items.mapNotNull { it.id?.videoId }
        val detailsMap = if (videoIds.isNotEmpty()) {
            runCatching {
                apiService.getVideoDetails(ids = videoIds.joinToString(","), apiKey = key)
                    .items.mapNotNull { item -> item.id?.let { it to item } }.toMap()
            }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }

        val items = response.items.mapNotNull { item ->
            val vid = item.id?.videoId ?: return@mapNotNull null
            val detail = detailsMap[vid]
            val snip = detail?.snippet ?: item.snippet ?: return@mapNotNull null
            val rawChannel = cleanEntities(snip.channelTitle ?: "YouTube Music")
            val isTopic = rawChannel.endsWith(" - Topic", ignoreCase = true)
            val cleanArtist = if (isTopic) rawChannel.removeSuffix(" - Topic").trim() else rawChannel
            val cleanTitle = cleanEntities(snip.title ?: "Untitled")
            val cleanDesc = cleanEntities(snip.description ?: "")
            OnlineVideoItem(
                videoId = vid,
                title = cleanTitle,
                channelTitle = cleanArtist,
                thumbnailUrl = snip.thumbnails?.high?.url ?: snip.thumbnails?.medium?.url ?: "",
                publishedAt = snip.publishedAt?.take(10) ?: "",
                description = cleanDesc
            )
        }.sortedByDescending { scoreYouTubeMusic(it, query) }

        items to response.nextPageToken
    }

    override suspend fun getPersonalizedRecommendations(
        seedQueries: List<String>,
        excludeVideoIds: Set<String>
    ): Result<List<OnlineVideoItem>> = runCatching {
        val collected = mutableListOf<OnlineVideoItem>()
        for (seed in seedQueries.take(2)) {
            val batch = searchYouTubeMusic(seed, null).getOrThrow().first
            collected.addAll(batch)
        }
        val unique = collected.distinctBy { it.videoId }
        val fresh = unique.filter { it.videoId !in excludeVideoIds }
        (if (fresh.size >= 6) fresh else fresh + unique.filter { it.videoId in excludeVideoIds })
            .take(6)
    }

    private fun cleanEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    private fun scoreYouTubeMusic(item: OnlineVideoItem, query: String): Int {
        val q = query.lowercase()
        val t = item.title.lowercase()
        val d = item.description.lowercase()
        val c = item.channelTitle.lowercase()
        var score = 0
        if (d.contains("provided to youtube by")) score += 110
        if (d.contains("auto-generated by youtube")) score += 90
        if (c.contains("official") || c.contains("vevo")) score += 50
        if (t.contains("official audio")) score += 65
        if (t.contains("official music video") || t.contains("official video")) score += 45
        listOf("karaoke", "flashmob", "flash mob", "reaction", "tutorial", "lesson").forEach { noise ->
            if ((t.contains(noise) || d.contains(noise)) && !q.contains(noise)) score -= 90
        }
        return score
    }
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: SettingsDataStore
) : SettingsRepository {
    override fun observeSettings(): Flow<AppSettings> = dataStore.settingsFlow
    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        dataStore.update(transform)
    }
}
