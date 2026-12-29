package com.beatwave.music.di

import com.beatwave.music.ui.screens.library.LocalMusicViewModel
import com.beatwave.music.ui.screens.library.apple.AppleLibraryViewModel
import com.beatwave.music.ui.screens.library.apple.AppleLocalSongsViewModel
import com.beatwave.music.viewmodels.LocalHomeViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val localLibraryPresentationModule = module {
    viewModelOf(::LocalMusicViewModel)
    viewModelOf(::LocalHomeViewModel)
    viewModelOf(::AppleLibraryViewModel)
    viewModelOf(::AppleLocalSongsViewModel)
}
