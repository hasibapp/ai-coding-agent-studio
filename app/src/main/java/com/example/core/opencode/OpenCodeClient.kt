package com.example.core.opencode

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Lightweight HTTP client for the OpenCode server API.
 * Supports remote servers configured with a base URL and optional Authorization header.
 */
class OpenCodeClient {

    data class HttpResult(
        val ok: Boolean,
        val code: Int,
        val body: String,
        val error: String? = null,
    )

    suspend fun request(
        baseUrl: String,
        method: String,
        path: String,
        authHeader: String = "",
        timeoutSeconds: Int = 30,
        jsonBody: String? = null,
    ): HttpResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isEmpty()) {
            return@withContext HttpResult(false, 0, "", "Base URL is empty.")
        }
        val timeout = timeoutSeconds.coerceIn(5, 3600).toLong()
        val client = OkHttpClient.Builder()
            .connectTimeout(timeout.coerceAtMost(30L), TimeUnit.SECONDS)
            .readTimeout(timeout, TimeUnit.SECONDS)
            .writeTimeout(timeout, TimeUnit.SECONDS)
            .build()
        try {
            val builder = Request.Builder().url(cleanBase + path)
            if (authHeader.isNotBlank()) {
                builder.header("Authorization", authHeader.trim())
            }
            when (method.uppercase()) {
                "POST" -> builder.post((jsonBody ?: "{}").toRequestBody(JSON_MEDIA_TYPE))
                "PUT" -> builder.put((jsonBody ?: "{}").toRequestBody(JSON_MEDIA_TYPE))
                "DELETE" -> builder.delete()
                else -> builder.get()
            }
            client.newCall(builder.build()).execute().use { response ->
                HttpResult(
                    ok = response.isSuccessful,
                    code = response.code,
                    body = response.body?.string().orEmpty(),
                    error = if (response.isSuccessful) null else "HTTP ${response.code}",
                )
            }
        } catch (e: Exception) {
            HttpResult(false, 0, "", e.message ?: "Connection failed")
        }
    }

    suspend fun health(
        baseUrl: String,
        authHeader: String,
        timeoutSeconds: Int,
    ): Result<String> {
        val res = request(baseUrl, "GET", "/global/health", authHeader, timeoutSeconds)
        if (!res.ok) {
            return Result.failure(IllegalStateException(res.error ?: "Health check failed"))
        }
        val version = runCatching { JSONObject(res.body).optString("version") }.getOrNull().orEmpty()
        val msg = if (version.isNotBlank()) "Connected to OpenCode $version" else "Connected to OpenCode server"
        return Result.success(msg)
    }

    suspend fun listSessions(
        baseUrl: String,
        authHeader: String,
        timeoutSeconds: Int,
    ): Result<List<OpenCodeSession>> {
        val res = request(baseUrl, "GET", "/session", authHeader, timeoutSeconds)
        if (!res.ok) {
            return Result.failure(IllegalStateException(res.error ?: "Failed to list sessions"))
        }
        return runCatching {
            val body = res.body.trim()
            val array = if (body.startsWith("[")) JSONArray(body) else JSONArray()
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        OpenCodeSession(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            directory = obj.optString("directory"),
                            updated = obj.optLong("updated", 0L),
                        )
                    )
                }
            }
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
