package com.example.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.example.data.model.AcStateSanitizer
import com.example.data.repository.AcRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WidgetActionParams {
    val TempDeltaKey = ActionParameters.Key<Int>("temp_delta")
    val PresetKey = ActionParameters.Key<String>("preset_key")
    val ModeKey = ActionParameters.Key<String>("mode_key")
    val FanKey = ActionParameters.Key<String>("fan_key")
    val ConvertibleKey = ActionParameters.Key<Int>("convertible_key")

    const val PRESET_SLEEP = "sleep"
    const val PRESET_ECO = "eco"
    const val PRESET_TURBO = "turbo"
    const val PRESET_SILENT_C7 = "silent_c7"
}

/**
 * Triggers GET /api/status from the home screen widget header Refresh button.
 */
class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.IO) {
            val repo = AcRepository.getInstance(context)
            repo.refreshStatus(
                syncWidget = true,
                forceWidgetUpdate = true
            )
            if (repo.getSnapshot().liveSyncEnabled && !AcLiveSyncService.isRunning) {
                AcLiveSyncService.start(context)
            }
        }
    }
}

/**
 * Steps temperature by delta (-1 or +1), clamped to 16..30 °C, and powers AC ON.
 * Sends GET /api/set?temp=<newTemp>&power=1.
 */
class TempStepWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val delta = parameters[WidgetActionParams.TempDeltaKey] ?: return
        withContext(Dispatchers.IO) {
            val repo = AcRepository.getInstance(context)
            val current = repo.getSnapshot().status
            val nextTemp = AcStateSanitizer.clampTemp(current.temp + delta)
            repo.sendCommand(
                params = mapOf(
                    "temp" to nextTemp.toString(),
                    "power" to "1"
                ),
                syncWidget = true
            )
        }
    }
}

/**
 * Toggles AC power directly from the home screen widget.
 * Sends GET /api/set?power=1 or power=0.
 */
class TogglePowerWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.IO) {
            val repo = AcRepository.getInstance(context)
            val current = repo.getSnapshot().status
            val nextPower = !current.power
            repo.sendCommand(
                params = mapOf("power" to if (nextPower) "1" else "0"),
                syncWidget = true
            )
        }
    }
}

/**
 * Toggles one of the 4 widget quick presets: Sleep, Eco, Turbo, or Silent (C7).
 * Strictly follows ESP32 v4.15-stable mutual-exclusion and Cool-only rules.
 */
class TogglePresetWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val preset = parameters[WidgetActionParams.PresetKey] ?: return
        withContext(Dispatchers.IO) {
            val repo = AcRepository.getInstance(context)
            val current = repo.getSnapshot().status
            val params: Map<String, String> = when (preset) {
                WidgetActionParams.PRESET_SLEEP -> {
                    val enable = !(current.power && current.sleep)
                    if (enable) mapOf("sleep" to "1", "power" to "1")
                    else mapOf("sleep" to "0")
                }

                WidgetActionParams.PRESET_ECO -> {
                    val enable = !(current.power && current.econo)
                    if (enable) mapOf("eco" to "1", "power" to "1")
                    else mapOf("eco" to "0")
                }

                WidgetActionParams.PRESET_TURBO -> {
                    val enable = !(current.power && current.turbo)
                    if (enable) mapOf("turbo" to "1", "power" to "1")
                    else mapOf("turbo" to "0")
                }

                WidgetActionParams.PRESET_SILENT_C7 -> {
                    val enable = !(current.power && current.isSilentOrC7)
                    if (enable) mapOf("convertible" to "7", "power" to "1")
                    else mapOf("convertible" to "0")
                }

                else -> return@withContext
            }

            repo.sendCommand(params = params, syncWidget = true)
        }
    }
}

/**
 * Sets operation mode (cool, dry, fan, auto) and powers AC ON from medium/large widgets.
 */
class SetModeWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val mode = parameters[WidgetActionParams.ModeKey] ?: return
        withContext(Dispatchers.IO) {
            AcRepository.getInstance(context).sendCommand(
                params = mapOf("mode" to mode, "power" to "1"),
                syncWidget = true
            )
        }
    }
}

/**
 * Sets fan speed (auto, low, medium, high) from large widgets.
 */
class SetFanWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val fan = parameters[WidgetActionParams.FanKey] ?: return
        withContext(Dispatchers.IO) {
            val repo = AcRepository.getInstance(context)
            val current = repo.getSnapshot().status
            val params = buildMap {
                put("fan", fan)
                if (current.power) put("power", "1")
            }
            repo.sendCommand(params = params, syncWidget = true)
        }
    }
}

/**
 * Toggles vertical swing louver from medium/large widgets.
 */
class ToggleSwingWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.IO) {
            val repo = AcRepository.getInstance(context)
            val current = repo.getSnapshot().status
            val nextSwing = !current.swingV
            val params = buildMap {
                put("swing", if (nextSwing) "1" else "0")
                if (current.power) put("power", "1")
            }
            repo.sendCommand(params = params, syncWidget = true)
        }
    }
}

/**
 * Selects or toggles off a 7-in-1 Convertible tonnage level (C1–C6) from large widgets.
 */
class SetConvertibleWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val level = parameters[WidgetActionParams.ConvertibleKey] ?: return
        withContext(Dispatchers.IO) {
            val repo = AcRepository.getInstance(context)
            val current = repo.getSnapshot().status
            val nextLevel = if (current.power && current.convertible == level) 0 else level
            val params = buildMap {
                put("convertible", nextLevel.toString())
                if (nextLevel >= 1) put("power", "1")
            }
            repo.sendCommand(params = params, syncWidget = true)
        }
    }
}

/**
 * Toggles indoor LED panel display from extra-large widgets.
 * Firmware safety rule: strictly gated on power == true and NEVER auto-retried by AcRepository.
 */
class TogglePanelDisplayWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.IO) {
            val repo = AcRepository.getInstance(context)
            val current = repo.getSnapshot().status
            if (!current.power) return@withContext
            val nextLight = !current.light
            repo.sendCommand(
                params = mapOf("light" to if (nextLight) "1" else "0"),
                syncWidget = true
            )
        }
    }
}

/**
 * Toggles Sleep Guardian lock from extra-large widgets.
 */
class ToggleSleepLockWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.IO) {
            val repo = AcRepository.getInstance(context)
            val current = repo.getSnapshot().status
            val nextLock = !current.sleepLock
            repo.sendCommand(
                params = mapOf("sleep_lock" to if (nextLock) "1" else "0"),
                syncWidget = true
            )
        }
    }
}

/**
 * Cycles the ESP32 non-blocking Off Timer from extra-large widgets: Off -> 60m -> 120m -> Off.
 * Gated on power == true (timer is automatically 0 when AC is OFF).
 */
class CycleOffTimerWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.IO) {
            val repo = AcRepository.getInstance(context)
            val current = repo.getSnapshot().status
            if (!current.power) return@withContext
            val nextMinutes = when {
                current.timerOff <= 0 -> 60
                current.timerOff < 90 -> 120
                else -> 0
            }
            repo.sendCommand(
                params = mapOf("timer_off" to nextMinutes.toString()),
                syncWidget = true
            )
        }
    }
}

