package com.example.core.common

import kotlinx.coroutines.flow.Flow

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String, val cause: Throwable? = null) : UiState<Nothing>
}

data class FileNode(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String,
)

enum class DiffLineType { CONTEXT, ADDED, REMOVED }

data class DiffLine(
    val type: DiffLineType,
    val oldLineNumber: Int?,
    val newLineNumber: Int?,
    val text: String,
)

data class DiffResult(
    val lines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int,
) {
    val hasChanges: Boolean get() = addedCount > 0 || removedCount > 0
}

object TextDiff {
    /**
     * Computes a clean line-by-line LCS diff between [oldText] and [newText].
     * For very large files (>600 lines per side), falls back to a bounded prefix/suffix diff
     * to keep memory usage predictable on mobile devices.
     */
    fun compute(oldText: String, newText: String): DiffResult {
        val oldLines = if (oldText.isEmpty()) emptyList() else oldText.replace("\r\n", "\n").split("\n")
        val newLines = if (newText.isEmpty()) emptyList() else newText.replace("\r\n", "\n").split("\n")

        if (oldLines == newLines) {
            return DiffResult(
                lines = oldLines.mapIndexed { i, line -> DiffLine(DiffLineType.CONTEXT, i + 1, i + 1, line) },
                addedCount = 0,
                removedCount = 0,
            )
        }

        // Trim common prefix and suffix first for performance
        var prefix = 0
        while (prefix < oldLines.size && prefix < newLines.size && oldLines[prefix] == newLines[prefix]) {
            prefix++
        }
        var oldEnd = oldLines.size
        var newEnd = newLines.size
        while (oldEnd > prefix && newEnd > prefix && oldLines[oldEnd - 1] == newLines[newEnd - 1]) {
            oldEnd--
            newEnd--
        }

        val midOld = oldLines.subList(prefix, oldEnd)
        val midNew = newLines.subList(prefix, newEnd)

        val result = mutableListOf<DiffLine>()
        for (i in 0 until prefix) {
            result.add(DiffLine(DiffLineType.CONTEXT, i + 1, i + 1, oldLines[i]))
        }

        var added = 0
        var removed = 0

        if (midOld.size <= 400 && midNew.size <= 400) {
            val m = midOld.size
            val n = midNew.size
            val dp = Array(m + 1) { IntArray(n + 1) }
            for (i in m - 1 downTo 0) {
                for (j in n - 1 downTo 0) {
                    dp[i][j] = if (midOld[i] == midNew[j]) {
                        dp[i + 1][j + 1] + 1
                    } else {
                        maxOf(dp[i + 1][j], dp[i][j + 1])
                    }
                }
            }
            var i = 0
            var j = 0
            val middleDiff = mutableListOf<DiffLine>()
            while (i < m && j < n) {
                when {
                    midOld[i] == midNew[j] -> {
                        middleDiff.add(DiffLine(DiffLineType.CONTEXT, prefix + i + 1, prefix + j + 1, midOld[i]))
                        i++
                        j++
                    }
                    dp[i + 1][j] >= dp[i][j + 1] -> {
                        middleDiff.add(DiffLine(DiffLineType.REMOVED, prefix + i + 1, null, midOld[i]))
                        removed++
                        i++
                    }
                    else -> {
                        middleDiff.add(DiffLine(DiffLineType.ADDED, null, prefix + j + 1, midNew[j]))
                        added++
                        j++
                    }
                }
            }
            while (i < m) {
                middleDiff.add(DiffLine(DiffLineType.REMOVED, prefix + i + 1, null, midOld[i]))
                removed++
                i++
            }
            while (j < n) {
                middleDiff.add(DiffLine(DiffLineType.ADDED, null, prefix + j + 1, midNew[j]))
                added++
                j++
            }
            result.addAll(middleDiff)
        } else {
            midOld.forEachIndexed { idx, line ->
                result.add(DiffLine(DiffLineType.REMOVED, prefix + idx + 1, null, line))
                removed++
            }
            midNew.forEachIndexed { idx, line ->
                result.add(DiffLine(DiffLineType.ADDED, null, prefix + idx + 1, line))
                added++
            }
        }

        val suffixCount = oldLines.size - oldEnd
        for (k in 0 until suffixCount) {
            result.add(
                DiffLine(
                    DiffLineType.CONTEXT,
                    oldEnd + k + 1,
                    newEnd + k + 1,
                    oldLines[oldEnd + k],
                )
            )
        }

        return DiffResult(lines = result, addedCount = added, removedCount = removed)
    }

    fun formatUnified(oldPath: String, newPath: String, diff: DiffResult): String {
        val sb = StringBuilder()
        sb.appendLine("--- a/$oldPath")
        sb.appendLine("+++ b/$newPath")
        diff.lines.forEach { line ->
            val prefix = when (line.type) {
                DiffLineType.ADDED -> "+"
                DiffLineType.REMOVED -> "-"
                DiffLineType.CONTEXT -> " "
            }
            sb.appendLine("$prefix${line.text}")
        }
        return sb.toString()
    }
}

fun formatBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${"%.1f".format(bytes / 1024.0)} KB"
    else -> "${"%.2f".format(bytes / (1024.0 * 1024.0))} MB"
}
