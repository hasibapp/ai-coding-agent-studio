package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.database.ProjectEntity
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalSyntaxColors
import com.example.ui.viewmodel.TerminalViewModel

@Composable
fun TerminalScreen(
    terminalViewModel: TerminalViewModel,
    activeProject: ProjectEntity?,
    modifier: Modifier = Modifier,
) {
    val lines by terminalViewModel.lines.collectAsStateWithLifecycle()
    val isRunning by terminalViewModel.isRunning.collectAsStateWithLifecycle()
    val syntax = LocalSyntaxColors.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var commandInput by remember { mutableStateOf("") }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(syntax.editorBg)
            .imePadding(),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sandbox Terminal", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "/workspace/${activeProject?.name ?: "none"} · Allowlisted runner",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = {
                    val text = lines.joinToString("\n\n") { "$ ${it.command}\n${it.output}" }
                    copyToClipboard(context, "terminal", text)
                }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.cd_copy))
                }
                IconButton(onClick = { terminalViewModel.clearScreen() }) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = stringResource(R.string.cd_clear_terminal))
                }
            }
        }

        // Quick safe commands
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(syntax.gutterBg)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val quick = listOf("help", "pwd", "ls", "tree", "find kt", "grep Calculator", "date")
            items(quick) { cmd ->
                AssistChip(
                    onClick = { terminalViewModel.runCommand(activeProject, cmd) },
                    label = { Text(cmd, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp) },
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(lines, key = { it.id }) { line ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(syntax.gutterBg, RoundedCornerShape(10.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "$ ${line.command}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "exit ${line.exitCode} · ${line.durationMs}ms",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = if (line.blocked) syntax.warning else if (line.exitCode == 0) syntax.success else syntax.error,
                        )
                    }
                    Text(
                        text = line.output,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = if (line.blocked) syntax.warning else syntax.plain,
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    )
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    placeholder = { Text("Enter allowlisted command (e.g. tree, ls, cat)...") },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("terminal_command_input"),
                )
                Spacer(Modifier.width(8.dp))
                if (isRunning) {
                    FilledIconButton(onClick = { terminalViewModel.cancelRunning() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Cancel command")
                    }
                } else {
                    FilledIconButton(
                        onClick = {
                            terminalViewModel.runCommand(activeProject, commandInput)
                            commandInput = ""
                        },
                        enabled = commandInput.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("terminal_run_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = stringResource(R.string.cd_run_command))
                    }
                }
            }
        }
    }
}
