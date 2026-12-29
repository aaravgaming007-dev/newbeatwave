package com.beatwave.music.di

import com.beatwave.music.viewmodels.LyricsAppearanceViewModel
import com.beatwave.music.viewmodels.LyricsMenuViewModel
import com.beatwave.music.viewmodels.LyricsProviderViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val lyricsPresentationModule = module {
    viewModelOf(::LyricsAppearanceViewModel)
    viewModelOf(::LyricsMenuViewModel)
    viewModelOf(::LyricsProviderViewModel)
}
