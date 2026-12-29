package com.beatwave.music.di

import android.content.Context
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.beatwave.music.constants.MaxSongCacheSizeKey
import com.beatwave.music.db.DatabaseDao
import com.beatwave.music.db.InternalDatabase
import com.beatwave.music.db.MusicDatabase
import com.beatwave.music.eq.EqualizerService
import com.beatwave.music.eq.data.EQProfileRepository
import com.beatwave.music.history.HistoryLocalDataSource
import com.beatwave.music.history.DataStoreListenHistorySettingsRepository
import com.beatwave.music.history.ListenHistoryRepository
import com.beatwave.music.history.ListenHistorySettingsRepository
import com.beatwave.music.history.RoomHistoryLocalDataSource
import com.beatwave.music.library.LocalPlaylistSongDataSource
import com.beatwave.music.library.MusicLibraryRemoteDataSource
import com.beatwave.music.library.MusicPlaylistRemoteDataSource
import com.music.innertube.InnertubeRepository
import com.music.innertube.YouTube
import com.music.innertube.library.InnertubeMusicLibraryDataSource
import com.music.innertube.library.InnertubeMusicPlaylistDataSource
import com.beatwave.music.library.DataStorePlaylistDisplayPreferencesRepository
import com.beatwave.music.library.DataStorePendingPlaylistDeletionRepository
import com.beatwave.music.library.PendingPlaylistDeletionRepository
import com.beatwave.music.library.PlaylistDisplayPreferencesRepository
import com.beatwave.music.library.PlaylistRepository
import com.beatwave.music.library.RoomPlaylistRepository
import com.beatwave.music.search.RoomSearchHistoryRepository
import com.beatwave.music.search.SearchHistoryRepository
import com.beatwave.music.search.DataStoreSearchHistorySettingsRepository
import com.beatwave.music.search.SearchHistorySettingsRepository
import com.beatwave.music.jam.JamManager
import com.beatwave.music.listentogether.ListenTogetherClient
import com.beatwave.music.listentogether.ListenTogetherManager
import com.beatwave.music.listentogether.ListenTogetherPlayerConnectionBridge
import com.beatwave.music.lyrics.LyricsHelper
import com.beatwave.music.lyrics.LyricsProviderRepository
import com.beatwave.music.playback.DownloadUtil
import com.beatwave.music.playback.MediaLibrarySessionCallback
import com.beatwave.music.playback.PlaybackServiceConnector
import com.beatwave.music.utils.NetworkConnectivityObserver
import com.beatwave.music.utils.SyncUtils
import com.beatwave.music.utils.dataStore
import com.beatwave.music.utils.get
import com.beatwave.music.widget.BeatWaveWidgetManager
import com.beatwave.storage.data.EncryptedNetworkServerStore
import com.beatwave.storage.data.NetworkMusicRepository
import com.beatwave.storage.domain.NetworkServerStore
import com.beatwave.music.ui.screens.wrapped.WrappedAudioService
import com.beatwave.music.ui.screens.wrapped.WrappedManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module

val androidAppDependenciesModule = module {
    single<CoroutineScope> { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single<MusicDatabase> { InternalDatabase.newInstance(androidContext()) }
    single<InternalDatabase> { get<MusicDatabase>().delegate }
    single<DatabaseDao> { get<InternalDatabase>().dao }
    // Must be the signed-in global client; a new instance has no session.
    single<InnertubeRepository> { YouTube }
    single<MusicLibraryRemoteDataSource> { InnertubeMusicLibraryDataSource(get()) }
    single<MusicPlaylistRemoteDataSource> { InnertubeMusicPlaylistDataSource(get()) }
    single<DatabaseProvider> { StandaloneDatabaseProvider(androidContext()) }
    single<SimpleCache>(named("playerCache")) {
        val context: Context = androidContext()
        val cacheSize = context.dataStore[MaxSongCacheSizeKey] ?: 1024
        SimpleCache(
            context.filesDir.resolve("exoplayer"),
            if (cacheSize == -1) NoOpCacheEvictor() else LeastRecentlyUsedCacheEvictor(cacheSize * 1024 * 1024L),
            get(),
        )
    }
    single<SimpleCache>(named("downloadCache")) {
        val context: Context = androidContext()
        SimpleCache(context.filesDir.resolve("download"), NoOpCacheEvictor(), get())
    }
    single<NetworkServerStore> { EncryptedNetworkServerStore(androidContext()) }
    single { NetworkMusicRepository(get()) }
    single { NetworkConnectivityObserver(androidContext()) }
    single { RoomHistoryLocalDataSource(get()) }
    single<HistoryLocalDataSource> { get<RoomHistoryLocalDataSource>() }
    single<ListenHistoryRepository> { get<RoomHistoryLocalDataSource>() }
    single<ListenHistorySettingsRepository> {
        DataStoreListenHistorySettingsRepository(androidContext())
    }
    single<RoomPlaylistRepository> { RoomPlaylistRepository(get()) }
    single<PlaylistRepository> { get<RoomPlaylistRepository>() }
    single<LocalPlaylistSongDataSource> { get<RoomPlaylistRepository>() }
    single<PlaylistDisplayPreferencesRepository> {
        DataStorePlaylistDisplayPreferencesRepository(androidContext())
    }
    single<PendingPlaylistDeletionRepository> {
        DataStorePendingPlaylistDeletionRepository(androidContext())
    }
    single<SearchHistoryRepository> { RoomSearchHistoryRepository(get()) }
    single<SearchHistorySettingsRepository> {
        DataStoreSearchHistorySettingsRepository(androidContext())
    }
    single { ListenTogetherPlayerConnectionBridge() }
    single { ListenTogetherClient(androidContext()) }
    single { ListenTogetherManager(get(), androidContext(), get()) }
    single { JamManager(androidContext(), get(), ValueProvider { getKoin().get() }) }
    single { LyricsProviderRepository(androidContext()) }
    single { LyricsHelper(androidContext(), get(), get()) }
    single { SyncUtils(androidContext(), get(), get(), get()) }
    single { EqualizerService() }
    single { EQProfileRepository(androidContext()) }
    single { WrappedManager(get(), androidContext()) }
    single { WrappedAudioService(androidContext()) }
    single {
        DownloadUtil(
            context = androidContext(),
            database = get(),
            databaseProvider = get(),
            downloadCache = get(named("downloadCache")),
            playerCache = get(named("playerCache")),
            lyricsHelper = get(),
        )
    }
    single { MediaLibrarySessionCallback(androidContext(), get(), get()) }
    single { BeatWaveWidgetManager(androidContext(), get()) }
    factory { PlaybackServiceConnector(ValueProvider { getKoin().get() }, get()) }
}
