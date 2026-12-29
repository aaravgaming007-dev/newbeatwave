package com.beatwave.music.di

import com.beatwave.music.viewmodels.LibraryAlbumsViewModel
import com.beatwave.music.viewmodels.LibraryArtistsViewModel
import com.beatwave.music.viewmodels.LibraryMixViewModel
import com.beatwave.music.viewmodels.LibraryPlaylistsViewModel
import com.beatwave.music.viewmodels.LibrarySongsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val librarySectionsPresentationModule = module {
    viewModelOf(::LibrarySongsViewModel)
    viewModelOf(::LibraryArtistsViewModel)
    viewModelOf(::LibraryAlbumsViewModel)
    viewModelOf(::LibraryPlaylistsViewModel)
    viewModelOf(::LibraryMixViewModel)
}
