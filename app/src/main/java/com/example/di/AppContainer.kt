package com.example.di

import android.content.Context
import com.example.core.agent.AgentEngine
import com.example.core.database.AppDatabase
import com.example.core.mcp.BrowserMcpServer
import com.example.core.mcp.BrowserMcpState
import com.example.core.mcp.JsonRpcRouter
import com.example.core.mcp.WebViewBrowserController
import com.example.core.network.AiClientRouter
import com.example.core.network.AiProviderClient
import com.example.core.opencode.OpenCodeClient
import com.example.core.opencode.OpenCodeRuntimeBackend
import com.example.core.opencode.OpenCodeRuntimeManager
import com.example.core.opencode.RemoteOpenCodeBackend
import com.example.core.permissions.PermissionManager
import com.example.core.preferences.AppPreferences
import com.example.core.security.KeystoreCipher
import com.example.core.security.SecureTokenStore
import com.example.core.storage.WorkspaceStorage
import com.example.core.terminal.RestrictedTerminalRunner
import com.example.core.tools.ToolDispatcher
import com.example.core.tools.ToolRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Lightweight constructor-injection container shared across ViewModels and foreground services.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val preferences: AppPreferences = AppPreferences(appContext)
    val keystoreCipher: KeystoreCipher = KeystoreCipher()
    val secureTokenStore: SecureTokenStore = SecureTokenStore(appContext, keystoreCipher)
    val workspaceStorage: WorkspaceStorage = WorkspaceStorage(appContext)
    val permissionManager: PermissionManager = PermissionManager(database.permissionDao())
    val terminalRunner: RestrictedTerminalRunner = RestrictedTerminalRunner(workspaceStorage)
    val aiClient: AiProviderClient = AiClientRouter()
    val toolRegistry: ToolRegistry = ToolRegistry()
    val toolDispatcher: ToolDispatcher = ToolDispatcher(
        workspaceStorage = workspaceStorage,
        permissionManager = permissionManager,
        terminalRunner = terminalRunner,
        backupDao = database.backupDao(),
        agentDao = database.agentDao(),
    )
    val agentEngine: AgentEngine = AgentEngine(
        aiClient = aiClient,
        toolRegistry = toolRegistry,
        toolDispatcher = toolDispatcher,
        workspaceStorage = workspaceStorage,
        agentDao = database.agentDao(),
    )

    // Browser MCP Server infrastructure
    val browserController: WebViewBrowserController = WebViewBrowserController()
    private val _browserMcpState = MutableStateFlow(
        BrowserMcpState(
            running = false,
            port = secureTokenStore.getMcpPort(),
            tokenMasked = "",
        )
    )
    val browserMcpState: StateFlow<BrowserMcpState> = _browserMcpState.asStateFlow()

    val jsonRpcRouter: JsonRpcRouter = JsonRpcRouter(
        toolHandlerProvider = { browserController },
    )
    val browserMcpServer: BrowserMcpServer = BrowserMcpServer(
        router = jsonRpcRouter,
        tokenProvider = { secureTokenStore.getOrCreateMcpToken() },
        onStateChanged = { running, port, error ->
            _browserMcpState.update {
                it.copy(
                    running = running,
                    port = port,
                    tokenMasked = SecureTokenStore.maskToken(secureTokenStore.getOrCreateMcpToken()),
                    lastError = error,
                )
            }
        },
        onRequestHandled = {
            _browserMcpState.update { it.copy(requestCount = it.requestCount + 1) }
        },
    )

    fun refreshBrowserAttachmentState(attached: Boolean, currentUrl: String = "") {
        _browserMcpState.update {
            it.copy(
                browserAttached = attached,
                currentUrl = if (currentUrl.isNotBlank()) currentUrl else it.currentUrl,
                tokenMasked = SecureTokenStore.maskToken(secureTokenStore.getOrCreateMcpToken()),
            )
        }
    }

    // OpenCode integration infrastructure
    val openCodeClient: OpenCodeClient = OpenCodeClient()
    val openCodeRuntimeManager: OpenCodeRuntimeManager = OpenCodeRuntimeManager(appContext)
    val remoteOpenCodeBackend: RemoteOpenCodeBackend = RemoteOpenCodeBackend(secureTokenStore, openCodeClient)
    val openCodeRuntimeBackend: OpenCodeRuntimeBackend = OpenCodeRuntimeBackend(
        runtimeManager = openCodeRuntimeManager,
        tokenStore = secureTokenStore,
        client = openCodeClient,
    )
}
