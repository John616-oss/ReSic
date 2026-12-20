package com.resic.music.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        FavoriteEntity::class,
        PlaybackHistoryEntity::class,
        RecentlyPlayedEntity::class,
        SearchHistoryEntity::class,
        AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = true
)
/**
 * When bumping [version]:
 * 1. Update entities/columns and increment `version`.
 * 2. Run `./gradlew kspDebugKotlin` to generate the new schema JSON in `app/schemas/`.
 * 3. Add a `Migration(from, to)` object and register it in `DatabaseModule.provideDatabase`.
 * 4. Commit the updated schema JSON and migration together; never rely on destructive fallback.
 */
abstract class ReSicDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun historyDao(): HistoryDao
}
