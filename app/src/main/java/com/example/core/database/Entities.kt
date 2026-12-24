package com.example.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val folderPath: String,
    val instructions: String = "",
    val memoryNotes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "chat_sessions",
    indices = [Index("projectId")],
)
data class ChatSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val title: String,
    val summary: String = "",
    val agentRole: String = "CODER",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("sessionId")],
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val role: String, // "user", "assistant", "system", "tool"
    val content: String,
    val toolName: String? = null,
    val toolArgsJson: String? = null,
    val tokenCount: Int = 0,
    val attachmentName: String? = null,
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "api_profiles",
)
data class ApiProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val providerType: String, // "OPENAI_COMPATIBLE", "GEMINI", "CUSTOM"
    val baseUrl: String,
    val encryptedApiKey: String,
    val modelName: String,
    val temperature: Float = 0.2f,
    val maxTokens: Int = 4096,
    val timeoutSeconds: Int = 60,
    val customHeadersJson: String = "{}",
    val streamingEnabled: Boolean = true,
    val isActive: Boolean = false,
    val lastTestStatus: String = "",
    val lastTestedAt: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "agent_runs",
    indices = [Index("projectId")],
)
data class AgentRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val goal: String,
    val role: String,
    val status: String, // "RUNNING", "PAUSED", "COMPLETED", "FAILED", "CANCELLED"
    val planJson: String = "[]",
    val summary: String = "",
    val iterations: Int = 0,
    val maxIterations: Int = 12,
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long = 0L,
)

@Entity(
    tableName = "tool_logs",
    indices = [Index("runId"), Index("projectId")],
)
data class ToolLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runId: Long? = null,
    val projectId: Long? = null,
    val toolName: String,
    val argsJson: String,
    val resultSummary: String,
    val status: String, // "SUCCESS", "DENIED", "ERROR", "CACHED"
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "permission_rules")
data class PermissionRuleEntity(
    @PrimaryKey val permissionType: String, // "READ", "CREATE", "MODIFY", "DELETE", "SHELL", "NETWORK"
    val policy: String, // "ASK", "ALLOW", "DENY"
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val permissionType: String,
    val operation: String,
    val targetPath: String,
    val decision: String, // "APPROVED", "DENIED", "AUTO_ALLOW", "AUTO_DENY"
    val detail: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "file_backups",
    indices = [Index("projectId"), Index("relativePath")],
)
data class FileBackupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val relativePath: String,
    val previousContent: String,
    val newContent: String,
    val reason: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "terminal_history")
data class TerminalHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val command: String,
    val output: String,
    val exitCode: Int,
    val durationMs: Long,
    val createdAt: Long = System.currentTimeMillis(),
)
