package com.resic.music.di

import android.content.Context
import androidx.room.Room
import com.google.gson.Gson
import com.resic.music.data.local.db.FavoriteDao
import com.resic.music.data.local.db.HistoryDao
import com.resic.music.data.local.db.PlaylistDao
import com.resic.music.data.local.db.ReSicDatabase
import com.resic.music.data.local.db.SongDao
import com.resic.music.data.remote.ApiProtectionInterceptor
import com.resic.music.data.remote.ApiProtectionManager
import com.resic.music.data.remote.LyricsApiService
import com.resic.music.data.remote.YouTubeApiService
import com.resic.music.data.remote.createSanitizedHttpLoggingInterceptor
import com.resic.music.data.repository.DiscoveryRepositoryImpl
import com.resic.music.data.repository.LyricsRepositoryImpl
import com.resic.music.data.repository.MusicRepositoryImpl
import com.resic.music.data.repository.SettingsRepositoryImpl
import com.resic.music.domain.repository.DiscoveryRepository
import com.resic.music.domain.repository.LyricsRepository
import com.resic.music.domain.repository.MusicRepository
import com.resic.music.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ReSicDatabase =
        Room.databaseBuilder(context, ReSicDatabase::class.java, "resic_music.db")
            // Register explicit Migration(oldVersion, newVersion) instances here when bumping DB version.
            // Destructive fallback is intentionally omitted so user playlists/history are never dropped.
            .build()

    @Provides fun provideSongDao(db: ReSicDatabase): SongDao = db.songDao()
    @Provides fun providePlaylistDao(db: ReSicDatabase): PlaylistDao = db.playlistDao()
    @Provides fun provideFavoriteDao(db: ReSicDatabase): FavoriteDao = db.favoriteDao()
    @Provides fun provideHistoryDao(db: ReSicDatabase): HistoryDao = db.historyDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()

    @Provides
    @Singleton
    fun provideOkHttpClient(apiProtectionManager: ApiProtectionManager): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(ApiProtectionInterceptor(apiProtectionManager.coordinator))
            .addInterceptor(createSanitizedHttpLoggingInterceptor())
            .build()

    @Provides
    @Singleton
    fun provideYouTubeApiService(client: OkHttpClient, gson: Gson): YouTubeApiService =
        Retrofit.Builder()
            .baseUrl("https://www.googleapis.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(YouTubeApiService::class.java)

    @Provides
    @Singleton
    fun provideLyricsApiService(client: OkHttpClient, gson: Gson): LyricsApiService =
        Retrofit.Builder()
            .baseUrl("https://lrclib.net/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(LyricsApiService::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton
    abstract fun bindMusicRepository(impl: MusicRepositoryImpl): MusicRepository

    @Binds @Singleton
    abstract fun bindDiscoveryRepository(impl: DiscoveryRepositoryImpl): DiscoveryRepository

    @Binds @Singleton
    abstract fun bindLyricsRepository(impl: LyricsRepositoryImpl): LyricsRepository

    @Binds @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
