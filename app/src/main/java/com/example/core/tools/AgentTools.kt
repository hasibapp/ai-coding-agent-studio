package com.example.core.tools

import com.example.core.common.TextDiff
import com.example.core.database.AgentDao
import com.example.core.database.BackupDao
import com.example.core.database.FileBackupEntity
import com.example.core.database.ToolLogEntity
import com.example.core.network.ToolSchema
import com.example.core.permissions.PermissionManager
import com.example.core.permissions.PermissionType
import com.example.core.security.PathSecurityException
import com.example.core.security.PathValidator
import com.example.core.security.PromptGuard
import com.example.core.storage.WorkspaceStorage
import com.example.core.terminal.RestrictedTerminalRunner
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class ToolExecutionContext(
    val projectId: Long,
    val projectDir: File,
    val runId: Long? = null,
    val readOnlyCache: MutableMap<String, String> = ConcurrentHashMap(),
    val delegateHandler: (suspend (role: String, task: String) -> String)? = null,
)

data class ToolExecutionResult(
    val toolName: String,
    val output: String,
    val status: String, // "SUCCESS", "DENIED", "ERROR", "CACHED"
    val durationMs: Long,
)

class ToolRegistry {
    val schemas: List<ToolSchema> = listOf(
        schema(
            name = "list_files",
            description = "List files and directories inside the active project workspace.",
            properties = JSONObject()
                .put("path", prop("string", "Relative directory path (empty string for root)."))
                .put("recursive", prop("boolean", "Set true to list recursively.")),
        ),
        schema(
            name = "read_file",
            description = "Read a text file from the active project workspace with encoding detection.",
            properties = JSONObject().put("path", prop("string", "Relative file path to read.")),
            required = listOf("path"),
        ),
        schema(
            name = "write_file",
            description = "Create a new file or overwrite an existing file with full content. Automatically backs up previous content.",
            properties = JSONObject()
                .put("path", prop("string", "Relative file path to write."))
                .put("content", prop("string", "Complete UTF-8 content to save.")),
            required = listOf("path", "content"),
        ),
        schema(
            name = "edit_file",
            description = "Replace an exact code snippet inside an existing file while preserving all unrelated code.",
            properties = JSONObject()
                .put("path", prop("string", "Relative file path to edit."))
                .put("old_text", prop("string", "Exact existing text to replace."))
                .put("new_text", prop("string", "Replacement text.")),
            required = listOf("path", "old_text", "new_text"),
        ),
        schema(
            name = "search_files",
            description = "Search for classes, functions, variables, or plain text across project files.",
            properties = JSONObject()
                .put("query", prop("string", "Text to search for across workspace files.")),
            required = listOf("query"),
        ),
        schema(
            name = "create_directory",
            description = "Create a directory (and missing parent folders) inside the project workspace.",
            properties = JSONObject()
                .put("path", prop("string", "Relative directory path to create.")),
            required = listOf("path"),
        ),
        schema(
            name = "rename_file",
            description = "Rename or safely move a file or folder inside the project workspace.",
            properties = JSONObject()
                .put("old_path", prop("string", "Current relative path."))
                .put("new_path", prop("string", "New relative path.")),
            required = listOf("old_path", "new_path"),
        ),
        schema(
            name = "delete_file",
            description = "Delete a file after explicit user confirmation and local backup.",
            properties = JSONObject()
                .put("path", prop("string", "Relative file path to delete.")),
            required = listOf("path"),
        ),
        schema(
            name = "analyze_project",
            description = "Summarize project structure, file counts by language, and basic static checks.",
            properties = JSONObject(),
        ),
        schema(
            name = "detect_errors",
            description = "Run lightweight static diagnostics on project files (unbalanced braces, JSON syntax, TODO/FIXME markers).",
            properties = JSONObject()
                .put("path", prop("string", "Optional relative file path; leave empty to scan whole project.")),
        ),
        schema(
            name = "run_command",
            description = "Run an allowlisted safe workspace command (ls, tree, cat, grep, find, wc, stat, mkdir, touch, head, tail, pwd).",
            properties = JSONObject()
                .put("command", prop("string", "Safe command string to run after user approval.")),
            required = listOf("command"),
        ),
        schema(
            name = "delegate_agent",
            description = "Delegate a focused sub-task to another specialized agent role (PLANNER, CODER, DEBUGGER, REVIEWER, FILE_MANAGER).",
            properties = JSONObject()
                .put("role", prop("string", "Target specialist agent role."))
                .put("task", prop("string", "Clear sub-task description.")),
            required = listOf("role", "task"),
        ),
    )

    private fun schema(
        name: String,
        description: String,
        properties: JSONObject,
        required: List<String> = emptyList(),
    ): ToolSchema {
        val params = JSONObject()
            .put("type", "object")
            .put("properties", properties)
        if (required.isNotEmpty()) {
            params.put("required", JSONArray(required))
        }
        return ToolSchema(name, description, params)
    }

    private fun prop(type: String, description: String): JSONObject =
        JSONObject().put("type", type).put("description", description)
}

class ToolDispatcher(
    private val workspaceStorage: WorkspaceStorage,
    private val permissionManager: PermissionManager,
    private val terminalRunner: RestrictedTerminalRunner,
    private val backupDao: BackupDao?,
    private val agentDao: AgentDao?,
) {
    suspend fun dispatch(
        context: ToolExecutionContext,
        toolName: String,
        argsJson: String,
    ): ToolExecutionResult {
        val start = System.currentTimeMillis()
        val args = runCatching { JSONObject(argsJson.ifBlank { "{}" }) }
            .getOrElse {
                return record(context, toolName, argsJson, "Invalid JSON arguments: ${it.message}", "ERROR", start)
            }

        return try {
            val result = when (toolName) {
                "list_files" -> handleListFiles(context, args)
                "read_file" -> handleReadFile(context, args)
                "write_file" -> handleWriteFile(context, args)
                "edit_file" -> handleEditFile(context, args)
                "search_files", "search_code" -> handleSearchFiles(context, args)
                "create_directory" -> handleCreateDirectory(context, args)
                "rename_file" -> handleRenameFile(context, args)
                "delete_file" -> handleDeleteFile(context, args)
                "analyze_project" -> handleAnalyzeProject(context)
                "detect_errors" -> handleDetectErrors(context, args)
                "run_command" -> handleRunCommand(context, args)
                "delegate_agent" -> handleDelegate(context, args)
                else -> "Unknown tool '$toolName'." to "ERROR"
            }
            record(context, toolName, argsJson, result.first, result.second, start)
        } catch (sec: PathSecurityException) {
            record(context, toolName, argsJson, "Security violation blocked: ${sec.message}", "DENIED", start)
        } catch (e: Exception) {
            record(context, toolName, argsJson, "Tool error: ${e.message ?: "Unexpected failure"}", "ERROR", start)
        }
    }

    private suspend fun handleListFiles(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val path = args.optString("path", "")
        val recursive = args.optBoolean("recursive", true)
        val cacheKey = "list:$path:$recursive"
        ctx.readOnlyCache[cacheKey]?.let { return it to "CACHED" }

        val allowed = permissionManager.requestPermission(
            type = PermissionType.READ,
            operation = "list_files",
            targetPath = path.ifBlank { "/" },
            detail = "List files in project workspace",
        )
        if (!allowed) return "Permission denied for list_files." to "DENIED"

        val nodes = workspaceStorage.listNodes(ctx.projectDir, path, recursive)
        val output = if (nodes.isEmpty()) "(empty workspace)" else nodes.joinToString("\n") {
            if (it.isDirectory) "[DIR] ${it.relativePath}/" else "[FILE] ${it.relativePath} (${it.sizeBytes} B)"
        }
        ctx.readOnlyCache[cacheKey] = output
        return output to "SUCCESS"
    }

    private suspend fun handleReadFile(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val path = args.optString("path").trim()
        if (path.isEmpty()) return "Missing required argument 'path'." to "ERROR"
        val cacheKey = "read:$path"
        ctx.readOnlyCache[cacheKey]?.let { return it to "CACHED" }

        val allowed = permissionManager.requestPermission(
            type = PermissionType.READ,
            operation = "read_file",
            targetPath = path,
            detail = "Read file contents ($path)",
        )
        if (!allowed) return "Permission denied for read_file on $path." to "DENIED"

        val read = workspaceStorage.readFile(ctx.projectDir, path)
        val framed = PromptGuard.frameUntrustedContent(path, read.content)
        val out = "File: $path (encoding=${read.encoding}, bytes=${read.sizeBytes})\n$framed"
        ctx.readOnlyCache[cacheKey] = out
        return out to "SUCCESS"
    }

    private suspend fun handleWriteFile(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val path = args.optString("path").trim()
        if (path.isEmpty()) return "Missing required argument 'path'." to "ERROR"
        val newContent = args.optString("content", "")
        val target = PathValidator.resolveSafe(ctx.projectDir, path)
        val exists = target.exists() && target.isFile
        val prevContent = if (exists) runCatching { target.readText(Charsets.UTF_8) }.getOrDefault("") else ""
        val diff = TextDiff.formatUnified(path, path, TextDiff.compute(prevContent, newContent))

        val allowed = permissionManager.requestPermission(
            type = if (exists) PermissionType.MODIFY else PermissionType.CREATE,
            operation = if (exists) "write_file (overwrite)" else "write_file (create)",
            targetPath = path,
            detail = if (exists) "Overwrite existing file (${newContent.length} chars)" else "Create new file (${newContent.length} chars)",
            diffPreview = diff.take(4000),
        )
        if (!allowed) return "User denied write_file on $path." to "DENIED"

        if (exists) {
            backupDao?.insert(
                FileBackupEntity(
                    projectId = ctx.projectId,
                    relativePath = path,
                    previousContent = prevContent,
                    newContent = newContent,
                    reason = "Agent write_file",
                )
            )
        }
        workspaceStorage.writeFile(ctx.projectDir, path, newContent)
        ctx.readOnlyCache.clear()
        return "Saved $path (${newContent.length} chars)." to "SUCCESS"
    }

    private suspend fun handleEditFile(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val path = args.optString("path").trim()
        val oldText = args.optString("old_text", "")
        val newText = args.optString("new_text", "")
        if (path.isEmpty() || oldText.isEmpty()) return "Missing required 'path' or 'old_text'." to "ERROR"

        val current = workspaceStorage.readFile(ctx.projectDir, path).content
        if (!current.contains(oldText)) {
            return "Target snippet 'old_text' not found in $path. Read the file first and match exact text." to "ERROR"
        }
        val updated = current.replaceFirst(oldText, newText)
        val diff = TextDiff.formatUnified(path, path, TextDiff.compute(current, updated))

        val allowed = permissionManager.requestPermission(
            type = PermissionType.MODIFY,
            operation = "edit_file",
            targetPath = path,
            detail = "Apply targeted patch to $path",
            diffPreview = diff.take(4000),
        )
        if (!allowed) return "User denied edit_file on $path." to "DENIED"

        backupDao?.insert(
            FileBackupEntity(
                projectId = ctx.projectId,
                relativePath = path,
                previousContent = current,
                newContent = updated,
                reason = "Agent edit_file",
            )
        )
        workspaceStorage.writeFile(ctx.projectDir, path, updated)
        ctx.readOnlyCache.clear()
        return "Patched $path successfully.\n${diff.take(800)}" to "SUCCESS"
    }

    private suspend fun handleSearchFiles(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val query = args.optString("query").trim()
        if (query.isEmpty()) return "Missing required 'query'." to "ERROR"
        val allowed = permissionManager.requestPermission(
            type = PermissionType.READ,
            operation = "search_files",
            targetPath = "/",
            detail = "Search workspace for '$query'",
        )
        if (!allowed) return "Permission denied for search_files." to "DENIED"

        val matches = workspaceStorage.searchInFiles(ctx.projectDir, query)
        val out = if (matches.isEmpty()) "No matches found for '$query'." else matches.joinToString("\n") {
            "${it.relativePath}:${it.lineNumber}: ${it.linePreview}"
        }
        return out to "SUCCESS"
    }

    private suspend fun handleCreateDirectory(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val path = args.optString("path").trim()
        if (path.isEmpty()) return "Missing required 'path'." to "ERROR"
        val allowed = permissionManager.requestPermission(
            type = PermissionType.CREATE,
            operation = "create_directory",
            targetPath = path,
            detail = "Create folder $path",
        )
        if (!allowed) return "User denied create_directory on $path." to "DENIED"

        workspaceStorage.createDirectory(ctx.projectDir, path)
        ctx.readOnlyCache.clear()
        return "Created directory: $path" to "SUCCESS"
    }

    private suspend fun handleRenameFile(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val oldPath = args.optString("old_path").trim()
        val newPath = args.optString("new_path").trim()
        if (oldPath.isEmpty() || newPath.isEmpty()) return "Missing 'old_path' or 'new_path'." to "ERROR"
        val allowed = permissionManager.requestPermission(
            type = PermissionType.MODIFY,
            operation = "rename_file",
            targetPath = "$oldPath -> $newPath",
            detail = "Rename or move file",
        )
        if (!allowed) return "User denied rename_file." to "DENIED"

        workspaceStorage.renameFile(ctx.projectDir, oldPath, newPath)
        ctx.readOnlyCache.clear()
        return "Renamed $oldPath to $newPath." to "SUCCESS"
    }

    private suspend fun handleDeleteFile(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val path = args.optString("path").trim()
        if (path.isEmpty()) return "Missing required 'path'." to "ERROR"
        val target = PathValidator.resolveSafe(ctx.projectDir, path)
        val prevContent = if (target.exists() && target.isFile) runCatching { target.readText(Charsets.UTF_8) }.getOrDefault("") else ""

        // Delete always asks explicit user approval unless policy is DENY
        val allowed = permissionManager.requestPermission(
            type = PermissionType.DELETE,
            operation = "delete_file",
            targetPath = path,
            detail = "Delete $path (a backup will be stored locally)",
            forceAsk = true,
        )
        if (!allowed) return "User denied delete_file on $path." to "DENIED"

        if (prevContent.isNotEmpty()) {
            backupDao?.insert(
                FileBackupEntity(
                    projectId = ctx.projectId,
                    relativePath = path,
                    previousContent = prevContent,
                    newContent = "",
                    reason = "Backup before delete",
                )
            )
        }
        val deleted = workspaceStorage.deleteFileOrDir(ctx.projectDir, path)
        ctx.readOnlyCache.clear()
        return (if (deleted) "Deleted $path (backup saved)." else "File not found: $path") to (if (deleted) "SUCCESS" else "ERROR")
    }

    private suspend fun handleAnalyzeProject(ctx: ToolExecutionContext): Pair<String, String> {
        val nodes = workspaceStorage.listNodes(ctx.projectDir, recursive = true)
        val files = nodes.filter { !it.isDirectory }
        val dirs = nodes.filter { it.isDirectory }
        val byExt = files.groupBy { it.extension.ifBlank { "(no ext)" } }.mapValues { it.value.size }
        val totalSize = files.sumOf { it.sizeBytes }
        val report = buildString {
            appendLine("Project Root: ${ctx.projectDir.name}")
            appendLine("Total Files: ${files.size} | Directories: ${dirs.size} | Total Size: $totalSize bytes")
            appendLine("Extensions: ${byExt.entries.joinToString { "${it.key}: ${it.value}" }}")
            appendLine("Top files:")
            files.take(25).forEach { appendLine("  - ${it.relativePath} (${it.sizeBytes} B)") }
        }
        return report to "SUCCESS"
    }

    private suspend fun handleDetectErrors(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val targetPath = args.optString("path", "").trim()
        val files = if (targetPath.isNotEmpty()) {
            workspaceStorage.listNodes(ctx.projectDir, recursive = true).filter { it.relativePath == targetPath }
        } else {
            workspaceStorage.listNodes(ctx.projectDir, recursive = true).filter { !it.isDirectory }
        }
        val issues = mutableListOf<String>()
        for (file in files.take(60)) {
            val content = runCatching { workspaceStorage.readFile(ctx.projectDir, file.relativePath).content }.getOrNull() ?: continue
            if (file.extension == "json") {
                runCatching {
                    val t = content.trim()
                    if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
                }.onFailure { issues.add("[JSON ERROR] ${file.relativePath}: ${it.message}") }
            }
            if (file.extension in setOf("kt", "kts", "java", "js", "ts", "css")) {
                val opens = content.count { it == '{' }
                val closes = content.count { it == '}' }
                if (opens != closes) {
                    issues.add("[BRACE MISMATCH] ${file.relativePath}: '{'=$opens vs '}'=$closes")
                }
            }
            content.lineSequence().forEachIndexed { idx, line ->
                if (line.contains("TODO") || line.contains("FIXME")) {
                    issues.add("[NOTE] ${file.relativePath}:${idx + 1}: ${line.trim().take(100)}")
                }
            }
        }
        val out = if (issues.isEmpty()) "No static issues detected across ${files.size} file(s)." else issues.joinToString("\n")
        return out to "SUCCESS"
    }

    private suspend fun handleRunCommand(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val command = args.optString("command").trim()
        if (command.isEmpty()) return "Missing required 'command'." to "ERROR"
        val allowed = permissionManager.requestPermission(
            type = PermissionType.SHELL,
            operation = "run_command",
            targetPath = ctx.projectDir.name,
            detail = "Execute sandbox command: $command",
        )
        if (!allowed) return "User denied shell command: $command" to "DENIED"

        val res = terminalRunner.execute(ctx.projectDir, command)
        val status = if (res.exitCode == 0) "SUCCESS" else if (res.blocked) "DENIED" else "ERROR"
        return "exit=${res.exitCode} (${res.durationMs}ms)\n${res.output}" to status
    }

    private suspend fun handleDelegate(ctx: ToolExecutionContext, args: JSONObject): Pair<String, String> {
        val role = args.optString("role", "REVIEWER")
        val task = args.optString("task", "").trim()
        if (task.isEmpty()) return "Missing sub-task description." to "ERROR"
        val handler = ctx.delegateHandler ?: return "Agent delegation unavailable in this context." to "ERROR"
        val output = handler(role, task)
        return output to "SUCCESS"
    }

    private suspend fun record(
        ctx: ToolExecutionContext,
        toolName: String,
        argsJson: String,
        output: String,
        status: String,
        startMs: Long,
    ): ToolExecutionResult {
        val duration = System.currentTimeMillis() - startMs
        val safeArgs = PromptGuard.redactSecrets(argsJson).take(600)
        val safeSummary = PromptGuard.redactSecrets(output).take(600)
        agentDao?.insertToolLog(
            ToolLogEntity(
                runId = ctx.runId,
                projectId = ctx.projectId,
                toolName = toolName,
                argsJson = safeArgs,
                resultSummary = safeSummary,
                status = status,
                durationMs = duration,
            )
        )
        return ToolExecutionResult(toolName, output, status, duration)
    }
}
