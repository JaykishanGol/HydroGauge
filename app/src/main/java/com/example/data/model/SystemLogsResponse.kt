package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SystemLogsResponse(
    @Json(name = "version") val version: String = "v4.15-stable",
    @Json(name = "boot_count") val bootCount: Long = 0L,
    @Json(name = "reset_reason") val resetReason: String = "UNKNOWN",
    @Json(name = "uptime_sec") val uptimeSec: Long = 0L,
    @Json(name = "free_heap") val freeHeap: Long = 0L,
    @Json(name = "min_free_heap") val minFreeHeap: Long = 0L,
    @Json(name = "rssi") val rssi: Int = 0,
    @Json(name = "wifi_drops") val wifiDrops: Long = 0L,
    @Json(name = "mqtt_drops") val mqttDrops: Long = 0L,
    @Json(name = "http_slow_count") val httpSlowCount: Long = 0L,
    @Json(name = "unknown_ir_count") val unknownIrCount: Long = 0L,
    @Json(name = "logs") val logs: List<DiagLogEntry> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DiagLogEntry(
    @Json(name = "age_sec") val ageSec: Int = 0,
    @Json(name = "cat") val category: String = "INFO",
    @Json(name = "msg") val message: String = ""
)
