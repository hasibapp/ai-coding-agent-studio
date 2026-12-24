package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.AppContainer
import com.example.ui.components.PermissionApprovalDialog
import com.example.ui.screens.AgentWorkspaceScreen
import com.example.ui.screens.ApiSettingsScreen
import com.example.ui.screens.AppSettingsScreen
import com.example.ui.screens.BrowserMcpScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CodeEditorScreen
import com.example.ui.screens.FileManagerScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OpenCodeScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsHubScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.ForgeAgentTheme
import com.example.ui.viewmodel.AgentViewModel
import com.example.ui.viewmodel.BrowserMcpViewModel
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.OpenCodeViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.TerminalViewModel
import com.example.ui.viewmodel.WorkspaceViewModel

private enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    CHAT(R.string.nav_chat, Icons.Rounded.Forum, Icons.Outlined.Forum, "nav_chat"),
    AGENT(R.string.nav_agent, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_agent"),
    PROJECTS(R.string.nav_projects, Icons.Rounded.Folder, Icons.Outlined.Folder, "nav_projects"),
    TERMINAL(R.string.nav_terminal, Icons.Rounded.Terminal, Icons.Outlined.Terminal, "nav_terminal"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"),
}

private enum class SubRoute {
    NONE,
    FILE_MANAGER,
    CODE_EDITOR,
    BROWSER_MCP,
    OPENCODE,
    API_SETTINGS,
    PERMISSIONS,
    HISTORY,
    APP_SETTINGS,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ForgeAgentApp).container
        val factory = ForgeViewModelFactory(container)
        val workspaceVm = ViewModelProvider(this, factory)[WorkspaceViewModel::class.java]
        val chatVm = ViewModelProvider(this, factory)[ChatViewModel::class.java]
        val agentVm = ViewModelProvider(this, factory)[AgentViewModel::class.java]
        val terminalVm = ViewModelProvider(this, factory)[TerminalViewModel::class.java]
        val settingsVm = ViewModelProvider(this, factory)[SettingsViewModel::class.java]
        val browserMcpVm = ViewModelProvider(this, factory)[BrowserMcpViewModel::class.java]
        val openCodeVm = ViewModelProvider(this, factory)[OpenCodeViewModel::class.java]

        setContent {
            val prefs by settingsVm.preferences.collectAsStateWithLifecycle()
            ForgeAgentTheme(themeMode = prefs.themeMode, codeTheme = prefs.codeTheme) {
                ForgeAgentRoot(
                    container = container,
                    workspaceVm = workspaceVm,
                    chatVm = chatVm,
                    agentVm = agentVm,
                    terminalVm = terminalVm,
                    settingsVm = settingsVm,
                    browserMcpVm = browserMcpVm,
                    openCodeVm = openCodeVm,
                )
            }
        }
    }
}

@Composable
private fun ForgeAgentRoot(
    container: AppContainer,
    workspaceVm: WorkspaceViewModel,
    chatVm: ChatViewModel,
    agentVm: AgentViewModel,
    terminalVm: TerminalViewModel,
    settingsVm: SettingsViewModel,
    browserMcpVm: BrowserMcpViewModel,
    openCodeVm: OpenCodeViewModel,
) {
    val workspaceState by workspaceVm.uiState.collectAsStateWithLifecycle()
    val activeProfile by settingsVm.activeProfile.collectAsStateWithLifecycle()
    val prefs by settingsVm.preferences.collectAsStateWithLifecycle()
    val pendingPermission by container.permissionManager.pendingRequest.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.CHAT) }
    var subRoute by remember { mutableStateOf(SubRoute.NONE) }
    var prefillChatPrompt by remember { mutableStateOf<String?>(null) }

    val openApiSettings = {
        currentTab = MainTab.SETTINGS
        subRoute = SubRoute.API_SETTINGS
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail && subRoute == SubRoute.NONE) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    subRoute = SubRoute.NONE
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && subRoute == SubRoute.NONE) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    subRoute = SubRoute.NONE
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (subRoute) {
                        SubRoute.FILE_MANAGER -> FileManagerScreen(
                            workspaceViewModel = workspaceVm,
                            onBack = { subRoute = SubRoute.NONE },
                            onOpenEditor = { relPath ->
                                workspaceVm.openFile(relPath)
                                subRoute = SubRoute.CODE_EDITOR
                            },
                        )
                        SubRoute.CODE_EDITOR -> CodeEditorScreen(
                            workspaceViewModel = workspaceVm,
                            preferences = prefs,
                            onBack = { subRoute = SubRoute.FILE_MANAGER },
                            onSendAiAction = { prompt ->
                                prefillChatPrompt = prompt
                                currentTab = MainTab.CHAT
                                subRoute = SubRoute.NONE
                            },
                        )
                        SubRoute.BROWSER_MCP -> BrowserMcpScreen(
                            viewModel = browserMcpVm,
                            onBack = { subRoute = SubRoute.NONE },
                        )
                        SubRoute.OPENCODE -> OpenCodeScreen(
                            viewModel = openCodeVm,
                            onBack = { subRoute = SubRoute.NONE },
                            onOpenBrowserMcp = { subRoute = SubRoute.BROWSER_MCP },
                            onOpenApiSettings = { subRoute = SubRoute.API_SETTINGS },
                            onOpenPermissions = { subRoute = SubRoute.PERMISSIONS },
                            onOpenTerminal = {
                                currentTab = MainTab.TERMINAL
                                subRoute = SubRoute.NONE
                            },
                        )
                        SubRoute.API_SETTINGS -> ApiSettingsScreen(
                            settingsViewModel = settingsVm,
                            onBack = { subRoute = SubRoute.NONE },
                        )
                        SubRoute.PERMISSIONS -> PermissionsScreen(
                            settingsViewModel = settingsVm,
                            onBack = { subRoute = SubRoute.NONE },
                        )
                        SubRoute.HISTORY -> HistoryScreen(
                            settingsViewModel = settingsVm,
                            onBack = { subRoute = SubRoute.NONE },
                        )
                        SubRoute.APP_SETTINGS -> AppSettingsScreen(
                            settingsViewModel = settingsVm,
                            onBack = { subRoute = SubRoute.NONE },
                        )
                        SubRoute.NONE -> when (currentTab) {
                            MainTab.CHAT -> ChatScreen(
                                chatViewModel = chatVm,
                                activeProject = workspaceState.activeProject,
                                activeProfile = activeProfile,
                                onOpenApiSettings = openApiSettings,
                                prefillPrompt = prefillChatPrompt,
                                onPrefillConsumed = { prefillChatPrompt = null },
                            )
                            MainTab.AGENT -> AgentWorkspaceScreen(
                                agentViewModel = agentVm,
                                activeProject = workspaceState.activeProject,
                                activeProfile = activeProfile,
                                onOpenApiSettings = openApiSettings,
                                onOpenFiles = {
                                    currentTab = MainTab.PROJECTS
                                    subRoute = SubRoute.FILE_MANAGER
                                },
                            )
                            MainTab.PROJECTS -> ProjectsScreen(
                                workspaceViewModel = workspaceVm,
                                onOpenFileManager = { subRoute = SubRoute.FILE_MANAGER },
                            )
                            MainTab.TERMINAL -> TerminalScreen(
                                terminalViewModel = terminalVm,
                                activeProject = workspaceState.activeProject,
                            )
                            MainTab.SETTINGS -> SettingsHubScreen(
                                settingsViewModel = settingsVm,
                                onOpenBrowserMcp = { subRoute = SubRoute.BROWSER_MCP },
                                onOpenOpenCode = { subRoute = SubRoute.OPENCODE },
                                onOpenApiSettings = { subRoute = SubRoute.API_SETTINGS },
                                onOpenPermissions = { subRoute = SubRoute.PERMISSIONS },
                                onOpenHistory = { subRoute = SubRoute.HISTORY },
                                onOpenAppSettings = { subRoute = SubRoute.APP_SETTINGS },
                            )
                        }
                    }
                }
            }
        }
    }

    pendingPermission?.let { req ->
        PermissionApprovalDialog(
            request = req,
            onDecision = { decision -> container.permissionManager.resolveCurrent(decision) },
        )
    }
}

private class ForgeViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(WorkspaceViewModel::class.java) -> WorkspaceViewModel(container) as T
        modelClass.isAssignableFrom(ChatViewModel::class.java) -> ChatViewModel(container) as T
        modelClass.isAssignableFrom(AgentViewModel::class.java) -> AgentViewModel(container) as T
        modelClass.isAssignableFrom(TerminalViewModel::class.java) -> TerminalViewModel(container) as T
        modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(container) as T
        modelClass.isAssignableFrom(BrowserMcpViewModel::class.java) -> BrowserMcpViewModel(container) as T
        modelClass.isAssignableFrom(OpenCodeViewModel::class.java) -> OpenCodeViewModel(container) as T
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
