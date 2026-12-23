package com.ytdlp.downloader.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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

    /** Max resolution (shortest side) for [VideoQuality.BEST]; [MaxVideoHeight.UNLIMITED] = no cap. */
    val maxVideoHeightPx: Flow<Int> = ds.data.map { prefs ->
        MaxVideoHeight.coerce(prefs[KEY_MAX_VIDEO_HEIGHT_PX] ?: MaxVideoHeight.DEFAULT)
    }

    suspend fun setMaxVideoHeightPx(value: Int) {
        ds.edit { it[KEY_MAX_VIDEO_HEIGHT_PX] = MaxVideoHeight.coerce(value) }
    }

    /** Set by DB migration 13→14; consumed when the UI runs the resolution backfill. */
    suspend fun consumeResolutionBackfillPending(): Boolean {
        var pending = false
        ds.edit { prefs ->
            pending = prefs[KEY_RESOLUTION_BACKFILL_PENDING] == true
            if (pending) prefs.remove(KEY_RESOLUTION_BACKFILL_PENDING)
        }
        return pending
    }

    suspend fun setResolutionBackfillPending() {
        ds.edit { it[KEY_RESOLUTION_BACKFILL_PENDING] = true }
    }

    suspend fun lastInstalledVersionCode(): Long? =
        ds.data.first()[KEY_LAST_INSTALLED_VERSION_CODE]

    suspend fun setLastInstalledVersionCode(value: Long) {
        ds.edit { it[KEY_LAST_INSTALLED_VERSION_CODE] = value }
    }

    /** Launcher icon choice; drives home-screen branding and simplified UI. */
    val appIcon: Flow<AppIcon> = ds.data.map { prefs ->
        prefs[KEY_APP_ICON]?.let { stored -> AppIcon.fromStored(stored) }
            ?: AppIcon.fromGrandparentMode(prefs[KEY_GRANDPARENT_MODE] ?: true)
    }

    suspend fun setAppIcon(icon: AppIcon) {
        ds.edit {
            it[KEY_APP_ICON] = icon.storedValue
            it[KEY_GRANDPARENT_MODE] = icon.isGrandparentMode
        }
    }

    /** Simplified UI for grandparents: Nipotine branding, splash, fewer controls. On by default. */
    val grandparentMode: Flow<Boolean> = appIcon.map { it.isGrandparentMode }

    suspend fun setGrandparentMode(enabled: Boolean) {
        setAppIcon(AppIcon.fromGrandparentMode(enabled))
    }

    /** Unlisted library is hidden until the user unlocks it via the title tap gesture. */
    val unlistedEnabled: Flow<Boolean> = ds.data.map { prefs ->
        prefs[KEY_UNLISTED_ENABLED] == true
    }

    suspend fun setUnlistedEnabled(enabled: Boolean) {
        ds.edit { it[KEY_UNLISTED_ENABLED] = enabled }
    }

    /** Double-chevron on open folder headers that collapses or expands every song at once. */
    val showBulkSongCollapse: Flow<Boolean> = ds.data.map { prefs ->
        prefs[KEY_SHOW_BULK_SONG_COLLAPSE] ?: true
    }

    suspend fun setShowBulkSongCollapse(show: Boolean) {
        ds.edit { it[KEY_SHOW_BULK_SONG_COLLAPSE] = show }
    }

    /** Shuffle icon on folder headers with two or more items. */
    val showShuffle: Flow<Boolean> = ds.data.map { prefs ->
        prefs[KEY_SHOW_SHUFFLE] ?: true
    }

    suspend fun setShowShuffle(show: Boolean) {
        ds.edit { it[KEY_SHOW_SHUFFLE] = show }
    }

    /** Timeline skip at 1× playback — scaled linearly by playback speed in the player. */
    val skipDurationSecAt1x: Flow<Int> = ds.data.map { prefs ->
        (prefs[KEY_SKIP_DURATION_SEC_AT_1X] ?: DEFAULT_SKIP_DURATION_SEC_AT_1X)
            .coerceIn(MIN_SKIP_DURATION_SEC_AT_1X, MAX_SKIP_DURATION_SEC_AT_1X)
    }

    suspend fun setSkipDurationSecAt1x(value: Int) {
        ds.edit {
            it[KEY_SKIP_DURATION_SEC_AT_1X] = value.coerceIn(
                MIN_SKIP_DURATION_SEC_AT_1X,
                MAX_SKIP_DURATION_SEC_AT_1X,
            )
        }
    }

    companion object {
        private val KEY_MAX_VIDEO_HEIGHT_PX = intPreferencesKey("max_video_height_px")
        private val KEY_RESOLUTION_BACKFILL_PENDING =
            booleanPreferencesKey("resolution_backfill_pending")
        private val KEY_LAST_INSTALLED_VERSION_CODE = longPreferencesKey("last_installed_version_code")
        private val KEY_APP_ICON = stringPreferencesKey("app_icon")
        private val KEY_GRANDPARENT_MODE = booleanPreferencesKey("grandparent_mode")
        private val KEY_UNLISTED_ENABLED = booleanPreferencesKey("unlisted_enabled")
        private val KEY_SHOW_BULK_SONG_COLLAPSE = booleanPreferencesKey("show_bulk_song_collapse")
        private val KEY_SHOW_SHUFFLE = booleanPreferencesKey("show_shuffle")
        private val KEY_SKIP_DURATION_SEC_AT_1X = intPreferencesKey("skip_duration_sec_at_1x")


        const val MIN_SKIP_DURATION_SEC_AT_1X = 1
        const val MAX_SKIP_DURATION_SEC_AT_1X = 10
        const val DEFAULT_SKIP_DURATION_SEC_AT_1X = 5
    }
}
