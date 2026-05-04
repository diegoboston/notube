package com.ytdlp.downloader.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notube_settings"
)

/** User-tunable settings persisted via DataStore. */
class SettingsRepository(private val context: Context) {

    private val ds = context.settingsDataStore

    /** Configured "cache" limit. We treat it as a soft warning threshold —
     *  videos are never auto-deleted; we just badge the UI when the running
     *  total of downloaded bytes exceeds it. */
    val cacheSizeBytes: Flow<Long> = ds.data.map { prefs ->
        prefs[KEY_CACHE_SIZE_BYTES] ?: DEFAULT_CACHE_SIZE_BYTES
    }

    suspend fun setCacheSizeBytes(value: Long) {
        ds.edit { it[KEY_CACHE_SIZE_BYTES] = value.coerceIn(MIN_CACHE_BYTES, MAX_CACHE_BYTES) }
    }

    companion object {
        private val KEY_CACHE_SIZE_BYTES = longPreferencesKey("cache_size_bytes")

        const val MIN_CACHE_BYTES: Long = 256L * 1024 * 1024            // 256 MB
        const val MAX_CACHE_BYTES: Long = 200L * 1024 * 1024 * 1024     // 200 GB
        const val DEFAULT_CACHE_SIZE_BYTES: Long = 5L * 1024 * 1024 * 1024 // 5 GB
    }
}
