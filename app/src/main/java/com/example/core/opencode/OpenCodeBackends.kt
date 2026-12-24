package com.example.core.opencode

import com.example.core.security.SecureTokenStore

class RemoteOpenCodeBackend(
    private val tokenStore: SecureTokenStore,
    private val client: OpenCodeClient,
) {
    private fun baseUrl(): String = tokenStore.getOpenCodeBaseUrl().ifBlank { SecureTokenStore.DEFAULT_OPENCODE_URL }
    private fun auth(): String = tokenStore.getOpenCodeAuthHeader()
    private fun timeout(): Int = tokenStore.getOpenCodeTimeoutSeconds()

    suspend fun checkHealth(): Result<String> =
        client.health(baseUrl(), auth(), timeout())

    suspend fun listSessions(): Result<List<OpenCodeSession>> =
        client.listSessions(baseUrl(), auth(), timeout())
}

class OpenCodeRuntimeBackend(
    private val runtimeManager: OpenCodeRuntimeManager,
    private val tokenStore: SecureTokenStore,
    private val client: OpenCodeClient,
) {
    val state = runtimeManager.state

    fun startRuntime(): Result<Unit> =
        runtimeManager.start(tokenStore.getOpenCodePort(), tokenStore.getOpenCodeAuthHeader())

    fun stopRuntime() = runtimeManager.stop()

    private fun baseUrl(): String = "http://127.0.0.1:${tokenStore.getOpenCodePort()}"

    suspend fun checkHealth(): Result<String> =
        client.health(baseUrl(), tokenStore.getOpenCodeAuthHeader(), tokenStore.getOpenCodeTimeoutSeconds())

    suspend fun listSessions(): Result<List<OpenCodeSession>> =
        client.listSessions(baseUrl(), tokenStore.getOpenCodeAuthHeader(), tokenStore.getOpenCodeTimeoutSeconds())
}
