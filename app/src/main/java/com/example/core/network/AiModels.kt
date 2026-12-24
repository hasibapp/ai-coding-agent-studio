package com.example.core.network

import org.json.JSONObject

enum class ApiProviderType(val displayName: String, val defaultBaseUrl: String, val defaultModel: String) {
    OPENAI_COMPATIBLE(
        displayName = "OpenAI-Compatible",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
    ),
    GEMINI(
        displayName = "Google Gemini API",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
    ),
    CUSTOM(
        displayName = "Custom Adapter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "anthropic/claude-3.5-sonnet",
    ),
}

data class ResolvedApiConfig(
    val profileId: Long,
    val name: String,
    val providerType: ApiProviderType,
    val baseUrl: String,
    val apiKey: String,
    val modelName: String,
    val temperature: Float,
    val maxTokens: Int,
    val timeoutSeconds: Int,
    val customHeaders: Map<String, String>,
    val streamingEnabled: Boolean,
)

data class AiToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String,
)

data class AiMessage(
    val role: String, // "system", "user", "assistant", "tool"
    val content: String,
    val toolCalls: List<AiToolCall> = emptyList(),
    val toolCallId: String? = null,
    val toolName: String? = null,
)

data class ToolSchema(
    val name: String,
    val description: String,
    val parametersSchema: JSONObject,
)

data class TokenUsage(
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = promptTokens + completionTokens,
)

data class AiResponse(
    val content: String,
    val toolCalls: List<AiToolCall> = emptyList(),
    val usage: TokenUsage = TokenUsage(),
    val finishReason: String = "stop",
)

data class ConnectionTestResult(
    val success: Boolean,
    val latencyMs: Long,
    val message: String,
    val availableModels: List<String> = emptyList(),
)

sealed interface StreamEvent {
    data class TextDelta(val delta: String) : StreamEvent
    data class Completed(val response: AiResponse) : StreamEvent
    data class Error(val message: String) : StreamEvent
}

interface AiProviderClient {
    suspend fun chat(
        config: ResolvedApiConfig,
        messages: List<AiMessage>,
        tools: List<ToolSchema> = emptyList(),
        onTextDelta: ((String) -> Unit)? = null,
    ): Result<AiResponse>

    suspend fun testConnection(config: ResolvedApiConfig): ConnectionTestResult
}

fun parseCustomHeaders(json: String): Map<String, String> {
    if (json.isBlank() || json.trim() == "{}") return emptyMap()
    return try {
        val obj = JSONObject(json)
        val map = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next().trim()
            val v = obj.optString(k, "").trim()
            if (k.isNotEmpty() && v.isNotEmpty()) {
                map[k] = v
            }
        }
        map
    } catch (_: Exception) {
        emptyMap()
    }
}
