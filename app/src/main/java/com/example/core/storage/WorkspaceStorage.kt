package com.example.core.storage

import android.content.Context
import android.net.Uri
import com.example.core.common.FileNode
import com.example.core.security.PathSecurityException
import com.example.core.security.PathValidator
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ReadFileResult(
    val content: String,
    val encoding: String,
    val sizeBytes: Long,
)

/**
 * Manages isolated project workspaces inside app-private storage, safe ZIP import/export
 * (with zip-slip protection), and SAF single-file/stream imports.
 */
class WorkspaceStorage(private val baseDir: File) {
    constructor(context: Context) : this(File(context.filesDir, "workspaces"))

    init {
        if (!baseDir.exists()) baseDir.mkdirs()
    }

    fun createProjectDir(name: String): File {
        val slug = PathValidator.sanitizeProjectSlug(name)
        var dir = File(baseDir, slug)
        var suffix = 1
        while (dir.exists()) {
            dir = File(baseDir, "$slug-$suffix")
            suffix++
        }
        dir.mkdirs()
        return dir
    }

    fun getProjectDir(folderPath: String): File {
        val f = File(folderPath)
        if (!f.exists()) f.mkdirs()
        return f
    }

    fun deleteProjectDir(folderPath: String): Boolean {
        val target = File(folderPath).canonicalFile
        val root = baseDir.canonicalFile
        if (!target.path.startsWith(root.path + File.separatorChar)) {
            throw PathSecurityException("Refusing to delete directory outside workspace storage.")
        }
        return if (target.exists()) target.deleteRecursively() else true
    }

    fun listNodes(projectDir: File, relativeDir: String = "", recursive: Boolean = false): List<FileNode> {
        val target = PathValidator.resolveSafe(projectDir, relativeDir)
        if (!target.exists() || !target.isDirectory) return emptyList()
        val files = if (recursive) {
            target.walkTopDown()
                .filter { it != target && !it.name.startsWith(".forgeagent_backup") }
                .toList()
        } else {
            target.listFiles()?.filter { !it.name.startsWith(".forgeagent_backup") } ?: emptyList()
        }
        return files
            .map { file ->
                FileNode(
                    name = file.name,
                    relativePath = PathValidator.toRelativePath(projectDir, file),
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isDirectory) 0L else file.length(),
                    lastModified = file.lastModified(),
                    extension = if (file.isDirectory) "" else file.extension.lowercase(),
                )
            }
            .sortedWith(compareBy<FileNode> { !it.isDirectory }.thenBy { it.relativePath.lowercase() })
    }

    fun readFile(projectDir: File, relativePath: String, maxBytes: Int = 512_000): ReadFileResult {
        val file = PathValidator.resolveSafe(projectDir, relativePath)
        if (!file.exists() || !file.isFile) {
            throw IllegalArgumentException("File not found: $relativePath")
        }
        if (file.length() > maxBytes) {
            throw IllegalArgumentException("File exceeds ${maxBytes / 1024} KB text limit.")
        }
        val bytes = file.readBytes()
        val (charset, label) = detectEncoding(bytes)
        val content = when {
            label == "UTF-8-BOM" -> String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            label == "UTF-16LE" -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            label == "UTF-16BE" -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> String(bytes, charset)
        }
        return ReadFileResult(content = content, encoding = label, sizeBytes = bytes.size.toLong())
    }

    fun writeFile(projectDir: File, relativePath: String, content: String): File {
        val file = PathValidator.resolveSafe(projectDir, relativePath)
        file.parentFile?.let { if (!it.exists()) it.mkdirs() }
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun createDirectory(projectDir: File, relativePath: String): File {
        val dir = PathValidator.resolveSafe(projectDir, relativePath)
        if (!dir.exists() && !dir.mkdirs()) {
            throw IllegalStateException("Failed to create directory: $relativePath")
        }
        return dir
    }

    fun deleteFileOrDir(projectDir: File, relativePath: String): Boolean {
        val target = PathValidator.resolveSafe(projectDir, relativePath)
        if (target == projectDir.canonicalFile) {
            throw PathSecurityException("Cannot delete the project root directory.")
        }
        if (!target.exists()) return false
        return if (target.isDirectory) target.deleteRecursively() else target.delete()
    }

    fun renameFile(projectDir: File, oldRelativePath: String, newRelativePath: String): File {
        val src = PathValidator.resolveSafe(projectDir, oldRelativePath)
        val dst = PathValidator.resolveSafe(projectDir, newRelativePath)
        if (!src.exists()) throw IllegalArgumentException("Source not found: $oldRelativePath")
        if (dst.exists()) throw IllegalArgumentException("Destination already exists: $newRelativePath")
        dst.parentFile?.let { if (!it.exists()) it.mkdirs() }
        if (!src.renameTo(dst)) {
            src.copyRecursively(dst, overwrite = false)
            src.deleteRecursively()
        }
        return dst
    }

    fun searchInFiles(
        projectDir: File,
        query: String,
        ignoreCase: Boolean = true,
        maxMatches: Int = 80,
    ): List<SearchMatch> {
        if (query.isBlank()) return emptyList()
        val matches = mutableListOf<SearchMatch>()
        val files = listNodes(projectDir, recursive = true).filter { !it.isDirectory }
        for (node in files) {
            if (node.sizeBytes > 256_000L) continue
            if (node.extension in binaryExtensions) continue
            val content = try {
                readFile(projectDir, node.relativePath).content
            } catch (_: Exception) {
                continue
            }
            content.lineSequence().forEachIndexed { index, line ->
                if (matches.size >= maxMatches) return matches
                if (line.contains(query, ignoreCase = ignoreCase)) {
                    matches.add(
                        SearchMatch(
                            relativePath = node.relativePath,
                            lineNumber = index + 1,
                            linePreview = line.trim().take(160),
                        )
                    )
                }
            }
        }
        return matches
    }

    fun exportProjectToZip(projectDir: File, outputStream: OutputStream): Int {
        var count = 0
        ZipOutputStream(BufferedOutputStream(outputStream)).use { zos ->
            val files = listNodes(projectDir, recursive = true).filter { !it.isDirectory }
            files.forEach { node ->
                val file = PathValidator.resolveSafe(projectDir, node.relativePath)
                zos.putNextEntry(ZipEntry(node.relativePath))
                file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
                count++
            }
        }
        return count
    }

    fun importZipToProject(
        inputStream: InputStream,
        projectDir: File,
        maxEntries: Int = 500,
        maxTotalBytes: Long = 25L * 1024L * 1024L,
    ): Int {
        var imported = 0
        var totalBytes = 0L
        ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (imported >= maxEntries) break
                val name = entry.name.replace('\\', '/').trimStart('/')
                if (name.isNotBlank() && !name.contains("..")) {
                    val target = PathValidator.resolveSafe(projectDir, name)
                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.let { if (!it.exists()) it.mkdirs() }
                        val buffer = ByteArray(8192)
                        target.outputStream().use { fos ->
                            var read = zis.read(buffer)
                            while (read != -1) {
                                totalBytes += read
                                if (totalBytes > maxTotalBytes) {
                                    throw IllegalStateException("ZIP exceeds maximum allowed size (25 MB).")
                                }
                                fos.write(buffer, 0, read)
                                read = zis.read(buffer)
                            }
                        }
                        imported++
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return imported
    }

    fun readTextFromUri(context: Context, uri: Uri, maxBytes: Int = 512_000): Pair<String, String> {
        val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
        } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "attached_file.txt"

        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var r = stream.read(buf)
            while (r != -1 && out.size() < maxBytes) {
                out.write(buf, 0, r.coerceAtMost(maxBytes - out.size()))
                r = stream.read(buf)
            }
            out.toByteArray()
        } ?: throw IllegalStateException("Unable to read selected file.")
        return displayName to String(bytes, Charsets.UTF_8)
    }

    fun seedSampleProjectIfNeeded(projectDir: File) {
        if (listNodes(projectDir).isNotEmpty()) return
        writeFile(
            projectDir,
            "README.md",
            """
            # Starter Kotlin Project

            Welcome to **ForgeAgent**! This is a real, editable project inside your app's isolated workspace.

            ## Files
            - `src/Main.kt` — Entry point
            - `src/Calculator.kt` — Sample utility class
            - `tests/CalculatorTest.kt` — Unit test scaffold

            Try asking the Agent to review, refactor, add features, or create new files!
            """.trimIndent() + "\n",
        )
        writeFile(
            projectDir,
            "src/Main.kt",
            """
            package starter

            fun main() {
                val calc = Calculator()
                println("2 + 3 = ${'$'}{calc.add(2, 3)}")
                println("10 * 4 = ${'$'}{calc.multiply(10, 4)}")
            }
            """.trimIndent() + "\n",
        )
        writeFile(
            projectDir,
            "src/Calculator.kt",
            """
            package starter

            class Calculator {
                fun add(a: Double, b: Double): Double = a + b
                fun subtract(a: Double, b: Double): Double = a - b
                fun multiply(a: Double, b: Double): Double = a * b
                fun divide(a: Double, b: Double): Double {
                    require(b != 0.0) { "Division by zero is not allowed." }
                    return a / b
                }
            }
            """.trimIndent() + "\n",
        )
        writeFile(
            projectDir,
            "tests/CalculatorTest.kt",
            """
            package starter

            // Example unit test scaffold
            fun verifyCalculator() {
                val calc = Calculator()
                check(calc.add(2.0, 3.0) == 5.0) { "add failed" }
                check(calc.multiply(3.0, 4.0) == 12.0) { "multiply failed" }
            }
            """.trimIndent() + "\n",
        )
    }

    private fun detectEncoding(bytes: ByteArray): Pair<Charset, String> = when {
        bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
            Charsets.UTF_8 to "UTF-8-BOM"
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
            Charsets.UTF_16LE to "UTF-16LE"
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
            Charsets.UTF_16BE to "UTF-16BE"
        else -> Charsets.UTF_8 to "UTF-8"
    }

    companion object {
        private val binaryExtensions = setOf(
            "png", "jpg", "jpeg", "webp", "gif", "bmp", "ico", "pdf", "zip", "jar", "apk", "so", "dex", "mp3", "mp4",
        )
    }
}

data class SearchMatch(
    val relativePath: String,
    val lineNumber: Int,
    val linePreview: String,
)
