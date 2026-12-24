package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Difference
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.TextDiff
import com.example.core.preferences.UserPreferences
import com.example.ui.components.DiffViewer
import com.example.ui.components.SyntaxVisualTransformation
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalSyntaxColors
import com.example.ui.viewmodel.WorkspaceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeEditorScreen(
    workspaceViewModel: WorkspaceViewModel,
    preferences: UserPreferences,
    onBack: () -> Unit,
    onSendAiAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val state by workspaceViewModel.uiState.collectAsStateWithLifecycle()
    val syntax = LocalSyntaxColors.current
    val context = LocalContext.current
    val activeTab = state.activeTab

    var showFindDialog by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var showDiffSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(syntax.editorBg),
    ) {
        // Editor Top Bar
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeTab?.fileName ?: "Code Editor",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = activeTab?.let {
                                "${it.language.uppercase()} · ${it.encoding}${if (it.isDirty) " · Unsaved" else ""}"
                            } ?: "No file open",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeTab?.isDirty == true) syntax.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { workspaceViewModel.undo() }, enabled = activeTab?.undoStack?.isNotEmpty() == true) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.cd_undo), modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { workspaceViewModel.redo() }, enabled = activeTab?.redoStack?.isNotEmpty() == true) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = stringResource(R.string.cd_redo), modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { showDiffSheet = true }, enabled = activeTab != null) {
                        Icon(Icons.Outlined.Difference, contentDescription = stringResource(R.string.cd_diff), modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { workspaceViewModel.saveActiveTab() },
                        enabled = activeTab != null,
                        modifier = Modifier.testTag("editor_save_button"),
                    ) {
                        Icon(
                            Icons.Outlined.Save,
                            contentDescription = stringResource(R.string.cd_save),
                            tint = if (activeTab?.isDirty == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Multi-file Tabs
                if (state.openTabs.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(state.openTabs) { index, tab ->
                            val selected = index == state.activeTabIndex
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable { workspaceViewModel.selectTab(index) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (tab.isDirty) "● ${tab.fileName}" else tab.fileName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    IconButton(onClick = { workspaceViewModel.closeTab(index) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close tab", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Toolbar Actions & AI Dev Tools
        if (activeTab != null) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(syntax.gutterBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    AssistChip(
                        onClick = { workspaceViewModel.formatActiveTab() },
                        label = { Text("Format") },
                        leadingIcon = { Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
                item {
                    AssistChip(
                        onClick = { showFindDialog = true },
                        label = { Text("Find/Replace") },
                        leadingIcon = { Icon(Icons.Outlined.FindReplace, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
                item {
                    AssistChip(
                        onClick = { copyToClipboard(context, activeTab.fileName, activeTab.content) },
                        label = { Text("Copy") },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
                val aiActions = listOf(
                    "Explain" to "Explain this file (${activeTab.relativePath}) clearly:",
                    "Review" to "Review this code (${activeTab.relativePath}) for bugs, edge cases, and security issues:",
                    "Refactor" to "Refactor this code (${activeTab.relativePath}) for clarity and clean architecture:",
                    "Debug" to "Identify any bugs or potential crashes in ${activeTab.relativePath} and propose fixes:",
                    "Unit Tests" to "Generate comprehensive JUnit unit tests for ${activeTab.relativePath}:",
                    "Docs" to "Generate KDoc documentation comments for ${activeTab.relativePath}:",
                    "Optimize" to "Optimize performance and memory usage in ${activeTab.relativePath}:",
                )
                itemsIndexed(aiActions) { _, (label, prefix) ->
                    AssistChip(
                        onClick = {
                            onSendAiAction("$prefix\n\n```${activeTab.language}\n${activeTab.content.take(8000)}\n```")
                        },
                        label = { Text("AI: $label") },
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Editor Body with Line Numbers & Syntax Highlighting
            val linesCount = remember(activeTab.content) { activeTab.content.count { it == '\n' } + 1 }
            val fontSize = preferences.editorFontSizeSp.sp
            val lineHeight = (preferences.editorFontSizeSp * 1.48f).sp
            val verticalScroll = rememberScrollState()
            val horizontalScroll = rememberScrollState()
            val visualTransformation = remember(activeTab.language, syntax) {
                SyntaxVisualTransformation(activeTab.language, syntax)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(verticalScroll),
            ) {
                if (preferences.showLineNumbers) {
                    Column(
                        modifier = Modifier
                            .background(syntax.gutterBg)
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        for (i in 1..linesCount) {
                            Text(
                                text = i.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = fontSize,
                                lineHeight = lineHeight,
                                color = syntax.lineNumber,
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (!preferences.wordWrap) Modifier.horizontalScroll(horizontalScroll) else Modifier)
                        .padding(12.dp),
                ) {
                    BasicTextField(
                        value = activeTab.content,
                        onValueChange = { workspaceViewModel.updateActiveTabContent(it) },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            color = syntax.plain,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        visualTransformation = visualTransformation,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("code_editor_textfield"),
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Select a file from File Manager to edit.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showFindDialog) {
        AlertDialog(
            onDismissRequest = { showFindDialog = false },
            title = { Text("Find & Replace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = findQuery, onValueChange = { findQuery = it }, label = { Text("Find") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = replaceQuery, onValueChange = { replaceQuery = it }, label = { Text("Replace with") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { showFindDialog = false }) { Text("Close") } },
            confirmButton = {
                Button(onClick = {
                    workspaceViewModel.replaceInActiveTab(findQuery, replaceQuery)
                    showFindDialog = false
                }, enabled = findQuery.isNotEmpty()) { Text("Replace All") }
            },
        )
    }

    if (showDiffSheet && activeTab != null) {
        val diff = remember(activeTab.originalContent, activeTab.content) {
            TextDiff.compute(activeTab.originalContent, activeTab.content)
        }
        ModalBottomSheet(
            onDismissRequest = { showDiffSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Diff & Local Backups", style = MaterialTheme.typography.headlineSmall)
                Text("Unsaved Changes", style = MaterialTheme.typography.titleSmall)
                DiffViewer(diff = diff)
                if (diff.hasChanges) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            workspaceViewModel.updateActiveTabContent(activeTab.originalContent)
                            showDiffSheet = false
                        }) { Text("Revert") }
                        Button(onClick = {
                            workspaceViewModel.saveActiveTab()
                            showDiffSheet = false
                        }) { Text("Accept & Save") }
                    }
                }
                if (state.backupsForActiveFile.isNotEmpty()) {
                    Text("Previous Versions", style = MaterialTheme.typography.titleSmall)
                    state.backupsForActiveFile.forEach { backup ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(backup.reason, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        java.text.SimpleDateFormat("MMM d, HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(backup.createdAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedButton(onClick = {
                                    workspaceViewModel.restoreBackup(backup)
                                    showDiffSheet = false
                                }) { Text("Restore") }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
