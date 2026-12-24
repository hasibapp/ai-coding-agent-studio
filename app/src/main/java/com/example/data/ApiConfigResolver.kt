package com.example.data

import com.example.core.database.ApiProfileEntity
import com.example.core.network.ApiProviderType
import com.example.core.network.ResolvedApiConfig
import com.example.core.network.parseCustomHeaders
import com.example.core.security.KeystoreCipher

fun ApiProfileEntity.toResolvedConfig(cipher: KeystoreCipher): ResolvedApiConfig {
    val provider = runCatching { ApiProviderType.valueOf(providerType) }.getOrDefault(ApiProviderType.OPENAI_COMPATIBLE)
    return ResolvedApiConfig(
        profileId = id,
        name = name,
        providerType = provider,
        baseUrl = baseUrl,
        apiKey = cipher.decrypt(encryptedApiKey),
        modelName = modelName,
        temperature = temperature,
        maxTokens = maxTokens,
        timeoutSeconds = timeoutSeconds,
        customHeaders = parseCustomHeaders(customHeadersJson),
        streamingEnabled = streamingEnabled,
    )
}
