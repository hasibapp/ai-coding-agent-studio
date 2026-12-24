package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.security.SecureTokenStore
import com.example.ui.viewmodel.OpenCodeViewModel

@Composable
fun OpenCodeScreen(
    viewModel: OpenCodeViewModel,
    onBack: () -> Unit,
    onOpenBrowserMcp: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenTerminal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("OpenCode Integration", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (state.mode == SecureTokenStore.MODE_ON_DEVICE) {
                            "Experimental on-device runtime"
                        } else {
                            "Remote OpenCode server"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.mode == SecureTokenStore.MODE_REMOTE,
                        onClick = { viewModel.setMode(SecureTokenStore.MODE_REMOTE) },
                        label = { Text("Remote Server") },
                    )
                    FilterChip(
                        selected = state.mode == SecureTokenStore.MODE_ON_DEVICE,
                        onClick = { viewModel.setMode(SecureTokenStore.MODE_ON_DEVICE) },
                        label = { Text("On-device (Experimental)") },
                    )
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Connection Settings", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(
                            value = state.baseUrl,
                            onValueChange = viewModel::updateBaseUrl,
                            label = { Text("Server base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = state.portInput,
                                onValueChange = viewModel::updatePortInput,
                                label = { Text("Local port") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = state.timeoutInput,
                                onValueChange = viewModel::updateTimeoutInput,
                                label = { Text("Timeout (s)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = state.authHeader,
                            onValueChange = viewModel::updateAuthHeader,
                            label = { Text("Authorization header (optional)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { viewModel.saveSettings() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Save Settings")
                        }
                    }
                }
            }

            item {
                if (state.mode == SecureTokenStore.MODE_ON_DEVICE) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "The experimental on-device runtime starts a localhost placeholder server. " +
                                "A native OpenCode binary is not bundled in this build.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { viewModel.startOnDeviceRuntime(context) },
                                enabled = !state.runtimeRunning,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Start Runtime")
                            }
                            OutlinedButton(
                                onClick = { viewModel.stopOnDeviceRuntime(context) },
                                enabled = state.runtimeRunning,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Stop Runtime")
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { viewModel.testConnection() },
                            enabled = !state.busy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Test Connection")
                        }
                        OutlinedButton(
                            onClick = { viewModel.refreshSessions() },
                            enabled = !state.busy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Load Sessions")
                        }
                    }
                }
            }

            if (state.statusMessage.isNotBlank() || state.busy) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (state.busy) {
                                CircularProgressIndicator(modifier = Modifier.padding(4.dp))
                            }
                            Text(
                                text = state.statusMessage.ifBlank { "Working..." },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (state.sessions.isNotEmpty()) {
                item {
                    Text("Sessions", style = MaterialTheme.typography.titleSmall)
                }
                items(state.sessions, key = { it.id }) { session ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                session.title.ifBlank { session.id },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "ID: ${session.id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (session.directory.isNotBlank()) {
                                Text(
                                    session.directory,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Related Tools", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(onClick = onOpenBrowserMcp, modifier = Modifier.fillMaxWidth()) {
                            Text("Browser (MCP Server)")
                        }
                        OutlinedButton(onClick = onOpenApiSettings, modifier = Modifier.fillMaxWidth()) {
                            Text("API Settings")
                        }
                        OutlinedButton(onClick = onOpenPermissions, modifier = Modifier.fillMaxWidth()) {
                            Text("Permissions")
                        }
                        OutlinedButton(onClick = onOpenTerminal, modifier = Modifier.fillMaxWidth()) {
                            Text("Open Terminal")
                        }
                    }
                }
            }
        }
    }
}
