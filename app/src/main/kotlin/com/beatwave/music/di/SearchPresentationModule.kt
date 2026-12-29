package com.beatwave.music.di

import com.beatwave.music.ui.screens.search.AppleSearchViewModel
import com.beatwave.music.ui.screens.search.suggestions.SuggestionsViewModel
import com.beatwave.music.viewmodels.MoodAndGenresViewModel
import com.beatwave.music.viewmodels.OnlineSearchViewModel
import com.beatwave.music.viewmodels.OnlineSearchSuggestionViewModel
import com.beatwave.music.viewmodels.ExploreViewModel
import com.beatwave.music.viewmodels.LocalSearchViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val searchPresentationModule = module {
    viewModelOf(::AppleSearchViewModel)
    viewModelOf(::SuggestionsViewModel)
    viewModelOf(::MoodAndGenresViewModel)
    viewModelOf(::OnlineSearchViewModel)
    viewModelOf(::OnlineSearchSuggestionViewModel)
    viewModelOf(::ExploreViewModel)
    viewModelOf(::LocalSearchViewModel)
}
