package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.FileNode
import com.example.core.common.SyntaxHighlighter
import com.example.core.database.FileBackupEntity
import com.example.core.database.ProjectEntity
import com.example.core.storage.SearchMatch
import com.example.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorTab(
    val relativePath: String,
    val content: String,
    val originalContent: String,
    val encoding: String = "UTF-8",
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList(),
) {
    val fileName: String get() = relativePath.substringAfterLast('/')
    val language: String get() = SyntaxHighlighter.detectLanguage(fileName)
    val isDirty: Boolean get() = content != originalContent
}

data class WorkspaceUiState(
    val activeProject: ProjectEntity? = null,
    val currentDir: String = "",
    val files: List<FileNode> = emptyList(),
    val searchQuery: String = "",
    val searchMatches: List<SearchMatch> = emptyList(),
    val openTabs: List<EditorTab> = emptyList(),
    val activeTabIndex: Int = -1,
    val backupsForActiveFile: List<FileBackupEntity> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val activeTab: EditorTab? get() = openTabs.getOrNull(activeTabIndex)
}

class WorkspaceViewModel(private val container: AppContainer) : ViewModel() {
    private val projectDao = container.database.projectDao()
    private val backupDao = container.database.backupDao()
    private val storage = container.workspaceStorage

    val projects: StateFlow<List<ProjectEntity>> = projectDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(WorkspaceUiState())
    val uiState: StateFlow<WorkspaceUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            if (projectDao.count() == 0) {
                val dir = storage.createProjectDir("Starter Kotlin App")
                storage.seedSampleProjectIfNeeded(dir)
                val id = projectDao.insert(
                    ProjectEntity(
                        name = "Starter Kotlin App",
                        description = "Sample isolated Kotlin workspace with Calculator & test scaffold",
                        folderPath = dir.absolutePath,
                        instructions = "Keep Kotlin code clean, idiomatic, and documented.",
                    )
                )
                container.preferences.setActiveProjectId(id)
                projectDao.getById(id)?.let { selectProject(it) }
            } else {
                container.preferences.preferencesFlow.collect { prefs ->
                    if (_uiState.value.activeProject == null) {
                        val project = if (prefs.activeProjectId > 0) {
                            projectDao.getById(prefs.activeProjectId)
                        } else null
                        val fallback = project ?: projects.value.firstOrNull()
                        if (fallback != null) selectProject(fallback)
                    }
                }
            }
        }
        viewModelScope.launch {
            projects.collect { list ->
                if (_uiState.value.activeProject == null && list.isNotEmpty()) {
                    selectProject(list.first())
                }
            }
        }
    }

    fun selectProject(project: ProjectEntity) {
        viewModelScope.launch {
            projectDao.touch(project.id)
            container.preferences.setActiveProjectId(project.id)
            _uiState.update {
                it.copy(
                    activeProject = project,
                    currentDir = "",
                    openTabs = emptyList(),
                    activeTabIndex = -1,
                    searchMatches = emptyList(),
                )
            }
            refreshFiles()
        }
    }

    fun createProject(name: String, description: String, instructions: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dir = storage.createProjectDir(cleanName)
            storage.writeFile(dir, "README.md", "# $cleanName\n\n$description\n")
            val id = projectDao.insert(
                ProjectEntity(
                    name = cleanName,
                    description = description.trim(),
                    folderPath = dir.absolutePath,
                    instructions = instructions.trim(),
                )
            )
            val created = projectDao.getById(id) ?: return@launch
            withContext(Dispatchers.Main) {
                selectProject(created)
                _uiState.update { it.copy(statusMessage = "Created project '$cleanName'.") }
            }
        }
    }

    fun updateProjectMeta(project: ProjectEntity, name: String, description: String, instructions: String, memory: String) {
        viewModelScope.launch {
            val updated = project.copy(
                name = name.trim().ifBlank { project.name },
                description = description.trim(),
                instructions = instructions.trim(),
                memoryNotes = memory.trim(),
            )
            projectDao.update(updated)
            if (_uiState.value.activeProject?.id == project.id) {
                _uiState.update { it.copy(activeProject = updated, statusMessage = "Project updated.") }
            }
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { storage.deleteProjectDir(project.folderPath) }
            backupDao.deleteForProject(project.id)
            projectDao.delete(project)
            if (_uiState.value.activeProject?.id == project.id) {
                _uiState.update { WorkspaceUiState(statusMessage = "Deleted project '${project.name}'.") }
            }
        }
    }

    fun refreshFiles(relativeDir: String = _uiState.value.currentDir) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val dir = storage.getProjectDir(project.folderPath)
            val nodes = runCatching { storage.listNodes(dir, relativeDir, recursive = false) }
                .getOrElse { emptyList() }
            _uiState.update { it.copy(currentDir = relativeDir, files = nodes) }
        }
    }

    fun navigateUpDir() {
        val cur = _uiState.value.currentDir
        val parent = if (cur.contains('/')) cur.substringBeforeLast('/') else ""
        refreshFiles(parent)
    }

    fun searchFiles(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        val project = _uiState.value.activeProject ?: return
        if (query.isBlank()) {
            _uiState.update { it.copy(searchMatches = emptyList()) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val dir = storage.getProjectDir(project.folderPath)
            val matches = storage.searchInFiles(dir, query)
            _uiState.update { it.copy(searchMatches = matches) }
        }
    }

    fun createFile(relativePath: String, initialContent: String = "") {
        val project = _uiState.value.activeProject ?: return
        val fullPath = joinPath(_uiState.value.currentDir, relativePath)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = storage.getProjectDir(project.folderPath)
                storage.writeFile(dir, fullPath, initialContent)
            }.onSuccess {
                refreshFiles()
                openFile(fullPath)
                _uiState.update { it.copy(statusMessage = "Created $fullPath") }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun createFolder(name: String) {
        val project = _uiState.value.activeProject ?: return
        val fullPath = joinPath(_uiState.value.currentDir, name)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                storage.createDirectory(storage.getProjectDir(project.folderPath), fullPath)
            }.onSuccess {
                refreshFiles()
                _uiState.update { it.copy(statusMessage = "Created folder $fullPath") }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun renameNode(oldRelativePath: String, newName: String) {
        val project = _uiState.value.activeProject ?: return
        val parent = if (oldRelativePath.contains('/')) oldRelativePath.substringBeforeLast('/') else ""
        val newRelative = joinPath(parent, newName.trim())
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                storage.renameFile(storage.getProjectDir(project.folderPath), oldRelativePath, newRelative)
            }.onSuccess {
                refreshFiles()
                _uiState.update { state ->
                    val updatedTabs = state.openTabs.map {
                        if (it.relativePath == oldRelativePath) it.copy(relativePath = newRelative) else it
                    }
                    state.copy(openTabs = updatedTabs, statusMessage = "Renamed to $newName")
                }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun deleteNode(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = storage.getProjectDir(project.folderPath)
                val read = runCatching { storage.readFile(dir, relativePath) }.getOrNull()
                if (read != null) {
                    backupDao.insert(
                        FileBackupEntity(
                            projectId = project.id,
                            relativePath = relativePath,
                            previousContent = read.content,
                            newContent = "",
                            reason = "Backup before manual delete",
                        )
                    )
                }
                storage.deleteFileOrDir(dir, relativePath)
            }.onSuccess {
                refreshFiles()
                _uiState.update { state ->
                    val tabs = state.openTabs.filterNot { it.relativePath == relativePath }
                    val newIdx = if (tabs.isEmpty()) -1 else state.activeTabIndex.coerceIn(0, tabs.lastIndex)
                    state.copy(openTabs = tabs, activeTabIndex = newIdx, statusMessage = "Deleted $relativePath (backed up)")
                }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun openFile(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        val existingIdx = _uiState.value.openTabs.indexOfFirst { it.relativePath == relativePath }
        if (existingIdx >= 0) {
            _uiState.update { it.copy(activeTabIndex = existingIdx) }
            observeBackups(project.id, relativePath)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                storage.readFile(storage.getProjectDir(project.folderPath), relativePath)
            }.onSuccess { read ->
                val tab = EditorTab(
                    relativePath = relativePath,
                    content = read.content,
                    originalContent = read.content,
                    encoding = read.encoding,
                )
                _uiState.update { state ->
                    val tabs = state.openTabs + tab
                    state.copy(openTabs = tabs, activeTabIndex = tabs.lastIndex)
                }
                observeBackups(project.id, relativePath)
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    private fun observeBackups(projectId: Long, path: String) {
        viewModelScope.launch {
            backupDao.observeForFile(projectId, path).collect { list ->
                if (_uiState.value.activeTab?.relativePath == path) {
                    _uiState.update { it.copy(backupsForActiveFile = list) }
                }
            }
        }
    }

    fun selectTab(index: Int) {
        val tab = _uiState.value.openTabs.getOrNull(index) ?: return
        _uiState.update { it.copy(activeTabIndex = index) }
        _uiState.value.activeProject?.let { observeBackups(it.id, tab.relativePath) }
    }

    fun closeTab(index: Int) {
        _uiState.update { state ->
            val updated = state.openTabs.toMutableList().apply { if (index in indices) removeAt(index) }
            val nextIdx = if (updated.isEmpty()) -1 else state.activeTabIndex.coerceIn(0, updated.lastIndex)
            state.copy(openTabs = updated, activeTabIndex = nextIdx)
        }
    }

    fun updateActiveTabContent(newContent: String) {
        _uiState.update { state ->
            val idx = state.activeTabIndex
            val tab = state.openTabs.getOrNull(idx) ?: return@update state
            if (tab.content == newContent) return@update state
            val updatedUndo = (tab.undoStack + tab.content).takeLast(30)
            val updatedTab = tab.copy(content = newContent, undoStack = updatedUndo, redoStack = emptyList())
            val updatedList = state.openTabs.toMutableList().apply { this[idx] = updatedTab }
            state.copy(openTabs = updatedList)
        }
    }

    fun undo() {
        _uiState.update { state ->
            val idx = state.activeTabIndex
            val tab = state.openTabs.getOrNull(idx) ?: return@update state
            val prev = tab.undoStack.lastOrNull() ?: return@update state
            val updatedTab = tab.copy(
                content = prev,
                undoStack = tab.undoStack.dropLast(1),
                redoStack = (tab.redoStack + tab.content).takeLast(30),
            )
            state.copy(openTabs = state.openTabs.toMutableList().apply { this[idx] = updatedTab })
        }
    }

    fun redo() {
        _uiState.update { state ->
            val idx = state.activeTabIndex
            val tab = state.openTabs.getOrNull(idx) ?: return@update state
            val next = tab.redoStack.lastOrNull() ?: return@update state
            val updatedTab = tab.copy(
                content = next,
                redoStack = tab.redoStack.dropLast(1),
                undoStack = (tab.undoStack + tab.content).takeLast(30),
            )
            state.copy(openTabs = state.openTabs.toMutableList().apply { this[idx] = updatedTab })
        }
    }

    fun formatActiveTab() {
        val tab = _uiState.value.activeTab ?: return
        val formatted = SyntaxHighlighter.formatCode(tab.content, tab.language)
        updateActiveTabContent(formatted)
        _uiState.update { it.copy(statusMessage = "Formatted ${tab.fileName}") }
    }

    fun replaceInActiveTab(find: String, replace: String) {
        val tab = _uiState.value.activeTab ?: return
        if (find.isEmpty()) return
        val count = tab.content.windowed(find.length).count { it == find }
        if (count == 0) {
            _uiState.update { it.copy(statusMessage = "No matches for '$find'.") }
            return
        }
        updateActiveTabContent(tab.content.replace(find, replace))
        _uiState.update { it.copy(statusMessage = "Replaced $count occurrence(s).") }
    }

    fun saveActiveTab() {
        val project = _uiState.value.activeProject ?: return
        val idx = _uiState.value.activeTabIndex
        val tab = _uiState.value.openTabs.getOrNull(idx) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = storage.getProjectDir(project.folderPath)
                if (tab.isDirty) {
                    backupDao.insert(
                        FileBackupEntity(
                            projectId = project.id,
                            relativePath = tab.relativePath,
                            previousContent = tab.originalContent,
                            newContent = tab.content,
                            reason = "Manual editor save",
                        )
                    )
                }
                storage.writeFile(dir, tab.relativePath, tab.content)
            }.onSuccess {
                _uiState.update { state ->
                    val updated = state.openTabs.getOrNull(idx)?.copy(originalContent = tab.content)
                    val list = if (updated != null) {
                        state.openTabs.toMutableList().apply { this[idx] = updated }
                    } else state.openTabs
                    state.copy(openTabs = list, statusMessage = "Saved ${tab.relativePath}")
                }
                refreshFiles()
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun restoreBackup(backup: FileBackupEntity) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                storage.writeFile(storage.getProjectDir(project.folderPath), backup.relativePath, backup.previousContent)
            }.onSuccess {
                _uiState.update { state ->
                    val tabs = state.openTabs.map {
                        if (it.relativePath == backup.relativePath) {
                            it.copy(content = backup.previousContent, originalContent = backup.previousContent)
                        } else it
                    }
                    state.copy(openTabs = tabs, statusMessage = "Restored backup of ${backup.relativePath}")
                }
                refreshFiles()
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun importZip(context: Context, uri: Uri) {
        val projectName = "Imported-${System.currentTimeMillis() % 10000}"
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = storage.createProjectDir(projectName)
                val count = context.contentResolver.openInputStream(uri)?.use {
                    storage.importZipToProject(it, dir)
                } ?: throw IllegalStateException("Could not open selected ZIP.")
                val id = projectDao.insert(
                    ProjectEntity(
                        name = projectName,
                        description = "Imported ZIP ($count files)",
                        folderPath = dir.absolutePath,
                    )
                )
                projectDao.getById(id) to count
            }.onSuccess { (proj, count) ->
                if (proj != null) {
                    withContext(Dispatchers.Main) {
                        selectProject(proj)
                        _uiState.update { it.copy(statusMessage = "Imported $count file(s) from ZIP.") }
                    }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = "ZIP import failed: ${err.message}") }
            }
        }
    }

    fun exportActiveProjectZip(context: Context, uri: Uri) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = storage.getProjectDir(project.folderPath)
                context.contentResolver.openOutputStream(uri)?.use {
                    storage.exportProjectToZip(dir, it)
                } ?: throw IllegalStateException("Could not open destination file.")
            }.onSuccess { count ->
                _uiState.update { it.copy(statusMessage = "Exported $count file(s) to ZIP.") }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = "Export failed: ${err.message}") }
            }
        }
    }

    fun importSingleFile(context: Context, uri: Uri) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val (name, content) = storage.readTextFromUri(context, uri)
                val rel = joinPath(_uiState.value.currentDir, name)
                storage.writeFile(storage.getProjectDir(project.folderPath), rel, content)
                rel
            }.onSuccess { rel ->
                refreshFiles()
                openFile(rel)
                _uiState.update { it.copy(statusMessage = "Imported $rel") }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun joinPath(parent: String, child: String): String {
        val cleanChild = child.trim().trimStart('/')
        return if (parent.isBlank()) cleanChild else "${parent.trimEnd('/')}/$cleanChild"
    }
}

data class TerminalLine(
    val id: Long,
    val command: String,
    val output: String,
    val exitCode: Int,
    val durationMs: Long,
    val blocked: Boolean = false,
)

class TerminalViewModel(private val container: AppContainer) : ViewModel() {
    private val _lines = MutableStateFlow<List<TerminalLine>>(
        listOf(
            TerminalLine(
                id = 0L,
                command = "welcome",
                output = "ForgeAgent Isolated Workspace Runner\nType 'help' for allowlisted commands. Every command requires approval unless SHELL policy is set to Allow.",
                exitCode = 0,
                durationMs = 0L,
            )
        )
    )
    val lines: StateFlow<List<TerminalLine>> = _lines.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    val history = container.database.terminalDao().observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeJob: kotlinx.coroutines.Job? = null

    fun runCommand(project: ProjectEntity?, rawCommand: String) {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return
        if (project == null) {
            _lines.update {
                it + TerminalLine(System.nanoTime(), cmd, "No active project selected.", 1, 0L)
            }
            return
        }
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _isRunning.value = true
            try {
                if (cmd.equals("clear", ignoreCase = true)) {
                    _lines.value = emptyList()
                    return@launch
                }
                val approved = container.permissionManager.requestPermission(
                    type = com.example.core.permissions.PermissionType.SHELL,
                    operation = "terminal_command",
                    targetPath = project.name,
                    detail = "Run workspace command: $cmd",
                )
                if (!approved) {
                    _lines.update {
                        it + TerminalLine(System.nanoTime(), cmd, "Command rejected by permission policy.", 126, 0L, blocked = true)
                    }
                    return@launch
                }
                val dir = container.workspaceStorage.getProjectDir(project.folderPath)
                val res = container.terminalRunner.execute(dir, cmd)
                if (res.output == "__CLEAR__") {
                    _lines.value = emptyList()
                    return@launch
                }
                _lines.update {
                    it + TerminalLine(
                        id = System.nanoTime(),
                        command = res.command,
                        output = res.output,
                        exitCode = res.exitCode,
                        durationMs = res.durationMs,
                        blocked = res.blocked,
                    )
                }
                container.database.terminalDao().insert(
                    com.example.core.database.TerminalHistoryEntity(
                        projectId = project.id,
                        command = res.command,
                        output = res.output.take(1200),
                        exitCode = res.exitCode,
                        durationMs = res.durationMs,
                    )
                )
            } finally {
                _isRunning.value = false
            }
        }
    }

    fun cancelRunning() {
        activeJob?.cancel()
        _isRunning.value = false
    }

    fun clearScreen() {
        _lines.value = emptyList()
    }
}
