package com.adnan.personallifetracker.feature.study.di

import com.adnan.personallifetracker.feature.study.data.StudyRepositoryImpl
import com.adnan.personallifetracker.feature.study.domain.StudyRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class StudyModule {
    @Binds
    @Singleton
    abstract fun bindStudyRepository(impl: StudyRepositoryImpl): StudyRepository
}
