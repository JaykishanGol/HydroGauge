package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AcStatus
import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.acPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "croma_ac_preferences"
)

data class CachedAcSnapshot(
    val baseUrl: String = AcStatus.DEFAULT_BASE_URL,
    val status: AcStatus = AcStatus(),
    val isOnline: Boolean = false,
    val hasSyncedOnce: Boolean = false,
    val lastError: String? = null,
    val lastUpdatedEpochMs: Long = 0L,
    val revision: Int = 0,
    val liveSyncEnabled: Boolean = true
)

class AcPreferencesStore(
    context: Context,
    moshi: Moshi
) {
    private val dataStore: DataStore<Preferences> = context.applicationContext.acPreferencesDataStore
    private val statusAdapter = moshi.adapter(AcStatus::class.java)

    val snapshotFlow: Flow<CachedAcSnapshot> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> mapPreferences(prefs) }

    val baseUrlFlow: Flow<String> = snapshotFlow.map { it.baseUrl }

    suspend fun getSnapshot(): CachedAcSnapshot = snapshotFlow.first()

    suspend fun getBaseUrl(): String = getSnapshot().baseUrl

    suspend fun saveBaseUrl(rawUrl: String): String {
        val normalized = normalizeBaseUrl(rawUrl)
        dataStore.edit { prefs ->
            prefs[KEY_BASE_URL] = normalized
            prefs[KEY_REVISION] = (prefs[KEY_REVISION] ?: 0) + 1
        }
        return normalized
    }

    suspend fun setLiveSyncEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIVE_SYNC_ENABLED] = enabled
        }
    }

    suspend fun saveStatusSuccess(status: AcStatus) {
        val json = statusAdapter.toJson(status)
        dataStore.edit { prefs ->
            prefs[KEY_STATUS_JSON] = json
            prefs[KEY_IS_ONLINE] = true
            prefs[KEY_HAS_SYNCED_ONCE] = true
            prefs.remove(KEY_LAST_ERROR)
            prefs[KEY_LAST_UPDATED_MS] = System.currentTimeMillis()
            prefs[KEY_REVISION] = (prefs[KEY_REVISION] ?: 0) + 1
        }
    }

    suspend fun saveStatusOffline(errorMessage: String) {
        dataStore.edit { prefs ->
            prefs[KEY_IS_ONLINE] = false
            prefs[KEY_LAST_ERROR] = errorMessage
            prefs[KEY_LAST_UPDATED_MS] = System.currentTimeMillis()
            prefs[KEY_REVISION] = (prefs[KEY_REVISION] ?: 0) + 1
        }
    }

    private fun mapPreferences(prefs: Preferences): CachedAcSnapshot {
        val baseUrl = prefs[KEY_BASE_URL]?.takeIf { it.isNotBlank() } ?: AcStatus.DEFAULT_BASE_URL
        val statusJson = prefs[KEY_STATUS_JSON]
        val parsedStatus = if (!statusJson.isNullOrBlank()) {
            runCatching { statusAdapter.fromJson(statusJson) }.getOrNull() ?: AcStatus()
        } else {
            AcStatus()
        }
        return CachedAcSnapshot(
            baseUrl = baseUrl,
            status = parsedStatus,
            isOnline = prefs[KEY_IS_ONLINE] ?: false,
            hasSyncedOnce = prefs[KEY_HAS_SYNCED_ONCE] ?: false,
            lastError = prefs[KEY_LAST_ERROR],
            lastUpdatedEpochMs = prefs[KEY_LAST_UPDATED_MS] ?: 0L,
            revision = prefs[KEY_REVISION] ?: 0,
            liveSyncEnabled = prefs[KEY_LIVE_SYNC_ENABLED] ?: true
        )
    }

    companion object {
        private val KEY_BASE_URL = stringPreferencesKey("esp32_base_url")
        private val KEY_STATUS_JSON = stringPreferencesKey("cached_status_json")
        private val KEY_IS_ONLINE = booleanPreferencesKey("is_online")
        private val KEY_HAS_SYNCED_ONCE = booleanPreferencesKey("has_synced_once")
        private val KEY_LAST_ERROR = stringPreferencesKey("last_error")
        private val KEY_LAST_UPDATED_MS = longPreferencesKey("last_updated_ms")
        private val KEY_REVISION = intPreferencesKey("revision")
        private val KEY_LIVE_SYNC_ENABLED = booleanPreferencesKey("live_widget_sync_enabled")

        fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return AcStatus.DEFAULT_BASE_URL
            return if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "http://$trimmed"
            }
        }
    }
}
