package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Exact 22-field contract returned by ESP32 firmware v4.15-stable
 * on both GET /api/status and GET /api/set?...
 */
@JsonClass(generateAdapter = true)
data class AcStatus(
    @Json(name = "power") val power: Boolean = false,
    @Json(name = "temp") val temp: Int = 24,
    @Json(name = "mode") val mode: String = "cool",
    @Json(name = "fan") val fan: String = "auto",
    @Json(name = "swing_v") val swingV: Boolean = true,
    @Json(name = "turbo") val turbo: Boolean = false,
    @Json(name = "econo") val econo: Boolean = false,
    @Json(name = "sleep") val sleep: Boolean = false,
    @Json(name = "silent") val silent: Boolean = false,
    @Json(name = "timer_off") val timerOff: Int = 0,
    @Json(name = "convertible") val convertible: Int = 0,
    @Json(name = "sleep_lock") val sleepLock: Boolean = true,
    @Json(name = "light") val light: Boolean = true,
    @Json(name = "rssi") val rssi: Int = 0,
    @Json(name = "uptime") val uptime: Long = 0L,
    @Json(name = "free_heap") val freeHeap: Long = 0L,
    @Json(name = "reset_reason") val resetReason: String = "UNKNOWN",
    @Json(name = "wifi_drops") val wifiDrops: Long = 0L,
    @Json(name = "boot_count") val bootCount: Long = 0L,
    @Json(name = "source") val source: String = "Startup",
    @Json(name = "version") val version: String = "v4.15-stable",
    @Json(name = "power_watts") val powerWatts: Double = 0.0
) {
    val isSilentOrC7: Boolean
        get() = convertible == 7 || silent

    val isStandbyWattage: Boolean
        get() = powerWatts <= 3.0

    val isHighWattage: Boolean
        get() = powerWatts >= 850.0

    fun formattedWatts(): String {
        return if (powerWatts < 10.0) {
            String.format(Locale.US, "%.1f W", powerWatts)
        } else {
            "${powerWatts.roundToInt()} W"
        }
    }

    fun modeDisplayName(): String = when (mode.lowercase(Locale.US)) {
        "cool" -> "Cool"
        "dry" -> "Dry"
        "fan" -> "Fan"
        "auto" -> "Auto"
        else -> "Cool"
    }

    fun widgetStatusBadge(): String {
        if (!power) return "OFF"
        val baseMode = modeDisplayName().uppercase(Locale.US)
        return when {
            turbo -> "$baseMode • TURBO"
            sleep -> "$baseMode • SLEEP"
            isSilentOrC7 -> "$baseMode • C7"
            convertible in 1..6 -> {
                if (econo) "$baseMode • C$convertible • ECO" else "$baseMode • C$convertible"
            }
            econo -> "$baseMode • ECO"
            else -> baseMode
        }
    }

    /**
     * Concise single-line live telemetry summary for the center widget header pill.
     */
    fun widgetHeaderSummary(showOffline: Boolean, compact: Boolean): String {
        if (showOffline) {
            return if (compact) "OFFLINE" else "OFFLINE • TAP ↻"
        }
        if (!power) {
            return if (!compact && rssi != 0) "STANDBY • ${rssi} dBm" else "STANDBY"
        }
        val base = widgetStatusBadge()
        val hasPreset = turbo || sleep || isSilentOrC7 || convertible in 1..6 || econo
        val parts = mutableListOf(base)
        if (!hasPreset) {
            val fanShort = when (fan.lowercase(Locale.US)) {
                "medium" -> "MED"
                "low" -> "LOW"
                "high" -> "HIGH"
                else -> "AUTO"
            }
            parts.add(if (compact) fanShort else "FAN $fanShort")
        }
        if (timerOff > 0) {
            parts.add("${timerOff}m")
        }
        return parts.joinToString(" • ")
    }

    companion object {
        const val MIN_TEMP = 16
        const val MAX_TEMP = 30
        const val DEFAULT_BASE_URL = "http://192.168.1.17"
    }
}

/**
 * Mirrors firmware `sanitizeState()` and `/api/set` mutual-exclusion rules
 * so optimistic UI updates stay 100% consistent with CRLA018IND342404 hardware.
 */
object AcStateSanitizer {

    fun clampTemp(temp: Int): Int = temp.coerceIn(AcStatus.MIN_TEMP, AcStatus.MAX_TEMP)

    fun applyPower(current: AcStatus, powerOn: Boolean): AcStatus {
        return if (!powerOn) {
            current.copy(
                power = false,
                sleep = false,
                turbo = false,
                silent = false,
                econo = false,
                convertible = 0,
                timerOff = 0
            )
        } else {
            current.copy(power = true)
        }
    }

    fun applyTemp(current: AcStatus, targetTemp: Int): AcStatus {
        return current.copy(
            temp = clampTemp(targetTemp),
            power = true
        )
    }

    fun applyMode(current: AcStatus, mode: String): AcStatus {
        val validMode = if (mode in setOf("cool", "dry", "fan", "auto")) mode else "cool"
        return if (validMode != "cool") {
            current.copy(
                power = true,
                mode = validMode,
                sleep = false,
                econo = false,
                convertible = 0,
                silent = false,
                turbo = false
            )
        } else {
            current.copy(
                power = true,
                mode = "cool"
            )
        }
    }

    fun applyFan(current: AcStatus, fan: String): AcStatus {
        val validFan = if (fan in setOf("auto", "low", "medium", "high")) fan else "auto"
        return current.copy(
            fan = validFan,
            silent = false,
            turbo = false,
            convertible = if (current.convertible == 7) 0 else current.convertible
        )
    }

    fun applyTurbo(current: AcStatus, enabled: Boolean): AcStatus {
        return if (enabled) {
            current.copy(
                power = true,
                mode = "cool",
                turbo = true,
                econo = false,
                sleep = false,
                silent = false,
                convertible = 0
            )
        } else {
            current.copy(turbo = false)
        }
    }

    fun applyEco(current: AcStatus, enabled: Boolean): AcStatus {
        // Firmware rule: eco CAN be combined with Convertible C1–C7, but clears turbo & sleep
        return if (enabled) {
            current.copy(
                power = true,
                mode = "cool",
                econo = true,
                turbo = false,
                sleep = false,
                silent = false
            )
        } else {
            current.copy(econo = false)
        }
    }

    fun applySleep(current: AcStatus, enabled: Boolean): AcStatus {
        return if (enabled) {
            current.copy(
                power = true,
                mode = "cool",
                sleep = true,
                turbo = false,
                econo = false,
                silent = false,
                convertible = 0
            )
        } else {
            current.copy(sleep = false)
        }
    }

    fun applyConvertible(current: AcStatus, level: Int): AcStatus {
        val isActive = if (level == 7) current.isSilentOrC7 else (current.convertible == level)
        val nextLevel = if (isActive) 0 else level.coerceIn(0, 7)
        return if (nextLevel in 1..7) {
            current.copy(
                power = true,
                mode = "cool",
                convertible = nextLevel,
                silent = false,
                turbo = false,
                sleep = false,
                fan = if (nextLevel == 7) "low" else current.fan
            )
        } else {
            current.copy(
                convertible = 0,
                silent = false
            )
        }
    }
}
