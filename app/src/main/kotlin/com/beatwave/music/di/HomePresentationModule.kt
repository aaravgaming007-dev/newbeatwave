package com.beatwave.music.di

import com.beatwave.music.viewmodels.NewReleaseViewModel
import com.beatwave.music.viewmodels.HomeViewModel
import com.beatwave.music.history.ListenHistoryRepository
import com.beatwave.music.history.ListenHistorySettingsRepository
import com.beatwave.music.utils.SyncUtils
import com.beatwave.music.ui.screens.wrapped.WrappedAudioService
import com.beatwave.music.ui.screens.wrapped.WrappedManager
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val homePresentationModule = module {
    viewModelOf(::NewReleaseViewModel)
    viewModel {
        val koin = getKoin()
        HomeViewModel(
            context = get(),
            database = get(),
            listenHistoryRepository = ValueProvider { koin.get<ListenHistoryRepository>() },
            listenHistorySettingsRepository = ValueProvider { koin.get<ListenHistorySettingsRepository>() },
            syncUtils = ValueProvider { koin.get<SyncUtils>() },
            wrappedManager = get<WrappedManager>(),
            wrappedAudioService = get<WrappedAudioService>(),
        )
    }
}
