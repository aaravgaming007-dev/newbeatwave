package com.beatwave.music.di

import com.beatwave.music.viewmodels.AppleMusicImportViewModel
import com.beatwave.music.viewmodels.AutoPlaylistViewModel
import com.beatwave.music.viewmodels.PlaylistsViewModel
import com.beatwave.music.viewmodels.SpotifyImportViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val playlistPresentationModule = module {
    viewModelOf(::PlaylistsViewModel)
    viewModelOf(::AutoPlaylistViewModel)
    viewModelOf(::SpotifyImportViewModel)
    viewModelOf(::AppleMusicImportViewModel)
}
