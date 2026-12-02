package com.adnan.personallifetracker.feature.whatsnew.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.adnan.personallifetracker.BuildConfig
import com.adnan.personallifetracker.feature.whatsnew.domain.InstalledAppVersionProvider
import com.adnan.personallifetracker.feature.whatsnew.domain.WhatsNewPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Reads the installed package version from Android's [PackageManager], falling back to
 * [BuildConfig] only if the package query unexpectedly fails.
 */
@Singleton
class PackageManagerAppVersionProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : InstalledAppVersionProvider {

    private val resolvedInfo by lazy {
        runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
            }
            val name = info.versionName?.trim()?.ifEmpty { null } ?: BuildConfig.VERSION_NAME
            val code = PackageInfoCompat.getLongVersionCode(info)
            name to code
        }.getOrElse {
            BuildConfig.VERSION_NAME to BuildConfig.VERSION_CODE.toLong()
        }
    }

    override val versionName: String get() = resolvedInfo.first
    override val versionCode: Long get() = resolvedInfo.second
}

/**
 * DataStore-backed implementation of [WhatsNewPreferencesRepository].
 */
@Singleton
class DataStoreWhatsNewPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : WhatsNewPreferencesRepository {

    override fun observeLastSeenVersion(): Flow<String?> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { prefs -> prefs[KEY_LAST_SEEN_WHATS_NEW_VERSION] }

    override suspend fun getLastSeenVersion(): String? =
        observeLastSeenVersion().first()

    override suspend fun setLastSeenVersion(versionName: String) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_SEEN_WHATS_NEW_VERSION] = versionName
        }
    }

    companion object {
        val KEY_LAST_SEEN_WHATS_NEW_VERSION = stringPreferencesKey("whats_new_last_seen_version")
    }
}
