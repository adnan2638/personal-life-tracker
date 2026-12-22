package com.adnan.personallifetracker.feature.study.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import com.adnan.personallifetracker.feature.study.data.local.StudyDao
import com.adnan.personallifetracker.feature.study.data.local.StudySessionEntity
import com.adnan.personallifetracker.feature.study.data.local.StudySubjectEntity
import com.adnan.personallifetracker.feature.study.data.local.StudyTimerStateEntity
import com.adnan.personallifetracker.feature.study.domain.StudyRepository
import com.adnan.personallifetracker.feature.study.domain.StudySession
import com.adnan.personallifetracker.feature.study.domain.StudySubject
import com.adnan.personallifetracker.feature.study.domain.StudyTimerState
import com.adnan.personallifetracker.feature.study.domain.StudyTimerStatus
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Singleton
class StudyRepositoryImpl @Inject constructor(
    private val dao: StudyDao,
    private val dataStore: DataStore<Preferences>,
) : StudyRepository {

    override fun observeSubjects(): Flow<List<StudySubject>> =
        dao.observeActiveSubjects().map { list ->
            list.map { StudySubject(it.id, it.name, it.createdAt) }
        }

    override suspend fun addSubject(name: String): StudySubject {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Subject name cannot be blank." }
        val subject = StudySubject(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            createdAt = System.currentTimeMillis(),
        )
        dao.upsertSubject(StudySubjectEntity(subject.id, subject.name, subject.createdAt, null))
        return subject
    }

    override fun observeTimerState(): Flow<StudyTimerState> =
        dao.observeTimerState().map { it?.toDomain() ?: StudyTimerState() }

    override suspend fun getTimerState(): StudyTimerState =
        dao.getTimerState()?.toDomain() ?: StudyTimerState()

    override suspend fun saveTimerState(state: StudyTimerState) {
        dao.upsertTimerState(state.toEntity())
    }

    override fun observeAllSessions(): Flow<List<StudySession>> =
        dao.observeAllSessions().map { list -> list.map { it.toDomain() } }

    override suspend fun recordSession(session: StudySession) {
        dao.insertSession(session.toEntity())
    }

    override fun observeDailyTargetMinutes(): Flow<Int> =
        dataStore.data
            .catch { exception -> if (exception is IOException) emit(emptyPreferences()) else throw exception }
            .map { prefs -> (prefs[KEY_STUDY_DAILY_TARGET] ?: 120).coerceAtLeast(1) }

    override suspend fun setDailyTargetMinutes(minutes: Int) {
        dataStore.edit { it[KEY_STUDY_DAILY_TARGET] = minutes.coerceIn(10, 720) }
    }

    companion object {
        val KEY_STUDY_DAILY_TARGET = intPreferencesKey("study_daily_target_minutes")
    }
}

private fun StudyTimerStateEntity.toDomain(): StudyTimerState =
    StudyTimerState(
        subjectId = subjectId,
        subjectName = subjectName,
        status = runCatching { StudyTimerStatus.valueOf(status) }.getOrDefault(StudyTimerStatus.IDLE),
        startedAtMillis = startedAtMillis,
        accumulatedMillis = accumulatedMillis,
        lastResumedAtMillis = lastResumedAtMillis,
        deepFocusLinked = deepFocusLinked,
        updatedAt = updatedAt,
    )

private fun StudyTimerState.toEntity(): StudyTimerStateEntity =
    StudyTimerStateEntity(
        id = "current",
        subjectId = subjectId,
        subjectName = subjectName,
        status = status.name,
        startedAtMillis = startedAtMillis,
        accumulatedMillis = accumulatedMillis,
        lastResumedAtMillis = lastResumedAtMillis,
        deepFocusLinked = deepFocusLinked,
        updatedAt = updatedAt,
    )

private fun StudySessionEntity.toDomain(): StudySession =
    StudySession(
        id = id,
        date = date,
        subjectId = subjectId,
        subjectName = subjectName,
        durationMinutes = durationMinutes,
        startedAt = startedAt,
        completedAt = completedAt,
        deepFocusLinked = deepFocusLinked,
    )

private fun StudySession.toEntity(): StudySessionEntity =
    StudySessionEntity(
        id = id,
        date = date,
        subjectId = subjectId,
        subjectName = subjectName,
        durationMinutes = durationMinutes,
        startedAt = startedAt,
        completedAt = completedAt,
        deepFocusLinked = deepFocusLinked,
    )
