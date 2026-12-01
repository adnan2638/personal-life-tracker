package com.adnan.personallifetracker.feature.whatsnew.di

import com.adnan.personallifetracker.feature.whatsnew.data.DataStoreWhatsNewPreferencesRepository
import com.adnan.personallifetracker.feature.whatsnew.data.PackageManagerAppVersionProvider
import com.adnan.personallifetracker.feature.whatsnew.domain.InstalledAppVersionProvider
import com.adnan.personallifetracker.feature.whatsnew.domain.WhatsNewPreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class WhatsNewModule {

    @Binds
    @Singleton
    abstract fun bindInstalledAppVersionProvider(
        impl: PackageManagerAppVersionProvider,
    ): InstalledAppVersionProvider

    @Binds
    @Singleton
    abstract fun bindWhatsNewPreferencesRepository(
        impl: DataStoreWhatsNewPreferencesRepository,
    ): WhatsNewPreferencesRepository
}
