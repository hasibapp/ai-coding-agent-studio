package com.example.core.network

import com.example.core.security.PromptGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Real Google Gemini REST API adapter supporting generateContent, functionDeclarations,
 * functionCall / functionResponse round-trips, and API key passed via x-goog-api-key header.
 */
class GeminiRestClient : AiProviderClient {

    private fun buildClient(timeoutSeconds: Int): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(timeoutSeconds.toLong().coerceIn(5, 120), TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds.toLong().coerceIn(10, 180), TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

    private fun normalizeBaseUrl(baseUrl: String): String =
        baseUrl.trim().trimEnd('/')

    override suspend fun chat(
        config: ResolvedApiConfig,
        messages: List<AiMessage>,
        tools: List<ToolSchema>,
        onTextDelta: ((String) -> Unit)?,
    ): Result<AiResponse> = withContext(Dispatchers.IO) {
        try {
            if (!PromptGuard.isSafeBaseUrl(config.baseUrl)) {
                return@withContext Result.failure(IllegalArgumentException("Base URL must use https://."))
            }
            if (config.apiKey.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Gemini API key is empty. Configure it in API Settings."))
            }

            val systemText = messages.filter { it.role == "system" }.joinToString("\n\n") { it.content }
            val contents = buildContents(messages.filter { it.role != "system" })

            val payload = JSONObject().apply {
                if (systemText.isNotBlank()) {
                    put(
                        "system_instruction",
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText))),
                    )
                }
                put("contents", contents)
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", config.temperature.toDouble())
                        put("maxOutputTokens", config.maxTokens)
                    },
                )
                if (tools.isNotEmpty()) {
                    val declarations = JSONArray()
                    tools.forEach { tool ->
                        declarations.put(
                            JSONObject().apply {
                                put("name", tool.name)
                                put("description", tool.description)
                                put("parameters", tool.parametersSchema)
                            }
                        )
                    }
                    put("tools", JSONArray().put(JSONObject().put("functionDeclarations", declarations)))
                }
            }

            val model = config.modelName.trim().removePrefix("models/")
            val url = "${normalizeBaseUrl(config.baseUrl)}/models/$model:generateContent"
            val reqBuilder = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", config.apiKey.trim())
            config.customHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }

            val client = buildClient(config.timeoutSeconds)
            client.newCall(reqBuilder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val clean = PromptGuard.redactSecrets(extractError(response.code, raw), listOf(config.apiKey))
                    return@withContext Result.failure(IOException(clean))
                }
                val parsed = parseGeminiResponse(raw)
                if (parsed.content.isNotEmpty()) onTextDelta?.invoke(parsed.content)
                Result.success(parsed)
            }
        } catch (e: Exception) {
            val safe = PromptGuard.redactSecrets(e.message ?: "Gemini request failed.", listOf(config.apiKey))
            Result.failure(IOException(safe, e))
        }
    }

    override suspend fun testConnection(config: ResolvedApiConfig): ConnectionTestResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            if (!PromptGuard.isSafeBaseUrl(config.baseUrl)) {
                return@withContext ConnectionTestResult(false, 0, "Base URL must start with https://.")
            }
            if (config.apiKey.isBlank()) {
                return@withContext ConnectionTestResult(false, 0, "Enter a Gemini API key first.")
            }
            val url = "${normalizeBaseUrl(config.baseUrl)}/models"
            val req = Request.Builder()
                .url(url)
                .get()
                .header("x-goog-api-key", config.apiKey.trim())
                .build()

            val client = buildClient(config.timeoutSeconds.coerceAtMost(20))
            client.newCall(req).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val raw = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val models = mutableListOf<String>()
                    runCatching {
                        val arr = JSONObject(raw).optJSONArray("models")
                        if (arr != null) {
                            for (i in 0 until minOf(arr.length(), 15)) {
                                arr.optJSONObject(i)?.optString("name")?.removePrefix("models/")
                                    ?.takeIf { it.isNotBlank() }?.let(models::add)
                            }
                        }
                    }
                    return@withContext ConnectionTestResult(true, latency, "Connected (${latency}ms). ${models.size} models found.", models)
                }
                val err = PromptGuard.redactSecrets(extractError(response.code, raw), listOf(config.apiKey))
                ConnectionTestResult(false, latency, err)
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            val err = PromptGuard.redactSecrets(e.message ?: "Connection failed.", listOf(config.apiKey))
            ConnectionTestResult(false, latency, err)
        }
    }

    private fun buildContents(messages: List<AiMessage>): JSONArray {
        val arr = JSONArray()
        messages.forEach { msg ->
            when (msg.role) {
                "user" -> {
                    arr.put(
                        JSONObject().apply {
                            put("role", "user")
                            put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
                        }
                    )
                }
                "assistant" -> {
                    val parts = JSONArray()
                    if (msg.content.isNotBlank()) {
                        parts.put(JSONObject().put("text", msg.content))
                    }
                    msg.toolCalls.forEach { call ->
                        val argsObj = runCatching { JSONObject(call.argumentsJson) }.getOrElse { JSONObject() }
                        parts.put(
                            JSONObject().put(
                                "functionCall",
                                JSONObject().apply {
                                    put("name", call.name)
                                    put("args", argsObj)
                                },
                            )
                        )
                    }
                    if (parts.length() > 0) {
                        arr.put(JSONObject().put("role", "model").put("parts", parts))
                    }
                }
                "tool" -> {
                    val respObj = JSONObject().put("result", msg.content)
                    val part = JSONObject().put(
                        "functionResponse",
                        JSONObject().apply {
                            put("name", msg.toolName ?: "tool")
                            put("response", respObj)
                        },
                    )
                    arr.put(JSONObject().put("role", "user").put("parts", JSONArray().put(part)))
                }
            }
        }
        return arr
    }

    private fun parseGeminiResponse(raw: String): AiResponse {
        val json = JSONObject(raw)
        val candidate = json.optJSONArray("candidates")?.optJSONObject(0)
            ?: throw IOException("No candidates returned by Gemini API.")
        val parts = candidate.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
        val textSb = StringBuilder()
        val toolCalls = mutableListOf<AiToolCall>()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.has("text")) {
                textSb.append(part.optString("text", ""))
            }
            if (part.has("functionCall")) {
                val fc = part.optJSONObject("functionCall") ?: continue
                toolCalls.add(
                    AiToolCall(
                        id = "call_${UUID.randomUUID().toString().take(8)}",
                        name = fc.optString("name"),
                        argumentsJson = fc.optJSONObject("args")?.toString() ?: "{}",
                    )
                )
            }
        }
        val usageMeta = json.optJSONObject("usageMetadata")
        val usage = TokenUsage(
            promptTokens = usageMeta?.optInt("promptTokenCount", 0) ?: 0,
            completionTokens = usageMeta?.optInt("candidatesTokenCount", 0) ?: 0,
        )
        return AiResponse(
            content = textSb.toString(),
            toolCalls = toolCalls,
            usage = usage,
            finishReason = candidate.optString("finishReason", "STOP"),
        )
    }

    private fun extractError(code: Int, rawBody: String): String {
        val detail = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: rawBody.take(220)
        return when (code) {
            400 -> "Bad request (400): $detail"
            401, 403 -> "Invalid Gemini API key or permission denied ($code): $detail"
            404 -> "Gemini model not found (404): $detail"
            429 -> "Gemini rate limit exceeded (429). Retry shortly."
            in 500..599 -> "Gemini server error ($code): $detail"
            else -> "Gemini API error ($code): $detail"
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
