package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.agent.AgentRole
import com.example.core.agent.AgentStepItem
import com.example.core.agent.StepStatus
import com.example.core.database.ApiProfileEntity
import com.example.core.database.ProjectEntity
import com.example.ui.components.MarkdownTextView
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalSyntaxColors
import com.example.ui.viewmodel.AgentViewModel

@Composable
fun AgentWorkspaceScreen(
    agentViewModel: AgentViewModel,
    activeProject: ProjectEntity?,
    activeProfile: ApiProfileEntity?,
    onOpenApiSettings: () -> Unit,
    onOpenFiles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by agentViewModel.liveState.collectAsStateWithLifecycle()
    val selectedRole by agentViewModel.selectedRole.collectAsStateWithLifecycle()
    val syntax = LocalSyntaxColors.current
    var goalInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(146.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_workspace_hero),
                    contentDescription = stringResource(R.string.cd_workspace_hero),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.52f),
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            text = if (state.isRunning) state.statusLabel.take(26) else "AGENT READY",
                            color = if (state.isRunning) MaterialTheme.colorScheme.primary else syntax.success,
                        )
                        StatusPill(
                            text = activeProject?.name ?: "No project",
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.clickable(onClick = onOpenFiles),
                        )
                    }
                    Column {
                        Text(
                            text = "Autonomous Agent",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Multi-step tool-calling loop with real file I/O, backups & approvals.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Specialist Agent Roles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Specialist Agent", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AgentRole.entries) { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { agentViewModel.selectRole(role) },
                            label = { Text(role.label) },
                            modifier = Modifier.testTag("agent_role_${role.name.lowercase()}"),
                        )
                    }
                }
                Text(
                    text = selectedRole.shortDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Task Composer
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { goalInput = it },
                        label = { Text("Describe the development task") },
                        placeholder = { Text("e.g. Inspect src/, add unit tests, and verify syntax") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("agent_goal_input"),
                    )

                    if (activeProfile == null) {
                        TextButton(
                            onClick = onOpenApiSettings,
                            modifier = Modifier.testTag("agent_setup_api_button"),
                        ) {
                            Text("Configure API Key in Settings first →")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!state.isRunning) {
                            Button(
                                onClick = { agentViewModel.startTask(goalInput, activeProject) },
                                enabled = goalInput.isNotBlank() && activeProject != null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("agent_run_button"),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Run ${selectedRole.label}")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { if (state.isPaused) agentViewModel.resume() else agentViewModel.pause() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("agent_pause_resume_button"),
                            ) {
                                Icon(
                                    if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.isPaused) "Resume" else "Pause")
                            }
                            Button(
                                onClick = { agentViewModel.cancel() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("agent_cancel_button"),
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Stop")
                            }
                        }
                    }

                    if (state.isRunning) {
                        LinearProgressIndicator(
                            progress = { (state.iteration.toFloat() / state.maxIterations.coerceAtLeast(1)).coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Iteration ${state.iteration}/${state.maxIterations} · ${state.statusLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Live Step Log
        if (state.steps.isNotEmpty()) {
            item {
                Text("Execution Trace", style = MaterialTheme.typography.titleMedium)
            }
            items(state.steps, key = { it.id }) { step ->
                AgentStepRow(step = step)
            }
        }

        // Error card
        if (!state.errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }

        // Final Report
        if (state.finalReport.isNotBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Completion Report", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            if (state.usage.totalTokens > 0) {
                                Text(
                                    "${state.usage.totalTokens} tokens",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        MarkdownTextView(markdown = state.finalReport)
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentStepRow(step: AgentStepItem) {
    val syntax = LocalSyntaxColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (step.status) {
                StepStatus.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                StepStatus.DONE -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Done", tint = syntax.success, modifier = Modifier.size(18.dp))
                StepStatus.ERROR -> Icon(Icons.Rounded.ErrorOutline, contentDescription = "Error", tint = syntax.error, modifier = Modifier.size(18.dp))
                StepStatus.DENIED -> Icon(Icons.Rounded.Block, contentDescription = "Denied", tint = syntax.warning, modifier = Modifier.size(18.dp))
                StepStatus.PENDING -> Icon(Icons.Rounded.AutoAwesome, contentDescription = "Pending", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = step.title,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (step.durationMs > 0) {
                        Text(
                            text = "${step.durationMs}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = step.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                )
            }
        }
    }
}
