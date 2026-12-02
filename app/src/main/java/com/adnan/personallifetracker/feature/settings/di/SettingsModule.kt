package com.adnan.personallifetracker.feature.settings.di

import com.adnan.personallifetracker.feature.settings.data.ContentResolverBackupDocumentGateway
import com.adnan.personallifetracker.feature.settings.data.RoomDataSafetyRepository
import com.adnan.personallifetracker.feature.settings.domain.BackupDocumentGateway
import com.adnan.personallifetracker.feature.settings.domain.DataSafetyRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {

    @Binds
    @Singleton
    abstract fun bindDataSafetyRepository(
        impl: RoomDataSafetyRepository,
    ): DataSafetyRepository

    @Binds
    @Singleton
    abstract fun bindBackupDocumentGateway(
        impl: ContentResolverBackupDocumentGateway,
    ): BackupDocumentGateway
}
