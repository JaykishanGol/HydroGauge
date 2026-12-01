package com.example.data.repository

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.example.data.model.AcStatus
import com.example.data.model.SnifferResponse
import com.example.data.model.SystemLogsResponse
import com.example.data.network.Esp32ApiClient
import com.example.data.prefs.AcPreferencesStore
import com.example.data.prefs.CachedAcSnapshot
import com.example.widget.AcControlWidget
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Single shared source of truth used by the main Compose app (`AcRemoteViewModel`),
 * the Jetpack Glance widget (`ActionCallback`s + `WorkManager`), and `AcLiveSyncService`.
 *
 * Guarantees:
 * - Persists every fresh 22-field `/api/status` and `/api/set` response into Preferences DataStore.
 * - Smart visual diffing: pushes Glance widget redraws immediately whenever visible AC state changes
 *   (from Web Dashboard, Physical Remote, Home Assistant, or App) without flickering on unchanged polls.
 * - Enforces the critical firmware rule: retries `/api/set` once after 400ms on network hiccup
 *   EXCEPT when `light` is present in params (momentary hardware toggle pulse — NEVER auto-retry).
 */
class AcRepository private constructor(
    private val appContext: Context,
    private val apiClient: Esp32ApiClient,
    private val prefsStore: AcPreferencesStore
) {
    val snapshotFlow: Flow<CachedAcSnapshot> = prefsStore.snapshotFlow
    val baseUrlFlow: Flow<String> = prefsStore.baseUrlFlow

    /** True while MainActivity is resumed so AcLiveSyncService avoids duplicate LAN polling. */
    val isAppInForeground = AtomicBoolean(false)

    suspend fun getSnapshot(): CachedAcSnapshot = prefsStore.getSnapshot()

    suspend fun getBaseUrl(): String = prefsStore.getBaseUrl()

    suspend fun setLiveSyncEnabled(enabled: Boolean) {
        prefsStore.setLiveSyncEnabled(enabled)
    }

    suspend fun updateBaseUrl(rawUrl: String): String {
        val normalized = prefsStore.saveBaseUrl(rawUrl)
        syncWidgetsSafe()
        return normalized
    }

    suspend fun testConnection(candidateUrl: String): Result<AcStatus> = withContext(Dispatchers.IO) {
        runCatching {
            apiClient.getStatus(candidateUrl)
        }
    }

    suspend fun refreshStatus(
        syncWidget: Boolean = true,
        forceWidgetUpdate: Boolean = false
    ): Result<AcStatus> = withContext(Dispatchers.IO) {
        val previous = prefsStore.getSnapshot()
        val result = runCatching {
            apiClient.getStatus(previous.baseUrl)
        }
        result.fold(
            onSuccess = { status ->
                val visualChanged = forceWidgetUpdate ||
                    !previous.isOnline ||
                    !previous.hasSyncedOnce ||
                    hasWidgetVisualChange(previous.status, status)
                prefsStore.saveStatusSuccess(status)
                if (syncWidget && visualChanged) {
                    syncWidgetsSafe()
                }
                Result.success(status)
            },
            onFailure = { err ->
                val errorText = err.message ?: "Offline / Unreachable"
                val visualChanged = forceWidgetUpdate || previous.isOnline || previous.lastError != errorText
                prefsStore.saveStatusOffline(errorText)
                if (syncWidget && visualChanged) {
                    syncWidgetsSafe()
                }
                Result.failure(err)
            }
        )
    }

    /**
     * Executes GET /api/set with safe single-retry policy:
     * - Retries once after 400ms ONLY IF `light` is NOT in [params] AND [shouldRetryCheck] returns true.
     * - Persists the returned 22-field hardware state to DataStore and immediately updates Glance widgets.
     */
    suspend fun sendCommand(
        params: Map<String, String>,
        onRetrying: (() -> Unit)? = null,
        shouldRetryCheck: () -> Boolean = { true },
        syncWidget: Boolean = true
    ): Result<AcStatus> = withContext(Dispatchers.IO) {
        val baseUrl = prefsStore.getBaseUrl()
        val canRetry = !params.containsKey("light")

        val firstAttempt = runCatching {
            apiClient.sendSetCommand(baseUrl, params)
        }

        val finalResult = if (firstAttempt.isFailure && canRetry && shouldRetryCheck()) {
            onRetrying?.invoke()
            delay(RETRY_DELAY_MS)
            if (shouldRetryCheck()) {
                runCatching { apiClient.sendSetCommand(baseUrl, params) }
            } else {
                firstAttempt
            }
        } else {
            firstAttempt
        }

        finalResult.fold(
            onSuccess = { status ->
                prefsStore.saveStatusSuccess(status)
                if (syncWidget) syncWidgetsSafe()
                Result.success(status)
            },
            onFailure = { err ->
                prefsStore.saveStatusOffline(err.message ?: "Offline / Unreachable")
                if (syncWidget) syncWidgetsSafe()
                Result.failure(err)
            }
        )
    }

    suspend fun fetchSniffer(): Result<SnifferResponse> = withContext(Dispatchers.IO) {
        val baseUrl = prefsStore.getBaseUrl()
        runCatching { apiClient.getSniffer(baseUrl) }
    }

    suspend fun fetchLogs(): Result<SystemLogsResponse> = withContext(Dispatchers.IO) {
        val baseUrl = prefsStore.getBaseUrl()
        runCatching { apiClient.getLogs(baseUrl) }
    }

    private val lastAutoWidgetRefreshMs = AtomicLong(0L)

    /**
     * Triggered by the widget when waking up with stale cached state (> 10s old).
     * Rate-limited so multiple widget instances never storm the ESP32.
     */
    suspend fun refreshIfStale(maxAgeMs: Long = 10_000L) {
        val now = SystemClock.elapsedRealtime()
        val prev = lastAutoWidgetRefreshMs.get()
        if (now - prev < maxAgeMs) return
        if (!lastAutoWidgetRefreshMs.compareAndSet(prev, now)) return

        val snapshot = prefsStore.getSnapshot()
        val ageMs = System.currentTimeMillis() - snapshot.lastUpdatedEpochMs
        if (!snapshot.hasSyncedOnce || ageMs >= maxAgeMs) {
            refreshStatus(syncWidget = true, forceWidgetUpdate = false)
        }
    }

    private fun hasWidgetVisualChange(old: AcStatus, new: AcStatus): Boolean {
        val standbyRssiChanged = !new.power && kotlin.math.abs(old.rssi - new.rssi) >= 5
        return old.power != new.power ||
            old.temp != new.temp ||
            old.mode != new.mode ||
            old.fan != new.fan ||
            old.swingV != new.swingV ||
            old.turbo != new.turbo ||
            old.econo != new.econo ||
            old.sleep != new.sleep ||
            old.silent != new.silent ||
            old.convertible != new.convertible ||
            old.timerOff != new.timerOff ||
            old.light != new.light ||
            old.sleepLock != new.sleepLock ||
            standbyRssiChanged ||
            old.formattedWatts() != new.formattedWatts()
    }

    private suspend fun syncWidgetsSafe() {
        runCatching {
            val manager = GlanceAppWidgetManager(appContext)
            val glanceIds = manager.getGlanceIds(AcControlWidget::class.java)
            if (glanceIds.isEmpty()) return
            val widget = AcControlWidget()
            val revision = prefsStore.getSnapshot().revision
            for (glanceId in glanceIds) {
                updateAppWidgetState(appContext, glanceId) { prefs ->
                    prefs[WIDGET_REVISION_KEY] = revision
                }
                widget.update(appContext, glanceId)
            }
        }
    }

    companion object {
        const val RETRY_DELAY_MS = 400L
        val WIDGET_REVISION_KEY = intPreferencesKey("widget_sync_revision")

        @Volatile
        private var instance: AcRepository? = null

        fun getInstance(context: Context): AcRepository {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val appContext = context.applicationContext
                    val moshi = Moshi.Builder().build()
                    val apiClient = Esp32ApiClient(moshi)
                    val prefsStore = AcPreferencesStore(appContext, moshi)
                    AcRepository(appContext, apiClient, prefsStore).also { instance = it }
                }
            }
        }
    }
}
