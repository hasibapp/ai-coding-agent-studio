package com.example.ui.viewmodel

import android.content.Context
import android.webkit.WebView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.mcp.BrowserMcpService
import com.example.core.mcp.BrowserMcpState
import com.example.core.opencode.OpenCodeRuntimeService
import com.example.core.opencode.OpenCodeSession
import com.example.core.security.SecureTokenStore
import com.example.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BrowserMcpViewModel(private val container: AppContainer) : ViewModel() {
    private val tokenStore = container.secureTokenStore

    val state: StateFlow<BrowserMcpState> = container.browserMcpState

    private val _portInput = MutableStateFlow(tokenStore.getMcpPort().toString())
    val portInput: StateFlow<String> = _portInput.asStateFlow()

    init {
        refreshAttachmentState()
    }

    private fun refreshAttachmentState() {
        val current = container.browserMcpState.value
        container.refreshBrowserAttachmentState(current.browserAttached, current.currentUrl)
    }

    fun updatePortInput(value: String) {
        _portInput.value = value.filter { it.isDigit() }.take(5)
    }

    fun savePort(): Int {
        val port = _portInput.value.toIntOrNull()?.coerceIn(1024, 65535)
            ?: tokenStore.getMcpPort()
        tokenStore.setMcpPort(port)
        _portInput.value = port.toString()
        return port
    }

    fun startServer(context: Context) {
        val port = savePort()
        BrowserMcpService.start(context, port)
    }

    fun stopServer(context: Context) {
        BrowserMcpService.stop(context)
    }

    fun regenerateToken() {
        tokenStore.regenerateMcpToken()
        refreshAttachmentState()
    }

    fun attachWebView(webView: WebView) {
        container.browserController.configureAndAttach(webView)
        container.refreshBrowserAttachmentState(true, container.browserController.lastUrl)
    }

    fun detachWebView(webView: WebView) {
        container.browserController.detach(webView)
        container.refreshBrowserAttachmentState(false)
    }

    fun onPageFinished(url: String) {
        container.browserController.notifyPageFinished(url)
        container.refreshBrowserAttachmentState(true, url)
    }

    fun onLoadError(summary: String) {
        container.browserController.notifyHttpOrLoadError(summary)
    }
}

data class OpenCodeUiState(
    val mode: String = SecureTokenStore.MODE_REMOTE,
    val baseUrl: String = SecureTokenStore.DEFAULT_OPENCODE_URL,
    val portInput: String = SecureTokenStore.DEFAULT_OPENCODE_PORT.toString(),
    val authHeader: String = "",
    val timeoutInput: String = "90",
    val busy: Boolean = false,
    val statusMessage: String = "",
    val isError: Boolean = false,
    val sessions: List<OpenCodeSession> = emptyList(),
    val runtimeRunning: Boolean = false,
)

class OpenCodeViewModel(private val container: AppContainer) : ViewModel() {
    private val tokenStore = container.secureTokenStore

    private val _uiState = MutableStateFlow(
        OpenCodeUiState(
            mode = tokenStore.getOpenCodeMode(),
            baseUrl = tokenStore.getOpenCodeBaseUrl(),
            portInput = tokenStore.getOpenCodePort().toString(),
            authHeader = tokenStore.getOpenCodeAuthHeader(),
            timeoutInput = tokenStore.getOpenCodeTimeoutSeconds().toString(),
        )
    )
    val uiState: StateFlow<OpenCodeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            container.openCodeRuntimeManager.state.collect { runtime ->
                _uiState.update { current ->
                    current.copy(runtimeRunning = runtime.running)
                }
            }
        }
    }

    fun setMode(mode: String) {
        val normalized = if (mode == SecureTokenStore.MODE_ON_DEVICE) {
            SecureTokenStore.MODE_ON_DEVICE
        } else {
            SecureTokenStore.MODE_REMOTE
        }
        tokenStore.setOpenCodeMode(normalized)
        _uiState.update { it.copy(mode = normalized) }
    }

    fun updateBaseUrl(value: String) = _uiState.update { it.copy(baseUrl = value) }
    fun updatePortInput(value: String) = _uiState.update {
        it.copy(portInput = value.filter { ch -> ch.isDigit() }.take(5))
    }
    fun updateAuthHeader(value: String) = _uiState.update { it.copy(authHeader = value) }
    fun updateTimeoutInput(value: String) = _uiState.update {
        it.copy(timeoutInput = value.filter { ch -> ch.isDigit() }.take(4))
    }

    fun saveSettings() {
        val state = _uiState.value
        val url = state.baseUrl.trim().ifBlank { SecureTokenStore.DEFAULT_OPENCODE_URL }
        val port = state.portInput.toIntOrNull()?.coerceIn(1024, 65535)
            ?: SecureTokenStore.DEFAULT_OPENCODE_PORT
        val timeout = state.timeoutInput.toIntOrNull()?.coerceIn(0, 3600) ?: 90
        tokenStore.setOpenCodeMode(state.mode)
        tokenStore.setOpenCodeBaseUrl(url)
        tokenStore.setOpenCodePort(port)
        tokenStore.setOpenCodeAuthHeader(state.authHeader)
        tokenStore.setOpenCodeTimeoutSeconds(timeout)
        _uiState.update {
            it.copy(
                baseUrl = url,
                portInput = port.toString(),
                timeoutInput = timeout.toString(),
                statusMessage = "OpenCode settings saved.",
                isError = false,
            )
        }
    }

    fun testConnection() {
        saveSettings()
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, statusMessage = "Testing connection...", isError = false) }
            val result = if (_uiState.value.mode == SecureTokenStore.MODE_ON_DEVICE) {
                container.openCodeRuntimeBackend.checkHealth()
            } else {
                container.remoteOpenCodeBackend.checkHealth()
            }
            result.fold(
                onSuccess = { msg ->
                    _uiState.update { it.copy(busy = false, statusMessage = msg, isError = false) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            busy = false,
                            statusMessage = err.message ?: "Connection failed",
                            isError = true,
                        )
                    }
                },
            )
        }
    }

    fun refreshSessions() {
        saveSettings()
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, statusMessage = "Loading sessions...", isError = false) }
            val result = if (_uiState.value.mode == SecureTokenStore.MODE_ON_DEVICE) {
                container.openCodeRuntimeBackend.listSessions()
            } else {
                container.remoteOpenCodeBackend.listSessions()
            }
            result.fold(
                onSuccess = { sessions ->
                    _uiState.update {
                        it.copy(
                            busy = false,
                            sessions = sessions,
                            statusMessage = "Loaded ${sessions.size} session(s).",
                            isError = false,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            busy = false,
                            statusMessage = err.message ?: "Failed to load sessions",
                            isError = true,
                        )
                    }
                },
            )
        }
    }

    fun startOnDeviceRuntime(context: Context) {
        saveSettings()
        tokenStore.setOpenCodeMode(SecureTokenStore.MODE_ON_DEVICE)
        _uiState.update { it.copy(mode = SecureTokenStore.MODE_ON_DEVICE) }
        OpenCodeRuntimeService.start(context)
    }

    fun stopOnDeviceRuntime(context: Context) {
        OpenCodeRuntimeService.stop(context)
    }
}
