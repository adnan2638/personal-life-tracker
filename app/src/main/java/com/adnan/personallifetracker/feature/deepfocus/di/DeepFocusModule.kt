package com.adnan.personallifetracker.feature.deepfocus.di

import com.adnan.personallifetracker.feature.deepfocus.data.AndroidDeepFocusAppCatalog
import com.adnan.personallifetracker.feature.deepfocus.data.AndroidDeepFocusPermissionSource
import com.adnan.personallifetracker.feature.deepfocus.data.DataStoreDeepFocusRepository
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAppCatalog
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusNotifier
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPermissionSource
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import com.adnan.personallifetracker.feature.deepfocus.platform.AndroidDeepFocusNotifier
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DeepFocusModule {
    @Binds
    @Singleton
    abstract fun bindDeepFocusRepository(impl: DataStoreDeepFocusRepository): DeepFocusRepository

    @Binds
    @Singleton
    abstract fun bindDeepFocusAppCatalog(impl: AndroidDeepFocusAppCatalog): DeepFocusAppCatalog

    @Binds
    @Singleton
    abstract fun bindDeepFocusPermissionSource(
        impl: AndroidDeepFocusPermissionSource,
    ): DeepFocusPermissionSource

    @Binds
    @Singleton
    abstract fun bindDeepFocusNotifier(impl: AndroidDeepFocusNotifier): DeepFocusNotifier
}
