package com.example.core.terminal

import com.example.core.security.PathSecurityException
import com.example.core.security.PathValidator
import com.example.core.storage.WorkspaceStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

data class TerminalResult(
    val command: String,
    val output: String,
    val exitCode: Int,
    val durationMs: Long,
    val blocked: Boolean = false,
)

/**
 * Safe, isolated in-app workspace command runner.
 * Enforces an explicit allowlist of safe file/inspection commands confined strictly inside
 * the active project directory. Arbitrary shells, root escalation, chaining, and path traversal
 * are blocked so Android's sandbox boundary is honestly preserved and respected.
 */
class RestrictedTerminalRunner(
    private val workspaceStorage: WorkspaceStorage,
) {
    private val dangerousTokens = listOf(
        "&&", "||", ";", "|", "`", "$(", ">>", ">", "<", "\n", "\r",
    )

    private val blockedBinaries = setOf(
        "su", "sudo", "sh", "bash", "zsh", "dash", "chmod", "chown", "rm", "rmdir",
        "dd", "mkfs", "mount", "umount", "reboot", "shutdown", "kill", "killall",
        "curl", "wget", "nc", "netcat", "ssh", "scp", "ftp", "python", "perl", "ruby",
        "node", "env", "printenv", "export", "am", "pm", "settings", "dumpsys", "getprop",
    )

    val allowedCommands = listOf(
        "help", "pwd", "ls", "tree", "cat", "head", "tail", "wc", "find", "grep",
        "stat", "mkdir", "touch", "echo", "date", "clear",
    )

    suspend fun execute(
        projectDir: File,
        rawCommand: String,
        timeoutSeconds: Int = 15,
    ): TerminalResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) {
            return@withContext TerminalResult("", "", 0, 0L)
        }
        if (dangerousTokens.any { cmd.contains(it) }) {
            return@withContext TerminalResult(
                command = cmd,
                output = "BLOCKED: Shell chaining, redirection, and command substitution are disabled in the sandbox runner.",
                exitCode = 126,
                durationMs = System.currentTimeMillis() - start,
                blocked = true,
            )
        }
        val tokens = tokenize(cmd)
        if (tokens.isEmpty()) return@withContext TerminalResult(cmd, "", 0, 0L)
        val binary = tokens.first().lowercase()

        if (binary in blockedBinaries) {
            return@withContext TerminalResult(
                command = cmd,
                output = "BLOCKED: '$binary' is not permitted in the restricted Android workspace runner. Use the File Manager for deletions or configure an isolated remote runner for full Linux builds.",
                exitCode = 126,
                durationMs = System.currentTimeMillis() - start,
                blocked = true,
            )
        }
        if (binary !in allowedCommands) {
            return@withContext TerminalResult(
                command = cmd,
                output = "Command '$binary' is not in the workspace allowlist. Type 'help' to see supported commands.",
                exitCode = 127,
                durationMs = System.currentTimeMillis() - start,
                blocked = true,
            )
        }

        val timedResult = withTimeoutOrNull(timeoutSeconds.coerceIn(1, 120) * 1000L) {
            try {
                runAllowlisted(projectDir, binary, tokens.drop(1))
            } catch (sec: PathSecurityException) {
                TerminalResult(cmd, "SECURITY BLOCK: ${sec.message}", 126, 0L, blocked = true)
            } catch (e: Exception) {
                TerminalResult(cmd, "Error: ${e.message ?: "Command failed."}", 1, 0L)
            }
        }
        val elapsed = System.currentTimeMillis() - start
        if (timedResult == null) {
            TerminalResult(cmd, "Command timed out after ${timeoutSeconds}s.", 124, elapsed)
        } else {
            timedResult.copy(
                command = cmd,
                output = timedResult.output.take(MAX_OUTPUT_CHARS),
                durationMs = elapsed,
            )
        }
    }

    private fun runAllowlisted(projectDir: File, cmd: String, args: List<String>): TerminalResult {
        return when (cmd) {
            "help" -> TerminalResult(
                cmd,
                """
                ForgeAgent Sandbox Workspace Runner
                Supported commands:
                  help                 Show this help message
                  pwd                  Print active workspace path
                  ls [dir]             List directory contents
                  tree [dir]           Print project file tree
                  cat <file>           Display file contents
                  head [-n N] <file>   Show first N lines (default 20)
                  tail [-n N] <file>   Show last N lines (default 20)
                  wc <file>            Count lines, words, and bytes
                  find [query]         Find files matching name fragment
                  grep <query>         Search text across project files
                  stat <path>          Show file size and metadata
                  mkdir <dir>          Create a project directory
                  touch <file>         Create an empty file
                  echo <text>          Print safe text output
                  date                 Print current timestamp
                  clear                Clear terminal screen

                Note: Arbitrary Linux binaries, root, network tools, and shell chaining are blocked.
                """.trimIndent(),
                0,
                0L,
            )
            "clear" -> TerminalResult(cmd, "__CLEAR__", 0, 0L)
            "pwd" -> TerminalResult(cmd, "/workspace/${projectDir.name}", 0, 0L)
            "date" -> TerminalResult(cmd, java.util.Date().toString(), 0, 0L)
            "echo" -> TerminalResult(cmd, args.joinToString(" "), 0, 0L)
            "ls" -> {
                val rel = args.firstOrNull { !it.startsWith("-") } ?: ""
                val nodes = workspaceStorage.listNodes(projectDir, rel, recursive = false)
                val out = if (nodes.isEmpty()) "(empty directory)" else nodes.joinToString("\n") {
                    if (it.isDirectory) "${it.name}/" else "${it.name}\t(${it.sizeBytes} B)"
                }
                TerminalResult(cmd, out, 0, 0L)
            }
            "tree" -> {
                val rel = args.firstOrNull { !it.startsWith("-") } ?: ""
                val nodes = workspaceStorage.listNodes(projectDir, rel, recursive = true)
                val out = if (nodes.isEmpty()) "(empty workspace)" else nodes.joinToString("\n") { n ->
                    val depth = n.relativePath.count { it == '/' }
                    val prefix = "  ".repeat(depth) + if (n.isDirectory) "▸ " else "• "
                    prefix + n.name + if (n.isDirectory) "/" else ""
                }
                TerminalResult(cmd, out, 0, 0L)
            }
            "cat" -> {
                val path = args.firstOrNull() ?: return TerminalResult(cmd, "Usage: cat <relative-path>", 1, 0L)
                val res = workspaceStorage.readFile(projectDir, path)
                TerminalResult(cmd, res.content, 0, 0L)
            }
            "head" -> {
                val (n, path) = parseCountAndPath(args) ?: return TerminalResult(cmd, "Usage: head [-n N] <file>", 1, 0L)
                val lines = workspaceStorage.readFile(projectDir, path).content.lines().take(n)
                TerminalResult(cmd, lines.joinToString("\n"), 0, 0L)
            }
            "tail" -> {
                val (n, path) = parseCountAndPath(args) ?: return TerminalResult(cmd, "Usage: tail [-n N] <file>", 1, 0L)
                val lines = workspaceStorage.readFile(projectDir, path).content.lines().takeLast(n)
                TerminalResult(cmd, lines.joinToString("\n"), 0, 0L)
            }
            "wc" -> {
                val path = args.firstOrNull() ?: return TerminalResult(cmd, "Usage: wc <file>", 1, 0L)
                val res = workspaceStorage.readFile(projectDir, path)
                val lineCount = if (res.content.isEmpty()) 0 else res.content.lines().size
                val wordCount = res.content.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                TerminalResult(cmd, "$lineCount lines  $wordCount words  ${res.sizeBytes} bytes  $path", 0, 0L)
            }
            "find" -> {
                val query = args.firstOrNull().orEmpty().lowercase()
                val nodes = workspaceStorage.listNodes(projectDir, recursive = true)
                    .filter { query.isEmpty() || it.relativePath.lowercase().contains(query) }
                val out = if (nodes.isEmpty()) "No matching files." else nodes.joinToString("\n") { it.relativePath }
                TerminalResult(cmd, out, 0, 0L)
            }
            "grep" -> {
                val query = args.joinToString(" ").trim()
                if (query.isEmpty()) return TerminalResult(cmd, "Usage: grep <query>", 1, 0L)
                val matches = workspaceStorage.searchInFiles(projectDir, query)
                val out = if (matches.isEmpty()) "No matches for '$query'." else matches.joinToString("\n") {
                    "${it.relativePath}:${it.lineNumber}: ${it.linePreview}"
                }
                TerminalResult(cmd, out, 0, 0L)
            }
            "stat" -> {
                val path = args.firstOrNull() ?: return TerminalResult(cmd, "Usage: stat <path>", 1, 0L)
                val file = PathValidator.resolveSafe(projectDir, path)
                if (!file.exists()) return TerminalResult(cmd, "Not found: $path", 1, 0L)
                val type = if (file.isDirectory) "directory" else "file"
                TerminalResult(
                    cmd,
                    "Path: $path\nType: $type\nSize: ${file.length()} bytes\nModified: ${java.util.Date(file.lastModified())}",
                    0,
                    0L,
                )
            }
            "mkdir" -> {
                val path = args.firstOrNull() ?: return TerminalResult(cmd, "Usage: mkdir <dir>", 1, 0L)
                workspaceStorage.createDirectory(projectDir, path)
                TerminalResult(cmd, "Created directory: $path", 0, 0L)
            }
            "touch" -> {
                val path = args.firstOrNull() ?: return TerminalResult(cmd, "Usage: touch <file>", 1, 0L)
                val target = PathValidator.resolveSafe(projectDir, path)
                if (!target.exists()) {
                    workspaceStorage.writeFile(projectDir, path, "")
                    TerminalResult(cmd, "Created file: $path", 0, 0L)
                } else {
                    target.setLastModified(System.currentTimeMillis())
                    TerminalResult(cmd, "Updated timestamp: $path", 0, 0L)
                }
            }
            else -> TerminalResult(cmd, "Unsupported command.", 127, 0L, blocked = true)
        }
    }

    private fun parseCountAndPath(args: List<String>): Pair<Int, String>? {
        if (args.isEmpty()) return null
        return if (args[0] == "-n" && args.size >= 3) {
            val n = args[1].toIntOrNull()?.coerceIn(1, 500) ?: 20
            n to args[2]
        } else {
            20 to args[0]
        }
    }

    private fun tokenize(input: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        for (ch in input) {
            when {
                quote != null -> {
                    if (ch == quote) quote = null else current.append(ch)
                }
                ch == '"' || ch == '\'' -> quote = ch
                ch.isWhitespace() -> {
                    if (current.isNotEmpty()) {
                        tokens.add(current.toString())
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) tokens.add(current.toString())
        return tokens
    }

    companion object {
        private const val MAX_OUTPUT_CHARS = 12_000
    }
}
