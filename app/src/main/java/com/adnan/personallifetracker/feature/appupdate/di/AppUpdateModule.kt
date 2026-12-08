package com.adnan.personallifetracker.feature.appupdate.di

import com.adnan.personallifetracker.feature.appupdate.data.BrowserUpdateDownloadLauncher
import com.adnan.personallifetracker.feature.appupdate.data.DataStoreAppUpdatePreferencesRepository
import com.adnan.personallifetracker.feature.appupdate.data.GitHubReleaseSource
import com.adnan.personallifetracker.feature.appupdate.domain.AppUpdatePreferencesRepository
import com.adnan.personallifetracker.feature.appupdate.domain.LatestReleaseSource
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateDownloadLauncher
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppUpdateModule {

    @Binds
    @Singleton
    abstract fun bindLatestReleaseSource(
        impl: GitHubReleaseSource,
    ): LatestReleaseSource

    @Binds
    @Singleton
    abstract fun bindAppUpdatePreferencesRepository(
        impl: DataStoreAppUpdatePreferencesRepository,
    ): AppUpdatePreferencesRepository

    @Binds
    @Singleton
    abstract fun bindUpdateDownloadLauncher(
        impl: BrowserUpdateDownloadLauncher,
    ): UpdateDownloadLauncher
}
