package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.database.ApiProfileEntity
import com.example.core.network.ApiProviderType
import com.example.core.permissions.PermissionPolicy
import com.example.core.permissions.PermissionType
import com.example.core.preferences.AutonomyLevel
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.CodeTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalSyntaxColors
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.SettingsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsHubScreen(
    settingsViewModel: SettingsViewModel,
    onOpenBrowserMcp: () -> Unit,
    onOpenOpenCode: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeProfile by settingsViewModel.activeProfile.collectAsStateWithLifecycle()
    val runs by settingsViewModel.agentRuns.collectAsStateWithLifecycle()
    val prefs by settingsViewModel.preferences.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Settings & Control", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Manage API credentials, tool permissions, execution logs, and editor defaults.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            SettingsHubCard(
                icon = Icons.Outlined.Language,
                title = "Browser (MCP Server)",
                subtitle = "Localhost 127.0.0.1 MCP server controlling the in-app WebView",
                tag = "settings_hub_browser_mcp",
                onClick = onOpenBrowserMcp,
            )
        }
        item {
            SettingsHubCard(
                icon = Icons.Outlined.Hub,
                title = "OpenCode Integration",
                subtitle = "Remote OpenCode server, MCP presets & experimental on-device runtime",
                tag = "settings_hub_opencode",
                onClick = onOpenOpenCode,
            )
        }
        item {
            SettingsHubCard(
                icon = Icons.Outlined.Api,
                title = "API Settings",
                subtitle = activeProfile?.let { "${it.name} · ${it.modelName}" } ?: "No API configured — tap to add OpenAI or Gemini key",
                tag = "settings_hub_api",
                onClick = onOpenApiSettings,
            )
        }
        item {
            SettingsHubCard(
                icon = Icons.Outlined.Shield,
                title = "Tool Permissions & Audit Log",
                subtitle = "Control Read, Create, Modify, Delete, Shell & Network access",
                tag = "settings_hub_permissions",
                onClick = onOpenPermissions,
            )
        }
        item {
            SettingsHubCard(
                icon = Icons.Outlined.History,
                title = "Agent History",
                subtitle = "${runs.size} recorded run(s) · tool execution logs & search",
                tag = "settings_hub_history",
                onClick = onOpenHistory,
            )
        }
        item {
            SettingsHubCard(
                icon = Icons.Outlined.Palette,
                title = "App & Editor Settings",
                subtitle = "Theme: ${prefs.themeMode.name} · Code: ${prefs.codeTheme.name} · ${prefs.editorFontSizeSp}sp",
                tag = "settings_hub_app",
                onClick = onOpenAppSettings,
            )
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Security & Sandbox Notes", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        stringResource(R.string.sandbox_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsHubCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ApiSettingsScreen(
    settingsViewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val profiles by settingsViewModel.apiProfiles.collectAsStateWithLifecycle()
    val testResult by settingsViewModel.testResult.collectAsStateWithLifecycle()
    val isTesting by settingsViewModel.isTesting.collectAsStateWithLifecycle()
    val msg by settingsViewModel.message.collectAsStateWithLifecycle()
    val syntax = LocalSyntaxColors.current

    var editingProfile by remember { mutableStateOf<ApiProfileEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar(title = "API Settings", onBack = onBack) {
            Button(
                onClick = { editingProfile = null; settingsViewModel.clearTestResult(); showForm = true },
                modifier = Modifier.testTag("api_add_profile_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }
        if (!msg.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).clickable { settingsViewModel.clearMessage() },
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(msg.orEmpty(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (profiles.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    ) {
                        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                            Text("No API profiles yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Add an OpenAI-compatible endpoint (OpenAI, OpenRouter, Groq, Ollama) or Google Gemini API key. Keys are encrypted on-device with Android Keystore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            items(profiles, key = { it.id }) { profile ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            if (profile.isActive) 1.5.dp else 1.dp,
                            if (profile.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(16.dp),
                        )
                        .clickable { settingsViewModel.setActiveProfile(profile.id) },
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(profile.name, style = MaterialTheme.typography.titleMedium)
                            if (profile.isActive) StatusPill("ACTIVE", MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            "${profile.providerType} · ${profile.modelName}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            "Key: ${settingsViewModel.getDecryptedKeyPreview(profile)}  ·  ${profile.baseUrl}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (profile.lastTestStatus.isNotBlank()) {
                            Text(
                                "Last test: ${profile.lastTestStatus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (profile.lastTestStatus.startsWith("OK")) syntax.success else syntax.warning,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editingProfile = profile; settingsViewModel.clearTestResult(); showForm = true }) { Text("Edit") }
                            if (!profile.isActive) {
                                TextButton(onClick = { settingsViewModel.setActiveProfile(profile.id) }) { Text("Use") }
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { settingsViewModel.deleteProfile(profile.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete profile", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        ApiProfileDialog(
            existing = editingProfile,
            isTesting = isTesting,
            testResultText = testResult?.message,
            testSuccess = testResult?.success == true,
            onDismiss = { showForm = false },
            onTest = { provider, url, key, model, timeout, headers ->
                settingsViewModel.testConnection(
                    providerType = provider,
                    baseUrl = url,
                    plainApiKey = key,
                    existingEncryptedKey = editingProfile?.encryptedApiKey.orEmpty(),
                    modelName = model,
                    timeoutSeconds = timeout,
                    customHeadersJson = headers,
                    profileIdToUpdate = editingProfile?.id ?: -1L,
                )
            },
            onSave = { name, provider, url, key, model, temp, maxTok, timeout, headers, streaming ->
                settingsViewModel.saveApiProfile(
                    existingId = editingProfile?.id ?: 0L,
                    name = name,
                    providerType = provider,
                    baseUrl = url,
                    plainApiKey = key,
                    modelName = model,
                    temperature = temp,
                    maxTokens = maxTok,
                    timeoutSeconds = timeout,
                    customHeadersJson = headers,
                    streamingEnabled = streaming,
                    makeActive = true,
                )
                showForm = false
            },
        )
    }
}

@Composable
private fun ApiProfileDialog(
    existing: ApiProfileEntity?,
    isTesting: Boolean,
    testResultText: String?,
    testSuccess: Boolean,
    onDismiss: () -> Unit,
    onTest: (ApiProviderType, String, String, String, Int, String) -> Unit,
    onSave: (String, ApiProviderType, String, String, String, Float, Int, Int, String, Boolean) -> Unit,
) {
    val initProvider = existing?.let { runCatching { ApiProviderType.valueOf(it.providerType) }.getOrNull() } ?: ApiProviderType.OPENAI_COMPATIBLE
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var provider by remember { mutableStateOf(initProvider) }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: initProvider.defaultBaseUrl) }
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(existing?.modelName ?: initProvider.defaultModel) }
    var temperature by remember { mutableFloatStateOf(existing?.temperature ?: 0.2f) }
    var maxTokens by remember { mutableStateOf((existing?.maxTokens ?: 4096).toString()) }
    var timeout by remember { mutableStateOf((existing?.timeoutSeconds ?: 60).toString()) }
    var customHeaders by remember { mutableStateOf(existing?.customHeadersJson ?: "{}") }
    var streaming by remember { mutableStateOf(existing?.streamingEnabled ?: true) }
    val syntax = LocalSyntaxColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add API Profile" else "Edit API Profile") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Provider", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ApiProviderType.entries.forEach { p ->
                        FilterChip(
                            selected = provider == p,
                            onClick = {
                                provider = p
                                baseUrl = p.defaultBaseUrl
                                model = p.defaultModel
                            },
                            label = { Text(p.displayName.substringBefore(" "), maxLines = 1) },
                        )
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Profile name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Base URL (https://)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(if (existing != null) "New API key (leave blank to keep)" else "API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("api_key_input"),
                )
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Temperature: ${"%.2f".format(temperature)}", style = MaterialTheme.typography.labelMedium)
                Slider(value = temperature, onValueChange = { temperature = it }, valueRange = 0f..1.5f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = maxTokens, onValueChange = { maxTokens = it }, label = { Text("Max tokens") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = timeout, onValueChange = { timeout = it }, label = { Text("Timeout (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = customHeaders, onValueChange = { customHeaders = it }, label = { Text("Custom headers JSON") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Streaming responses", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = streaming, onCheckedChange = { streaming = it })
                }
                OutlinedButton(
                    onClick = {
                        onTest(provider, baseUrl, apiKey, model, timeout.toIntOrNull() ?: 30, customHeaders)
                    },
                    enabled = !isTesting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isTesting) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isTesting) "Testing..." else "Test Connection")
                }
                if (!testResultText.isNullOrBlank()) {
                    Text(
                        text = testResultText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (testSuccess) syntax.success else syntax.error,
                    )
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        provider,
                        baseUrl,
                        apiKey,
                        model,
                        temperature,
                        maxTokens.toIntOrNull() ?: 4096,
                        timeout.toIntOrNull() ?: 60,
                        customHeaders,
                        streaming,
                    )
                },
                modifier = Modifier.testTag("api_save_profile_button"),
            ) { Text("Save") }
        },
    )
}

@Composable
fun PermissionsScreen(
    settingsViewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val rules by settingsViewModel.permissionRules.collectAsStateWithLifecycle()
    val logs by settingsViewModel.auditLogs.collectAsStateWithLifecycle()
    val ruleMap = remember(rules) { rules.associateBy { it.permissionType } }
    var tabIndex by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar("Tool Permissions", onBack) {
            TextButton(onClick = { settingsViewModel.clearSessionApprovals() }) { Text("Reset Session") }
        }
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Policies") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Audit (${logs.size})") })
        }
        if (tabIndex == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(PermissionType.entries) { type ->
                    val currentPolicy = ruleMap[type.name]?.policy?.let { runCatching { PermissionPolicy.valueOf(it) }.getOrNull() }
                        ?: if (type == PermissionType.READ || type == PermissionType.NETWORK) PermissionPolicy.ALLOW else PermissionPolicy.ASK
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(type.title, style = MaterialTheme.typography.titleMedium)
                            Text(type.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PermissionPolicy.entries.forEach { policy ->
                                    FilterChip(
                                        selected = currentPolicy == policy,
                                        onClick = { settingsViewModel.setPermissionPolicy(type, policy) },
                                        label = { Text(policy.label) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    OutlinedButton(onClick = { settingsViewModel.clearAuditLogs() }) { Text("Clear Audit Log") }
                }
                items(logs, key = { it.id }) { log ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${log.permissionType} · ${log.operation}", style = MaterialTheme.typography.labelLarge)
                                StatusPill(
                                    text = log.decision,
                                    color = if (log.decision.contains("DENY") || log.decision == "DENIED") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(log.targetPath, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatTimestamp(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    settingsViewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val runs by settingsViewModel.agentRuns.collectAsStateWithLifecycle()
    val tools by settingsViewModel.toolLogs.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var tabIndex by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar("Agent History", onBack) {}
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search runs or tools...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        )
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Runs (${runs.size})") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Tools (${tools.size})") })
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (tabIndex == 0) {
                val filtered = runs.filter { query.isBlank() || it.goal.contains(query, true) || it.role.contains(query, true) }
                items(filtered, key = { it.id }) { run ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(run.role, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                StatusPill(run.status, if (run.status == "COMPLETED") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            }
                            Text(run.goal, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                            if (run.summary.isNotBlank()) {
                                Text(run.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                            }
                            Text(
                                "${run.iterations}/${run.maxIterations} steps · ${formatTimestamp(run.startedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                val filtered = tools.filter { query.isBlank() || it.toolName.contains(query, true) || it.resultSummary.contains(query, true) }
                items(filtered, key = { it.id }) { log ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.toolName, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelLarge)
                                Text("${log.status} · ${log.durationMs}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(log.resultSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppSettingsScreen(
    settingsViewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val prefs by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var promptDraft by remember(prefs.customSystemPrompt) { mutableStateOf(prefs.customSystemPrompt) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar("App & Editor Settings", onBack) {}
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { settingsViewModel.setThemeMode(mode) },
                            label = { Text(mode.name) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Code Editor Theme", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CodeTheme.entries.forEach { t ->
                        FilterChip(
                            selected = prefs.codeTheme == t,
                            onClick = { settingsViewModel.setCodeTheme(t) },
                            label = { Text(t.name) },
                        )
                    }
                }
            }
            item {
                Text("Editor Font Size: ${prefs.editorFontSizeSp}sp", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = prefs.editorFontSizeSp.toFloat(),
                    onValueChange = { settingsViewModel.setEditorFontSize(it.toInt()) },
                    valueRange = 10f..22f,
                )
                SettingSwitch("Show line numbers", prefs.showLineNumbers) { settingsViewModel.setShowLineNumbers(it) }
                SettingSwitch("Word wrap", prefs.wordWrap) { settingsViewModel.setWordWrap(it) }
                SettingSwitch("Auto indent", prefs.autoIndent) { settingsViewModel.setAutoIndent(it) }
            }
            item {
                Text("Agent Autonomy", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutonomyLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = prefs.autonomyLevel == lvl,
                            onClick = { settingsViewModel.setAutonomyLevel(lvl) },
                            label = { Text(lvl.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Max Agent Iterations: ${prefs.maxAgentIterations}", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = prefs.maxAgentIterations.toFloat(),
                    onValueChange = { settingsViewModel.setMaxAgentIterations(it.toInt()) },
                    valueRange = 3f..25f,
                )
                Text("Terminal Timeout: ${prefs.terminalTimeoutSeconds}s", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = prefs.terminalTimeoutSeconds.toFloat(),
                    onValueChange = { settingsViewModel.setTerminalTimeout(it.toInt()) },
                    valueRange = 5f..60f,
                )
            }
            item {
                Text("Custom System Prompt", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = promptDraft,
                    onValueChange = { promptDraft = it },
                    placeholder = { Text("e.g. Always prefer Jetpack Compose and explain trade-offs briefly.") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { settingsViewModel.setCustomSystemPrompt(promptDraft) }) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Prompt")
                }
            }
            item {
                Text("Data Management", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        copyToClipboard(context, "forgeagent_export", settingsViewModel.exportMetadataJson())
                    }) { Text("Copy Export JSON") }
                    OutlinedButton(onClick = { confirmClear = true }) { Text("Clear History") }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("Deletes chat sessions, agent runs, tool logs, and terminal history. Projects and API profiles remain intact.") },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = {
                    settingsViewModel.clearHistory()
                    confirmClear = false
                }) { Text("Clear") }
            },
        )
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            actions()
        }
    }
}

private fun formatTimestamp(ts: Long): String =
    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts))
