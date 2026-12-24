package com.example.core.security

import java.io.File

class PathSecurityException(message: String) : SecurityException(message)

/**
 * Strictly confines all file tool and terminal operations to a project's canonical root directory.
 * Prevents path traversal (".."), null bytes, and symlink escapes.
 */
object PathValidator {
    fun resolveSafe(rootDir: File, relativePath: String): File {
        val cleaned = relativePath.trim().replace('\\', '/')
        if (cleaned.contains('\u0000')) {
            throw PathSecurityException("Invalid path: null byte not allowed.")
        }
        if (cleaned.startsWith("/") || cleaned.matches(Regex("^[A-Za-z]:.*"))) {
            throw PathSecurityException("Absolute paths are not allowed. Use a path relative to the project root.")
        }
        val segments = cleaned.split("/").filter { it.isNotEmpty() }
        if (segments.any { it == ".." }) {
            throw PathSecurityException("Path traversal ('..') is blocked.")
        }

        val canonicalRoot = rootDir.canonicalFile
        val target = if (segments.isEmpty()) canonicalRoot else File(canonicalRoot, segments.joinToString("/"))
        val canonicalTarget = target.canonicalFile

        val rootPath = canonicalRoot.path.trimEnd(File.separatorChar)
        val targetPath = canonicalTarget.path
        if (targetPath != rootPath && !targetPath.startsWith(rootPath + File.separatorChar)) {
            throw PathSecurityException("Resolved path escapes project workspace boundary.")
        }
        return canonicalTarget
    }

    fun toRelativePath(rootDir: File, file: File): String {
        val canonicalRoot = rootDir.canonicalFile.path.trimEnd(File.separatorChar)
        val canonicalFile = file.canonicalFile.path
        if (canonicalFile == canonicalRoot) return ""
        if (!canonicalFile.startsWith(canonicalRoot + File.separatorChar)) {
            throw PathSecurityException("File is outside project root.")
        }
        return canonicalFile.removePrefix(canonicalRoot + File.separatorChar).replace(File.separatorChar, '/')
    }

    fun sanitizeProjectSlug(name: String): String {
        val slug = name.lowercase()
            .replace(Regex("[^a-z0-9_-]+"), "-")
            .trim('-')
            .take(40)
        return slug.ifBlank { "project" }
    }
}
