package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.FileNode
import com.example.core.common.formatBytes
import com.example.core.database.ProjectEntity
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.WorkspaceViewModel

@Composable
fun ProjectsScreen(
    workspaceViewModel: WorkspaceViewModel,
    onOpenFileManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val projects by workspaceViewModel.projects.collectAsStateWithLifecycle()
    val state by workspaceViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var filterQuery by remember { mutableStateOf("") }

    val importZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) workspaceViewModel.importZip(context, uri)
    }
    val exportZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) workspaceViewModel.exportActiveProjectZip(context, uri)
    }

    val filtered = remember(projects, filterQuery) {
        if (filterQuery.isBlank()) projects else projects.filter {
            it.name.contains(filterQuery, ignoreCase = true) || it.description.contains(filterQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Projects", style = MaterialTheme.typography.headlineMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                            modifier = Modifier.testTag("projects_import_zip"),
                        ) {
                            Icon(Icons.Rounded.Unarchive, contentDescription = stringResource(R.string.cd_import_zip))
                        }
                        IconButton(
                            onClick = {
                                val name = state.activeProject?.name?.replace(" ", "_") ?: "project"
                                exportZipLauncher.launch("$name.zip")
                            },
                            enabled = state.activeProject != null,
                            modifier = Modifier.testTag("projects_export_zip"),
                        ) {
                            Icon(Icons.Rounded.Archive, contentDescription = stringResource(R.string.cd_export_zip))
                        }
                        Button(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("projects_create_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    }
                }
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text("Search projects...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (!state.statusMessage.isNullOrBlank() || !state.errorMessage.isNullOrBlank()) {
            val isErr = !state.errorMessage.isNullOrBlank()
            Surface(
                color = if (isErr) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { workspaceViewModel.clearBanner() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    text = state.errorMessage ?: state.statusMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isErr) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(filtered, key = { it.id }) { project ->
                val isActive = project.id == state.activeProject?.id
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clickable {
                            workspaceViewModel.selectProject(project)
                            onOpenFileManager()
                        }
                        .testTag("project_card_${project.id}"),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = project.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isActive) {
                                StatusPill(text = "ACTIVE", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (project.description.isNotBlank()) {
                            Text(
                                text = project.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                        if (project.instructions.isNotBlank()) {
                            Text(
                                text = "Instructions: ${project.instructions}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = {
                                    workspaceViewModel.selectProject(project)
                                    onOpenFileManager()
                                },
                            ) {
                                Text("Browse Files")
                            }
                            Row {
                                IconButton(onClick = { editingProject = project }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit project details", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { workspaceViewModel.deleteProject(project) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete project", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ProjectFormDialog(
            title = "New Project",
            initialName = "",
            initialDescription = "",
            initialInstructions = "",
            initialMemory = "",
            showMemory = false,
            onDismiss = { showCreateDialog = false },
            onSave = { name, desc, instr, _ ->
                workspaceViewModel.createProject(name, desc, instr)
                showCreateDialog = false
            },
        )
    }

    if (editingProject != null) {
        val target = editingProject!!
        ProjectFormDialog(
            title = "Project Settings & Memory",
            initialName = target.name,
            initialDescription = target.description,
            initialInstructions = target.instructions,
            initialMemory = target.memoryNotes,
            showMemory = true,
            onDismiss = { editingProject = null },
            onSave = { name, desc, instr, mem ->
                workspaceViewModel.updateProjectMeta(target, name, desc, instr, mem)
                editingProject = null
            },
        )
    }
}

@Composable
private fun ProjectFormDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    initialInstructions: String,
    initialMemory: String,
    showMemory: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var desc by remember { mutableStateOf(initialDescription) }
    var instr by remember { mutableStateOf(initialInstructions) }
    var memory by remember { mutableStateOf(initialMemory) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Project name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = instr, onValueChange = { instr = it }, label = { Text("AI Project Instructions") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                if (showMemory) {
                    OutlinedTextField(value = memory, onValueChange = { memory = it }, label = { Text("Project Memory Notes") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(onClick = { onSave(name, desc, instr, memory) }, enabled = name.isNotBlank()) { Text("Save") }
        },
    )
}

@Composable
fun FileManagerScreen(
    workspaceViewModel: WorkspaceViewModel,
    onBack: () -> Unit,
    onOpenEditor: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val state by workspaceViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showNewFile by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var newNameInput by remember { mutableStateOf("") }
    var renamingNode by remember { mutableStateOf<FileNode?>(null) }
    var deletingNode by remember { mutableStateOf<FileNode?>(null) }

    val importFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) workspaceViewModel.importSingleFile(context, uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { if (state.currentDir.isNotBlank()) workspaceViewModel.navigateUpDir() else onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.activeProject?.name ?: "File Manager",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "/${state.currentDir}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { importFileLauncher.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = "Import file")
                    }
                    IconButton(onClick = { newNameInput = ""; showNewFolder = true }) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New folder")
                    }
                    IconButton(onClick = { newNameInput = ""; showNewFile = true }) {
                        Icon(Icons.Outlined.NoteAdd, contentDescription = "New file")
                    }
                }
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { workspaceViewModel.searchFiles(it) },
                    placeholder = { Text("Search code & text across project...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.searchQuery.isNotBlank()) {
                item {
                    Text(
                        "${state.searchMatches.size} match(es)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(state.searchMatches) { match ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEditor(match.relativePath) },
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${match.relativePath}:${match.lineNumber}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                match.linePreview,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                            )
                        }
                    }
                }
            } else if (state.files.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text("Empty directory", style = MaterialTheme.typography.titleMedium)
                        Text("Create a file, folder, or import via Storage Access Framework.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(state.files, key = { it.relativePath }) { node ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .clickable {
                                if (node.isDirectory) {
                                    workspaceViewModel.refreshFiles(node.relativePath)
                                } else {
                                    onOpenEditor(node.relativePath)
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (node.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Description,
                                contentDescription = null,
                                tint = if (node.isDirectory) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(node.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = if (node.isDirectory) "Folder" else "${formatBytes(node.sizeBytes)} · ${node.extension.uppercase().ifBlank { "TXT" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { renamingNode = node; newNameInput = node.name }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deletingNode = node }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFile) {
        AlertDialog(
            onDismissRequest = { showNewFile = false },
            title = { Text("Create File") },
            text = {
                OutlinedTextField(
                    value = newNameInput,
                    onValueChange = { newNameInput = it },
                    label = { Text("Filename (e.g. Utils.kt)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            dismissButton = { TextButton(onClick = { showNewFile = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        workspaceViewModel.createFile(newNameInput.trim())
                        showNewFile = false
                    },
                    enabled = newNameInput.isNotBlank(),
                ) { Text("Create") }
            },
        )
    }

    if (showNewFolder) {
        AlertDialog(
            onDismissRequest = { showNewFolder = false },
            title = { Text("Create Folder") },
            text = {
                OutlinedTextField(
                    value = newNameInput,
                    onValueChange = { newNameInput = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            dismissButton = { TextButton(onClick = { showNewFolder = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        workspaceViewModel.createFolder(newNameInput.trim())
                        showNewFolder = false
                    },
                    enabled = newNameInput.isNotBlank(),
                ) { Text("Create") }
            },
        )
    }

    if (renamingNode != null) {
        val target = renamingNode!!
        AlertDialog(
            onDismissRequest = { renamingNode = null },
            title = { Text("Rename ${target.name}") },
            text = {
                OutlinedTextField(value = newNameInput, onValueChange = { newNameInput = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            dismissButton = { TextButton(onClick = { renamingNode = null }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = {
                    workspaceViewModel.renameNode(target.relativePath, newNameInput)
                    renamingNode = null
                }, enabled = newNameInput.isNotBlank()) { Text("Rename") }
            },
        )
    }

    if (deletingNode != null) {
        val target = deletingNode!!
        AlertDialog(
            onDismissRequest = { deletingNode = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("A local backup snapshot will be saved for text files before deleting '${target.relativePath}'.") },
            dismissButton = { TextButton(onClick = { deletingNode = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        workspaceViewModel.deleteNode(target.relativePath)
                        deletingNode = null
                    },
                ) { Text("Delete") }
            },
        )
    }
}
