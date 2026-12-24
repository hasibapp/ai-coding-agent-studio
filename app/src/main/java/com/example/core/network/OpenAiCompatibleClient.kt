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
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.UUID
import java.util.concurrent.TimeUnit

class OpenAiCompatibleClient : AiProviderClient {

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
                return@withContext Result.failure(IllegalArgumentException("Base URL must use https:// (or localhost for local servers)."))
            }
            if (config.apiKey.isBlank() && !config.baseUrl.contains("localhost") && !config.baseUrl.contains("127.0.0.1")) {
                return@withContext Result.failure(IllegalArgumentException("API key is empty. Configure it in API Settings."))
            }

            val useStreaming = config.streamingEnabled && onTextDelta != null && tools.isEmpty()
            val bodyJson = JSONObject().apply {
                put("model", config.modelName.trim())
                put("temperature", config.temperature.toDouble())
                put("max_tokens", config.maxTokens)
                put("stream", useStreaming)
                put("messages", buildMessagesArray(messages))
                if (tools.isNotEmpty()) {
                    put("tools", buildToolsArray(tools))
                    put("tool_choice", "auto")
                }
            }

            val endpoint = "${normalizeBaseUrl(config.baseUrl)}/chat/completions"
            val requestBuilder = Request.Builder()
                .url(endpoint)
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Content-Type", "application/json")
            if (config.apiKey.isNotBlank()) {
                requestBuilder.header("Authorization", "Bearer ${config.apiKey.trim()}")
            }
            config.customHeaders.forEach { (k, v) -> requestBuilder.header(k, v) }

            val client = buildClient(config.timeoutSeconds)
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    val errText = response.body?.string().orEmpty()
                    val clean = PromptGuard.redactSecrets(extractApiError(response.code, errText), listOf(config.apiKey))
                    return@withContext Result.failure(IOException(clean))
                }
                val body = response.body ?: return@withContext Result.failure(IOException("Empty response body from provider."))
                if (useStreaming) {
                    val fullText = StringBuilder()
                    var promptTokens = 0
                    var completionTokens = 0
                    var finishReason = "stop"
                    BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                        var line = reader.readLine()
                        while (line != null) {
                            if (line.startsWith("data:")) {
                                val data = line.removePrefix("data:").trim()
                                if (data == "[DONE]") break
                                if (data.isNotEmpty()) {
                                    runCatching {
                                        val chunk = JSONObject(data)
                                        val choice = chunk.optJSONArray("choices")?.optJSONObject(0)
                                        val delta = choice?.optJSONObject("delta")?.optString("content", "") ?: ""
                                        if (delta.isNotEmpty()) {
                                            fullText.append(delta)
                                            onTextDelta?.invoke(delta)
                                        }
                                        val reason = choice?.optString("finish_reason", "")
                                        if (!reason.isNullOrBlank() && reason != "null") finishReason = reason
                                        chunk.optJSONObject("usage")?.let { u ->
                                            promptTokens = u.optInt("prompt_tokens", promptTokens)
                                            completionTokens = u.optInt("completion_tokens", completionTokens)
                                        }
                                    }
                                }
                            }
                            line = reader.readLine()
                        }
                    }
                    Result.success(
                        AiResponse(
                            content = fullText.toString(),
                            usage = TokenUsage(promptTokens, completionTokens),
                            finishReason = finishReason,
                        )
                    )
                } else {
                    val raw = body.string()
                    Result.success(parseCompletionResponse(raw, onTextDelta))
                }
            }
        } catch (e: Exception) {
            val safe = PromptGuard.redactSecrets(e.message ?: "Request failed.", listOf(config.apiKey))
            Result.failure(IOException(safe, e))
        }
    }

    override suspend fun testConnection(config: ResolvedApiConfig): ConnectionTestResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            if (!PromptGuard.isSafeBaseUrl(config.baseUrl)) {
                return@withContext ConnectionTestResult(false, 0, "Base URL must start with https:// (or localhost).")
            }
            val modelsUrl = "${normalizeBaseUrl(config.baseUrl)}/models"
            val builder = Request.Builder().url(modelsUrl).get()
            if (config.apiKey.isNotBlank()) builder.header("Authorization", "Bearer ${config.apiKey.trim()}")
            config.customHeaders.forEach { (k, v) -> builder.header(k, v) }

            val client = buildClient(config.timeoutSeconds.coerceAtMost(20))
            client.newCall(builder.build()).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyText = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val models = mutableListOf<String>()
                    runCatching {
                        val arr = JSONObject(bodyText).optJSONArray("data")
                        if (arr != null) {
                            for (i in 0 until minOf(arr.length(), 15)) {
                                arr.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }?.let(models::add)
                            }
                        }
                    }
                    val modelMsg = if (models.isNotEmpty()) "${models.size} models listed." else "Endpoint reachable."
                    return@withContext ConnectionTestResult(true, latency, "Connected (${latency}ms). $modelMsg", models)
                }
                val err = PromptGuard.redactSecrets(extractApiError(response.code, bodyText), listOf(config.apiKey))
                ConnectionTestResult(false, latency, err)
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            val err = PromptGuard.redactSecrets(e.message ?: "Connection failed.", listOf(config.apiKey))
            ConnectionTestResult(false, latency, err)
        }
    }

    private fun buildMessagesArray(messages: List<AiMessage>): JSONArray {
        val array = JSONArray()
        messages.forEach { msg ->
            val obj = JSONObject()
            obj.put("role", msg.role)
            if (msg.role == "tool") {
                obj.put("tool_call_id", msg.toolCallId ?: "call_0")
                obj.put("content", msg.content)
            } else if (msg.role == "assistant" && msg.toolCalls.isNotEmpty()) {
                obj.put("content", if (msg.content.isBlank()) JSONObject.NULL else msg.content)
                val callsArr = JSONArray()
                msg.toolCalls.forEach { call ->
                    callsArr.put(
                        JSONObject().apply {
                            put("id", call.id)
                            put("type", "function")
                            put(
                                "function",
                                JSONObject().apply {
                                    put("name", call.name)
                                    put("arguments", call.argumentsJson)
                                },
                            )
                        }
                    )
                }
                obj.put("tool_calls", callsArr)
            } else {
                obj.put("content", msg.content)
            }
            array.put(obj)
        }
        return array
    }

    private fun buildToolsArray(tools: List<ToolSchema>): JSONArray {
        val array = JSONArray()
        tools.forEach { tool ->
            array.put(
                JSONObject().apply {
                    put("type", "function")
                    put(
                        "function",
                        JSONObject().apply {
                            put("name", tool.name)
                            put("description", tool.description)
                            put("parameters", tool.parametersSchema)
                        },
                    )
                }
            )
        }
        return array
    }

    private fun parseCompletionResponse(raw: String, onTextDelta: ((String) -> Unit)?): AiResponse {
        val json = JSONObject(raw)
        val choice = json.optJSONArray("choices")?.optJSONObject(0)
            ?: throw IOException("Response missing choices array.")
        val message = choice.optJSONObject("message")
            ?: throw IOException("Response missing message object.")
        val content = if (message.isNull("content")) "" else message.optString("content", "")
        if (content.isNotEmpty()) onTextDelta?.invoke(content)

        val toolCalls = mutableListOf<AiToolCall>()
        val toolCallsArr = message.optJSONArray("tool_calls")
        if (toolCallsArr != null) {
            for (i in 0 until toolCallsArr.length()) {
                val tc = toolCallsArr.optJSONObject(i) ?: continue
                val fn = tc.optJSONObject("function") ?: continue
                toolCalls.add(
                    AiToolCall(
                        id = tc.optString("id").ifBlank { "call_${UUID.randomUUID().toString().take(8)}" },
                        name = fn.optString("name"),
                        argumentsJson = fn.optString("arguments", "{}"),
                    )
                )
            }
        }
        val usageObj = json.optJSONObject("usage")
        val usage = TokenUsage(
            promptTokens = usageObj?.optInt("prompt_tokens", 0) ?: 0,
            completionTokens = usageObj?.optInt("completion_tokens", 0) ?: 0,
        )
        return AiResponse(
            content = content,
            toolCalls = toolCalls,
            usage = usage,
            finishReason = choice.optString("finish_reason", "stop"),
        )
    }

    private fun extractApiError(code: Int, rawBody: String): String {
        val detail = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: rawBody.take(220)
        return when (code) {
            401 -> "Authentication failed (401). Verify your API key."
            403 -> "Access denied (403): $detail"
            404 -> "Endpoint or model not found (404): $detail"
            429 -> "Rate limit exceeded (429). Wait and retry."
            in 500..599 -> "Provider server error ($code): $detail"
            else -> "API error ($code): $detail"
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
