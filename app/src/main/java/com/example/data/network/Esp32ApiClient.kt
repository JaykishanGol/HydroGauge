package com.example.data.network

import com.example.data.model.AcStatus
import com.example.data.model.SnifferResponse
import com.example.data.model.SystemLogsResponse
import com.example.data.prefs.AcPreferencesStore
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Low-latency local LAN HTTP client for the ESP32 Croma AC controller.
 * - Strict 3500ms connect/read/write/call timeouts
 * - Disk caching explicitly disabled (`cache(null)`)
 * - Forces `Cache-Control: no-store, no-cache` on every request
 * - Dynamically builds URLs from the shared DataStore baseUrl
 */
class Esp32ApiClient(
    val moshi: Moshi = Moshi.Builder().build()
) {
    private val statusAdapter = moshi.adapter(AcStatus::class.java)
    private val snifferAdapter = moshi.adapter(SnifferResponse::class.java)
    private val logsAdapter = moshi.adapter(SystemLogsResponse::class.java)

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cache(null)
        .connectTimeout(REQUEST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .readTimeout(REQUEST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .writeTimeout(REQUEST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .callTimeout(REQUEST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false) // Retries are explicitly controlled in AcRepository (never retry `light`)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Cache-Control", "no-store, no-cache, must-revalidate")
                .header("Pragma", "no-cache")
                .header("Accept", "application/json")
                .build()
            chain.proceed(request)
        }
        .build()

    suspend fun getStatus(baseUrl: String): AcStatus = executeJsonGet(
        baseUrl = baseUrl,
        path = "/api/status",
        queryParams = emptyMap()
    ) { body ->
        statusAdapter.fromJson(body) ?: throw IOException("Empty /api/status JSON payload")
    }

    suspend fun sendSetCommand(baseUrl: String, params: Map<String, String>): AcStatus = executeJsonGet(
        baseUrl = baseUrl,
        path = "/api/set",
        queryParams = params
    ) { body ->
        statusAdapter.fromJson(body) ?: throw IOException("Empty /api/set JSON payload")
    }

    suspend fun getSniffer(baseUrl: String): SnifferResponse = executeJsonGet(
        baseUrl = baseUrl,
        path = "/api/sniffer",
        queryParams = emptyMap()
    ) { body ->
        snifferAdapter.fromJson(body) ?: throw IOException("Empty /api/sniffer JSON payload")
    }

    suspend fun getLogs(baseUrl: String): SystemLogsResponse = executeJsonGet(
        baseUrl = baseUrl,
        path = "/api/logs",
        queryParams = emptyMap()
    ) { body ->
        logsAdapter.fromJson(body) ?: throw IOException("Empty /api/logs JSON payload")
    }

    private suspend fun <T> executeJsonGet(
        baseUrl: String,
        path: String,
        queryParams: Map<String, String>,
        parser: (String) -> T
    ): T = withContext(Dispatchers.IO) {
        val normalized = AcPreferencesStore.normalizeBaseUrl(baseUrl)
        val parsedBase = normalized.toHttpUrlOrNull()
            ?: throw IOException("Invalid ESP32 URL: $normalized")

        val urlBuilder = parsedBase.newBuilder()
            .encodedPath(path)

        queryParams.forEach { (key, value) ->
            urlBuilder.addQueryParameter(key, value)
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .cacheControl(CacheControl.FORCE_NETWORK)
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} from $path")
            }
            val bodyString = response.body?.string()
                ?: throw IOException("Null response body from $path")
            parser(bodyString)
        }
    }

    companion object {
        const val REQUEST_TIMEOUT_MS = 3500L
    }
}
