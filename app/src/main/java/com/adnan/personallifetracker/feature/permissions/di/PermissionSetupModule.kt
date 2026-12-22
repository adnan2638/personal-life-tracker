package com.adnan.personallifetracker.feature.permissions.di

import com.adnan.personallifetracker.feature.permissions.data.AndroidPermissionStatusSource
import com.adnan.personallifetracker.feature.permissions.domain.PermissionStatusSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PermissionSetupModule {
    @Binds
    @Singleton
    abstract fun bindPermissionStatusSource(impl: AndroidPermissionStatusSource): PermissionStatusSource
}
