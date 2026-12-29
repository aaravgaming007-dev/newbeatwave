package com.beatwave.music.di

import com.beatwave.music.viewmodels.YouTubeBrowseViewModel
import com.beatwave.music.viewmodels.BrowseViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val browsePresentationModule = module {
    viewModelOf(::YouTubeBrowseViewModel)
    viewModelOf(::BrowseViewModel)
}
