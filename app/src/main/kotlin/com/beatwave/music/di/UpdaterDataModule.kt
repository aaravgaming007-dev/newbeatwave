package com.beatwave.music.di

import com.beatwave.music.core.updater.ApkVerifier
import com.beatwave.music.core.updater.GitHubReleaseSource
import com.beatwave.music.core.updater.UpdateInstaller
import com.beatwave.music.core.updater.UpdateRepository
import com.beatwave.music.core.updater.UpdateStore
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val updaterDataModule = module {
    factoryOf(::ApkVerifier)
    singleOf(::GitHubReleaseSource)
    singleOf(::UpdateStore)
    singleOf(::UpdateInstaller)
    singleOf(::UpdateRepository)
}
