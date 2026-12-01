package com.example.ui.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AcStateSanitizer
import com.example.data.model.AcStatus
import com.example.data.model.SnifferResponse
import com.example.data.model.SystemLogsResponse
import com.example.data.repository.AcRepository
import com.example.widget.AcLiveSyncService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

enum class DiagnosticsTab {
    COMMANDS,
    LOGS
}

enum class BannerSeverity {
    WARN,
    ERROR
}

sealed class ConnectionTestState {
    data object Idle : ConnectionTestState()
    data object Testing : ConnectionTestState()
    data class Success(val version: String, val rssi: Int) : ConnectionTestState()
    data class Failure(val message: String) : ConnectionTestState()
}

data class AcRemoteUiState(
    val status: AcStatus = AcStatus(),
    val isOnline: Boolean = false,
    val hasSyncedOnce: Boolean = false,
    val baseUrl: String = AcStatus.DEFAULT_BASE_URL,
    val activeDiagTab: DiagnosticsTab = DiagnosticsTab.COMMANDS,
    val sniffer: SnifferResponse? = null,
    val systemLogs: SystemLogsResponse? = null,
    val isLoadingLogs: Boolean = false,
    val logsError: String? = null,
    val bannerMessage: String? = null,
    val bannerSeverity: BannerSeverity = BannerSeverity.WARN,
    val connectionTestState: ConnectionTestState = ConnectionTestState.Idle,
    val liveSyncEnabled: Boolean = true
)

class AcRemoteViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AcRepository.getInstance(application)

    private val _uiState = MutableStateFlow(AcRemoteUiState())
    val uiState: StateFlow<AcRemoteUiState> = _uiState.asStateFlow()

    // Exact firmware client synchronization guards (from croma_ac_android_spec.md & dashboard_html.h)
    private var userInteractingUntilMs: Long = 0L
    private var tempAdjustingUntilMs: Long = 0L
    private val inFlightRequests = AtomicInteger(0)
    private val cmdSeq = AtomicInteger(0)
    private val lastProcessedSeq = AtomicInteger(0)
    private var pollInFlight = false
    private var pollTickCount = 0

    private var tempDebounceJob: Job? = null
    private var pollingJob: Job? = null
    private var bannerAutoHideJob: Job? = null

    init {
        viewModelScope.launch {
            repository.snapshotFlow.collect { snapshot ->
                val now = SystemClock.elapsedRealtime()
                _uiState.update { current ->
                    val shouldApplyCachedStatus =
                        now >= userInteractingUntilMs && inFlightRequests.get() == 0
                    val nextStatus = if (shouldApplyCachedStatus) {
                        if (now < tempAdjustingUntilMs) {
                            snapshot.status.copy(temp = current.status.temp)
                        } else {
                            snapshot.status
                        }
                    } else {
                        current.status
                    }
                    current.copy(
                        baseUrl = snapshot.baseUrl,
                        status = nextStatus,
                        isOnline = if (shouldApplyCachedStatus) snapshot.isOnline else current.isOnline,
                        hasSyncedOnce = current.hasSyncedOnce || snapshot.hasSyncedOnce,
                        liveSyncEnabled = snapshot.liveSyncEnabled
                    )
                }
            }
        }
    }

    /**
     * Starts foreground-only 2000ms polling and immediately refreshes state on ON_RESUME.
     * Also ensures the screen-aware live widget sync service is running if enabled.
     */
    fun onAppResumed() {
        repository.isAppInForeground.set(true)
        viewModelScope.launch {
            if (repository.getSnapshot().liveSyncEnabled) {
                AcLiveSyncService.start(getApplication())
            }
        }
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            pollTick(force = true)
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                pollTick(force = false)
            }
        }
    }

    /**
     * Pauses foreground polling immediately when the app goes to background (ON_PAUSE)
     * so AcLiveSyncService takes over widget syncing cleanly without duplicate requests.
     */
    fun onAppPaused() {
        repository.isAppInForeground.set(false)
        pollingJob?.cancel()
        pollingJob = null
    }

    fun setLiveSyncEnabled(enabled: Boolean) {
        _uiState.update { it.copy(liveSyncEnabled = enabled) }
        viewModelScope.launch {
            repository.setLiveSyncEnabled(enabled)
            if (enabled) {
                AcLiveSyncService.start(getApplication())
            } else {
                AcLiveSyncService.stop(getApplication())
            }
        }
    }

    fun selectDiagnosticsTab(tab: DiagnosticsTab) {
        _uiState.update { it.copy(activeDiagTab = tab) }
        viewModelScope.launch {
            when (tab) {
                DiagnosticsTab.COMMANDS -> fetchSniffer(force = true)
                DiagnosticsTab.LOGS -> fetchSystemLogs()
            }
        }
    }

    fun refreshDiagnosticsLogs() {
        viewModelScope.launch {
            fetchSystemLogs()
        }
    }

    fun onLogsTabOpened() {
        viewModelScope.launch {
            fetchSniffer(force = true)
            fetchSystemLogs()
        }
    }

    fun refreshNow() {
        viewModelScope.launch {
            pollTick(force = true)
        }
    }

    fun changeTemp(delta: Int) {
        val current = _uiState.value.status
        val nextTemp = AcStateSanitizer.clampTemp(current.temp + delta)
        if (nextTemp == current.temp && current.power) return

        val now = SystemClock.elapsedRealtime()
        tempAdjustingUntilMs = now + OPTIMISTIC_LOCK_MS
        userInteractingUntilMs = now + OPTIMISTIC_LOCK_MS

        val optimistic = AcStateSanitizer.applyTemp(current, nextTemp)
        _uiState.update { it.copy(status = optimistic) }

        tempDebounceJob?.cancel()
        tempDebounceJob = viewModelScope.launch {
            delay(TEMP_DEBOUNCE_MS)
            sendCommandInternal(
                params = mapOf(
                    "temp" to nextTemp.toString(),
                    "power" to "1"
                )
            )
        }
    }

    fun setPower(powerOn: Boolean) {
        val optimistic = AcStateSanitizer.applyPower(_uiState.value.status, powerOn)
        _uiState.update { it.copy(status = optimistic) }
        sendCommandInternal(params = mapOf("power" to if (powerOn) "1" else "0"))
    }

    fun setMode(mode: String) {
        val optimistic = AcStateSanitizer.applyMode(_uiState.value.status, mode)
        _uiState.update { it.copy(status = optimistic) }
        sendCommandInternal(params = mapOf("mode" to mode, "power" to "1"))
    }

    fun setFan(fan: String) {
        val current = _uiState.value.status
        val optimistic = AcStateSanitizer.applyFan(current, fan)
        _uiState.update { it.copy(status = optimistic) }
        val params = buildMap {
            put("fan", fan)
            if (current.power) put("power", "1")
        }
        sendCommandInternal(params = params)
    }

    fun toggleTurbo() {
        val current = _uiState.value.status
        val enable = !(current.power && current.turbo)
        val optimistic = AcStateSanitizer.applyTurbo(current, enable)
        _uiState.update { it.copy(status = optimistic) }
        val params = buildMap {
            put("turbo", if (enable) "1" else "0")
            if (enable) put("power", "1")
        }
        sendCommandInternal(params = params)
    }

    fun toggleEco() {
        val current = _uiState.value.status
        val enable = !(current.power && current.econo)
        val optimistic = AcStateSanitizer.applyEco(current, enable)
        _uiState.update { it.copy(status = optimistic) }
        val params = buildMap {
            put("eco", if (enable) "1" else "0")
            if (enable) put("power", "1")
        }
        sendCommandInternal(params = params)
    }

    fun toggleSleep() {
        val current = _uiState.value.status
        val enable = !(current.power && current.sleep)
        val optimistic = AcStateSanitizer.applySleep(current, enable)
        _uiState.update { it.copy(status = optimistic) }
        val params = buildMap {
            put("sleep", if (enable) "1" else "0")
            if (enable) put("power", "1")
        }
        sendCommandInternal(params = params)
    }

    fun toggleSwingV() {
        val current = _uiState.value.status
        val nextSwing = !current.swingV
        _uiState.update { it.copy(status = current.copy(swingV = nextSwing)) }
        val params = buildMap {
            put("swing", if (nextSwing) "1" else "0")
            if (current.power) put("power", "1")
        }
        sendCommandInternal(params = params)
    }

    fun selectConvertible(level: Int) {
        val current = _uiState.value.status
        val optimistic = AcStateSanitizer.applyConvertible(current, level)
        _uiState.update { it.copy(status = optimistic) }
        val nextLevel = optimistic.convertible
        val params = buildMap {
            put("convertible", nextLevel.toString())
            if (nextLevel >= 1) put("power", "1")
        }
        sendCommandInternal(params = params)
    }

    fun toggleSleepLock() {
        val current = _uiState.value.status
        val nextLock = !current.sleepLock
        _uiState.update { it.copy(status = current.copy(sleepLock = nextLock)) }
        sendCommandInternal(params = mapOf("sleep_lock" to if (nextLock) "1" else "0"))
    }

    /**
     * Momentary IR pulse hardware rule:
     * - Only sent when `power == true` and desired value differs from current `light`.
     * - AcRepository NEVER auto-retries requests containing `light`.
     */
    fun togglePanelDisplay() {
        val current = _uiState.value.status
        if (!current.power) return
        val nextLight = !current.light
        _uiState.update { it.copy(status = current.copy(light = nextLight)) }
        sendCommandInternal(params = mapOf("light" to if (nextLight) "1" else "0"))
    }

    /**
     * Sets or disarms (`minutes == 0`) the ESP32 non-blocking auto-OFF countdown timer.
     */
    fun setOffTimer(minutes: Int) {
        val current = _uiState.value.status
        val sanitized = if (current.power) minutes.coerceIn(0, 720) else 0
        _uiState.update { it.copy(status = current.copy(timerOff = sanitized)) }
        sendCommandInternal(params = mapOf("timer_off" to sanitized.toString()))
    }

    fun testConnection(candidateUrl: String) {
        _uiState.update { it.copy(connectionTestState = ConnectionTestState.Testing) }
        viewModelScope.launch {
            val result = repository.testConnection(candidateUrl)
            result.fold(
                onSuccess = { status ->
                    _uiState.update {
                        it.copy(
                            connectionTestState = ConnectionTestState.Success(
                                version = status.version,
                                rssi = status.rssi
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            connectionTestState = ConnectionTestState.Failure(
                                err.message ?: "Unreachable"
                            )
                        )
                    }
                }
            )
        }
    }

    fun resetConnectionTest() {
        _uiState.update { it.copy(connectionTestState = ConnectionTestState.Idle) }
    }

    fun saveBaseUrl(rawUrl: String) {
        viewModelScope.launch {
            val normalized = repository.updateBaseUrl(rawUrl)
            _uiState.update {
                it.copy(
                    baseUrl = normalized,
                    connectionTestState = ConnectionTestState.Idle
                )
            }
            pollTick(force = true)
        }
    }

    private fun sendCommandInternal(params: Map<String, String>) {
        val now = SystemClock.elapsedRealtime()
        userInteractingUntilMs = maxOf(userInteractingUntilMs, now + OPTIMISTIC_LOCK_MS)
        val seq = cmdSeq.incrementAndGet()
        val isLightCmd = params.containsKey("light")
        inFlightRequests.incrementAndGet()

        viewModelScope.launch {
            try {
                val result = repository.sendCommand(
                    params = params,
                    onRetrying = {
                        showBanner(
                            message = "Connection hiccup — retrying command…",
                            severity = BannerSeverity.WARN,
                            autoHideMs = 0L
                        )
                    },
                    shouldRetryCheck = { seq == cmdSeq.get() },
                    syncWidget = true
                )

                result.fold(
                    onSuccess = { serverStatus ->
                        if (seq >= lastProcessedSeq.get()) {
                            lastProcessedSeq.set(seq)
                            hideBanner()
                            applyServerStatus(serverStatus)
                            when (_uiState.value.activeDiagTab) {
                                DiagnosticsTab.LOGS -> fetchSystemLogs()
                                DiagnosticsTab.COMMANDS -> fetchSniffer(force = true)
                            }
                        }
                    },
                    onFailure = {
                        _uiState.update { it.copy(isOnline = false) }
                        val errMsg = if (isLightCmd) {
                            "Display toggle did not confirm — not auto-retried for safety. Re-syncing…"
                        } else {
                            "Command failed — ESP32 did not respond. Re-syncing state…"
                        }
                        showBanner(
                            message = errMsg,
                            severity = BannerSeverity.ERROR,
                            autoHideMs = 5000L
                        )
                        userInteractingUntilMs = 0L
                        tempAdjustingUntilMs = 0L
                        fetchStatus(force = true)
                    }
                )
            } finally {
                inFlightRequests.updateAndGet { current -> (current - 1).coerceAtLeast(0) }
            }
        }
    }

    private suspend fun pollTick(force: Boolean) {
        if (pollInFlight) return
        val now = SystemClock.elapsedRealtime()
        if (!force && (inFlightRequests.get() > 0 || now < userInteractingUntilMs)) {
            return
        }

        pollInFlight = true
        pollTickCount++
        try {
            val ok = fetchStatus(force)
            if (ok) {
                when (_uiState.value.activeDiagTab) {
                    DiagnosticsTab.COMMANDS -> {
                        if (force || pollTickCount % 2 == 0) {
                            fetchSniffer(force)
                        }
                    }

                    DiagnosticsTab.LOGS -> {
                        if (force && _uiState.value.systemLogs == null) {
                            fetchSystemLogs()
                        }
                    }
                }
            }
        } finally {
            pollInFlight = false
        }
    }

    private suspend fun fetchStatus(force: Boolean): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (!force && (now < userInteractingUntilMs || inFlightRequests.get() > 0)) {
            return false
        }
        val result = repository.refreshStatus(syncWidget = true)
        return result.fold(
            onSuccess = { status ->
                val postNow = SystemClock.elapsedRealtime()
                if (!force && (postNow < userInteractingUntilMs || inFlightRequests.get() > 0)) {
                    return true
                }
                applyServerStatus(status)
                true
            },
            onFailure = {
                _uiState.update { it.copy(isOnline = false) }
                false
            }
        )
    }

    private suspend fun fetchSniffer(force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (!force && (
                _uiState.value.activeDiagTab != DiagnosticsTab.COMMANDS ||
                now < userInteractingUntilMs ||
                inFlightRequests.get() > 0
            )
        ) {
            return
        }
        repository.fetchSniffer().onSuccess { response ->
            _uiState.update { it.copy(sniffer = response) }
        }
    }

    private suspend fun fetchSystemLogs() {
        _uiState.update { it.copy(isLoadingLogs = true, logsError = null) }
        repository.fetchLogs().fold(
            onSuccess = { response ->
                _uiState.update {
                    it.copy(
                        systemLogs = response,
                        isLoadingLogs = false,
                        logsError = null
                    )
                }
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(
                        isLoadingLogs = false,
                        logsError = err.message ?: "Failed to fetch /api/logs (timeout or offline)"
                    )
                }
            }
        )
    }

    private fun applyServerStatus(serverStatus: AcStatus) {
        val now = SystemClock.elapsedRealtime()
        _uiState.update { current ->
            val mergedStatus = if (now < tempAdjustingUntilMs) {
                serverStatus.copy(temp = current.status.temp)
            } else {
                serverStatus
            }
            current.copy(
                status = mergedStatus,
                isOnline = true,
                hasSyncedOnce = true
            )
        }
    }

    private fun showBanner(message: String, severity: BannerSeverity, autoHideMs: Long) {
        bannerAutoHideJob?.cancel()
        _uiState.update {
            it.copy(
                bannerMessage = message,
                bannerSeverity = severity
            )
        }
        if (autoHideMs > 0L) {
            bannerAutoHideJob = viewModelScope.launch {
                delay(autoHideMs)
                hideBanner()
            }
        }
    }

    private fun hideBanner() {
        bannerAutoHideJob?.cancel()
        _uiState.update { it.copy(bannerMessage = null) }
    }

    companion object {
        const val POLL_INTERVAL_MS = 2000L
        const val TEMP_DEBOUNCE_MS = 300L
        const val OPTIMISTIC_LOCK_MS = 2500L
    }
}
