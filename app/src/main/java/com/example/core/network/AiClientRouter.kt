package com.example.core.network

class AiClientRouter(
    private val openAiClient: OpenAiCompatibleClient = OpenAiCompatibleClient(),
    private val geminiClient: GeminiRestClient = GeminiRestClient(),
) : AiProviderClient {
    private fun clientFor(config: ResolvedApiConfig): AiProviderClient = when (config.providerType) {
        ApiProviderType.GEMINI -> geminiClient
        ApiProviderType.OPENAI_COMPATIBLE, ApiProviderType.CUSTOM -> openAiClient
    }

    override suspend fun chat(
        config: ResolvedApiConfig,
        messages: List<AiMessage>,
        tools: List<ToolSchema>,
        onTextDelta: ((String) -> Unit)?,
    ): Result<AiResponse> = clientFor(config).chat(config, messages, tools, onTextDelta)

    override suspend fun testConnection(config: ResolvedApiConfig): ConnectionTestResult =
        clientFor(config).testConnection(config)
}
