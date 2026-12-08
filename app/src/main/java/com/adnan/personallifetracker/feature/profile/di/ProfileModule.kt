package com.adnan.personallifetracker.feature.profile.di

import com.adnan.personallifetracker.feature.profile.data.DataStoreProfileRepository
import com.adnan.personallifetracker.feature.profile.domain.ProfileRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ProfileModule {
    @Binds
    @Singleton
    abstract fun bindProfileRepository(impl: DataStoreProfileRepository): ProfileRepository
}
