package com.beatwave.music.di

import com.beatwave.music.viewmodels.RadioStationViewModel
import com.beatwave.music.viewmodels.RadioViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val radioPresentationModule = module {
    viewModelOf(::RadioStationViewModel)
    viewModelOf(::RadioViewModel)
}
