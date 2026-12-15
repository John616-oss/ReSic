package com.resic.music.di

import android.content.Context
import androidx.room.Room
import com.resic.music.data.local.db.FavoriteDao
import com.resic.music.data.local.db.HistoryDao
import com.resic.music.data.local.db.PlaylistDao
import com.resic.music.data.local.db.ReSicDatabase
import com.resic.music.data.local.db.SongDao
import com.resic.music.data.remote.YouTubeApiService
import com.resic.music.data.repository.DiscoveryRepositoryImpl
import com.resic.music.data.repository.MusicRepositoryImpl
import com.resic.music.data.repository.SettingsRepositoryImpl
import com.resic.music.domain.repository.DiscoveryRepository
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
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ReSicDatabase =
        Room.databaseBuilder(context, ReSicDatabase::class.java, "resic_music.db")
            .fallbackToDestructiveMigration()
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
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            .build()

    @Provides
    @Singleton
    fun provideYouTubeApiService(client: OkHttpClient): YouTubeApiService =
        Retrofit.Builder()
            .baseUrl("https://www.googleapis.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(YouTubeApiService::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton
    abstract fun bindMusicRepository(impl: MusicRepositoryImpl): MusicRepository

    @Binds @Singleton
    abstract fun bindDiscoveryRepository(impl: DiscoveryRepositoryImpl): DiscoveryRepository

    @Binds @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
