package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.database.AgentRunEntity
import com.example.core.database.ApiProfileEntity
import com.example.core.database.AuditLogEntity
import com.example.core.database.PermissionRuleEntity
import com.example.core.database.ToolLogEntity
import com.example.core.network.ApiProviderType
import com.example.core.network.ConnectionTestResult
import com.example.core.network.ResolvedApiConfig
import com.example.core.network.parseCustomHeaders
import com.example.core.permissions.PermissionPolicy
import com.example.core.permissions.PermissionType
import com.example.core.preferences.AutonomyLevel
import com.example.core.preferences.UserPreferences
import com.example.core.security.PromptGuard
import com.example.data.toResolvedConfig
import com.example.di.AppContainer
import com.example.ui.theme.CodeTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val apiDao = container.database.apiProfileDao()
    private val permissionDao = container.database.permissionDao()
    private val agentDao = container.database.agentDao()
    private val chatDao = container.database.chatDao()
    private val cipher = container.keystoreCipher

    val preferences: StateFlow<UserPreferences> = container.preferences.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val apiProfiles: StateFlow<List<ApiProfileEntity>> = apiDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProfile: StateFlow<ApiProfileEntity?> = apiDao.observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val permissionRules: StateFlow<List<PermissionRuleEntity>> = permissionDao.observeRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = permissionDao.observeAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val agentRuns: StateFlow<List<AgentRunEntity>> = agentDao.observeRuns()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val toolLogs: StateFlow<List<ToolLogEntity>> = agentDao.observeRecentToolLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _testResult = MutableStateFlow<ConnectionTestResult?>(null)
    val testResult: StateFlow<ConnectionTestResult?> = _testResult.asStateFlow()

    private val _isTesting = MutableStateFlow(false)
    val isTesting: StateFlow<Boolean> = _isTesting.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch { container.permissionManager.ensureDefaults() }
    }

    fun saveApiProfile(
        existingId: Long,
        name: String,
        providerType: ApiProviderType,
        baseUrl: String,
        plainApiKey: String,
        modelName: String,
        temperature: Float,
        maxTokens: Int,
        timeoutSeconds: Int,
        customHeadersJson: String,
        streamingEnabled: Boolean,
        makeActive: Boolean,
    ) {
        if (!PromptGuard.isSafeBaseUrl(baseUrl)) {
            _message.value = "Base URL must begin with https:// (or http://localhost)."
            return
        }
        viewModelScope.launch {
            val previous = if (existingId > 0) apiDao.getById(existingId) else null
            val encrypted = if (plainApiKey.isNotBlank()) {
                cipher.encrypt(plainApiKey.trim())
            } else previous?.encryptedApiKey.orEmpty()

            val entity = ApiProfileEntity(
                id = existingId,
                name = name.trim().ifBlank { "${providerType.displayName} Profile" },
                providerType = providerType.name,
                baseUrl = baseUrl.trim(),
                encryptedApiKey = encrypted,
                modelName = modelName.trim().ifBlank { providerType.defaultModel },
                temperature = temperature.coerceIn(0f, 2f),
                maxTokens = maxTokens.coerceIn(128, 32768),
                timeoutSeconds = timeoutSeconds.coerceIn(10, 180),
                customHeadersJson = customHeadersJson.trim().ifBlank { "{}" },
                streamingEnabled = streamingEnabled,
                isActive = makeActive || apiProfiles.value.isEmpty() || previous?.isActive == true,
                updatedAt = System.currentTimeMillis(),
            )
            val id = apiDao.insert(entity)
            if (entity.isActive) {
                apiDao.setActive(id)
            }
            _message.value = "Saved API profile securely (Keystore encrypted)."
        }
    }

    fun setActiveProfile(id: Long) {
        viewModelScope.launch {
            apiDao.setActive(id)
            _message.value = "Active API profile switched."
        }
    }

    fun deleteProfile(id: Long) {
        viewModelScope.launch {
            apiDao.deleteById(id)
            _message.value = "API profile removed."
        }
    }

    fun testConnection(
        providerType: ApiProviderType,
        baseUrl: String,
        plainApiKey: String,
        existingEncryptedKey: String,
        modelName: String,
        timeoutSeconds: Int,
        customHeadersJson: String,
        profileIdToUpdate: Long = -1L,
    ) {
        viewModelScope.launch {
            _isTesting.value = true
            _testResult.value = null
            val keyToUse = if (plainApiKey.isNotBlank()) plainApiKey.trim() else cipher.decrypt(existingEncryptedKey)
            val result = container.aiClient.testConnection(
                ResolvedApiConfig(
                    profileId = profileIdToUpdate,
                    name = "Test",
                    providerType = providerType,
                    baseUrl = baseUrl.trim(),
                    apiKey = keyToUse,
                    modelName = modelName.trim(),
                    temperature = 0.2f,
                    maxTokens = 256,
                    timeoutSeconds = timeoutSeconds,
                    customHeaders = parseCustomHeaders(customHeadersJson),
                    streamingEnabled = false,
                )
            )
            _testResult.value = result
            if (profileIdToUpdate > 0) {
                apiDao.getById(profileIdToUpdate)?.let {
                    apiDao.update(
                        it.copy(
                            lastTestStatus = if (result.success) "OK · ${result.latencyMs}ms" else result.message.take(100),
                            lastTestedAt = System.currentTimeMillis(),
                        )
                    )
                }
            }
            _isTesting.value = false
        }
    }

    fun clearTestResult() {
        _testResult.value = null
    }

    fun setPermissionPolicy(type: PermissionType, policy: PermissionPolicy) {
        viewModelScope.launch { container.permissionManager.setPolicy(type, policy) }
    }

    fun clearSessionApprovals() {
        container.permissionManager.clearSessionApprovals()
        _message.value = "Cleared temporary session approvals."
    }

    fun clearAuditLogs() {
        viewModelScope.launch {
            container.permissionManager.clearAuditLogs()
            _message.value = "Audit log cleared."
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            chatDao.clearAllSessions()
            agentDao.clearRuns()
            agentDao.clearToolLogs()
            container.database.terminalDao().clear()
            _message.value = "Chat, agent, and terminal history cleared."
        }
    }

    fun exportMetadataJson(): String {
        val obj = JSONObject()
        obj.put("app", "ForgeAgent")
        obj.put("exportedAt", System.currentTimeMillis())
        obj.put("agentRuns", JSONArray().apply {
            agentRuns.value.forEach {
                put(JSONObject().put("goal", it.goal).put("role", it.role).put("status", it.status).put("iterations", it.iterations))
            }
        })
        obj.put("toolLogs", JSONArray().apply {
            toolLogs.value.take(100).forEach {
                put(JSONObject().put("tool", it.toolName).put("status", it.status).put("durationMs", it.durationMs))
            }
        })
        // Explicitly omit encrypted or plain API keys from exports
        return obj.toString(2)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { container.preferences.setThemeMode(mode) }
    fun setCodeTheme(theme: CodeTheme) = viewModelScope.launch { container.preferences.setCodeTheme(theme) }
    fun setEditorFontSize(sizeSp: Int) = viewModelScope.launch { container.preferences.setEditorFontSize(sizeSp) }
    fun setAutoIndent(enabled: Boolean) = viewModelScope.launch { container.preferences.setAutoIndent(enabled) }
    fun setWordWrap(enabled: Boolean) = viewModelScope.launch { container.preferences.setWordWrap(enabled) }
    fun setShowLineNumbers(enabled: Boolean) = viewModelScope.launch { container.preferences.setShowLineNumbers(enabled) }
    fun setMaxAgentIterations(value: Int) = viewModelScope.launch { container.preferences.setMaxAgentIterations(value) }
    fun setTerminalTimeout(seconds: Int) = viewModelScope.launch { container.preferences.setTerminalTimeout(seconds) }
    fun setAutonomyLevel(level: AutonomyLevel) = viewModelScope.launch { container.preferences.setAutonomyLevel(level) }
    fun setCustomSystemPrompt(prompt: String) = viewModelScope.launch { container.preferences.setCustomSystemPrompt(prompt) }
    fun setRemoteRunnerUrl(url: String) = viewModelScope.launch { container.preferences.setRemoteRunnerUrl(url) }
    fun clearMessage() { _message.value = null }

    fun getDecryptedKeyPreview(profile: ApiProfileEntity): String {
        val raw = cipher.decrypt(profile.encryptedApiKey)
        return when {
            raw.isEmpty() -> "Not set"
            raw.length <= 8 -> "••••••"
            else -> "${raw.take(4)}••••${raw.takeLast(4)}"
        }
    }
}
