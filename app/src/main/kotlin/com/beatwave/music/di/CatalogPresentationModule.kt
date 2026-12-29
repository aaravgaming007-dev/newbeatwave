package com.beatwave.music.di

import com.beatwave.music.viewmodels.AlbumViewModel
import com.beatwave.music.viewmodels.AiDjSetViewModel
import com.beatwave.music.viewmodels.ArtistAlbumsViewModel
import com.beatwave.music.viewmodels.ArtistViewModel
import com.beatwave.music.viewmodels.ArtistSongsViewModel
import com.beatwave.music.viewmodels.SongInsightViewModel
import com.beatwave.music.viewmodels.TopPlaylistViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val catalogPresentationModule = module {
    viewModelOf(::AlbumViewModel)
    viewModelOf(::ArtistViewModel)
    viewModelOf(::ArtistSongsViewModel)
    viewModelOf(::ArtistAlbumsViewModel)
    viewModelOf(::TopPlaylistViewModel)
    viewModelOf(::AiDjSetViewModel)
    viewModelOf(::SongInsightViewModel)
}
