package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SnifferResponse(
    @Json(name = "captured") val captured: Boolean = false,
    @Json(name = "protocol") val protocol: String = "",
    @Json(name = "bits") val bits: Int = 0,
    @Json(name = "hex") val hex: String = "",
    @Json(name = "func") val func: String = "",
    @Json(name = "count") val count: Int = 0,
    @Json(name = "age_sec") val ageSec: Int = -1,
    @Json(name = "unknown_ir_count") val unknownIrCount: Long = 0L,
    @Json(name = "last_unknown") val lastUnknown: UnknownIrFrame? = null,
    @Json(name = "history") val history: List<SnifferHistoryItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class UnknownIrFrame(
    @Json(name = "proto") val proto: String = "",
    @Json(name = "bits") val bits: Int = 0,
    @Json(name = "hex") val hex: String = "",
    @Json(name = "age_sec") val ageSec: Int = 0
)

@JsonClass(generateAdapter = true)
data class SnifferHistoryItem(
    @Json(name = "age_sec") val ageSec: Int = 0,
    @Json(name = "source") val source: String = "TSOP1738",
    @Json(name = "client") val client: String? = null,
    @Json(name = "proto") val proto: String = "VOLTAS",
    @Json(name = "bits") val bits: Int = 80,
    @Json(name = "hex") val hex: String = "",
    @Json(name = "func") val func: String = "Normal Run"
)
