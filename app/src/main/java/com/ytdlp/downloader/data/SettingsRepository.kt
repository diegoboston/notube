package com.ytdlp.downloader.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notube_settings"
)

/** User-tunable settings persisted via DataStore. */
class SettingsRepository(private val context: Context) {

    private val ds = context.settingsDataStore

    /** Configured "cache" limit. We treat it as a soft warning threshold —
     *  videos are never auto-deleted; we just badge the UI when the running
     *  total of downloaded bytes exceeds it.
     *
     *  Read path clamps to [MIN_CACHE_BYTES]..[MAX_CACHE_BYTES] so a value
     *  written by an older build (which used a wider range) still falls
     *  inside the slider on the current build. */
    val cacheSizeBytes: Flow<Long> = ds.data.map { prefs ->
        (prefs[KEY_CACHE_SIZE_BYTES] ?: DEFAULT_CACHE_SIZE_BYTES)
            .coerceIn(MIN_CACHE_BYTES, MAX_CACHE_BYTES)
    }

    suspend fun setCacheSizeBytes(value: Long) {
        ds.edit { it[KEY_CACHE_SIZE_BYTES] = value.coerceIn(MIN_CACHE_BYTES, MAX_CACHE_BYTES) }
    }

    suspend fun lastInstalledVersionCode(): Long? =
        ds.data.first()[KEY_LAST_INSTALLED_VERSION_CODE]

    suspend fun setLastInstalledVersionCode(value: Long) {
        ds.edit { it[KEY_LAST_INSTALLED_VERSION_CODE] = value }
    }

    companion object {
        private val KEY_CACHE_SIZE_BYTES = longPreferencesKey("cache_size_bytes")
        private val KEY_LAST_INSTALLED_VERSION_CODE = longPreferencesKey("last_installed_version_code")

        const val MIN_CACHE_BYTES: Long = 100L * 1024 * 1024           // 100 MB
        const val MAX_CACHE_BYTES: Long = 20L * 1024 * 1024 * 1024     // 20 GB
        const val DEFAULT_CACHE_SIZE_BYTES: Long = 5L * 1024 * 1024 * 1024 // 5 GB
    }
}
