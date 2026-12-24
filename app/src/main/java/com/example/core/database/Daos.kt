package com.example.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY lastOpenedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Delete
    suspend fun delete(project: ProjectEntity)

    @Query("UPDATE projects SET lastOpenedAt = :timestamp WHERE id = :id")
    suspend fun touch(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun count(): Int
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_sessions ORDER BY updatedAt DESC")
    fun observeSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE id = :id LIMIT 1")
    suspend fun getSession(id: Long): ChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChatSessionEntity): Long

    @Update
    suspend fun updateSession(session: ChatSessionEntity)

    @Query("DELETE FROM chat_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC, id ASC")
    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC, id ASC")
    suspend fun getMessages(sessionId: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Update
    suspend fun updateMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: Long)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId AND id > :afterId")
    suspend fun deleteMessagesAfter(sessionId: Long, afterId: Long)

    @Query("DELETE FROM chat_sessions")
    suspend fun clearAllSessions()
}

@Dao
interface ApiProfileDao {
    @Query("SELECT * FROM api_profiles ORDER BY isActive DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ApiProfileEntity>>

    @Query("SELECT * FROM api_profiles WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<ApiProfileEntity?>

    @Query("SELECT * FROM api_profiles WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): ApiProfileEntity?

    @Query("SELECT * FROM api_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ApiProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: ApiProfileEntity): Long

    @Update
    suspend fun update(profile: ApiProfileEntity)

    @Query("DELETE FROM api_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE api_profiles SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END")
    suspend fun setActive(activeId: Long)
}

@Dao
interface AgentDao {
    @Query("SELECT * FROM agent_runs ORDER BY startedAt DESC")
    fun observeRuns(): Flow<List<AgentRunEntity>>

    @Query("SELECT * FROM agent_runs WHERE id = :id LIMIT 1")
    suspend fun getRun(id: Long): AgentRunEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRun(run: AgentRunEntity): Long

    @Update
    suspend fun updateRun(run: AgentRunEntity)

    @Query("DELETE FROM agent_runs")
    suspend fun clearRuns()

    @Query("SELECT * FROM tool_logs ORDER BY createdAt DESC LIMIT 250")
    fun observeRecentToolLogs(): Flow<List<ToolLogEntity>>

    @Query("SELECT * FROM tool_logs WHERE runId = :runId ORDER BY createdAt ASC, id ASC")
    fun observeToolLogsForRun(runId: Long): Flow<List<ToolLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertToolLog(log: ToolLogEntity): Long

    @Query("DELETE FROM tool_logs")
    suspend fun clearToolLogs()
}

@Dao
interface PermissionDao {
    @Query("SELECT * FROM permission_rules ORDER BY permissionType ASC")
    fun observeRules(): Flow<List<PermissionRuleEntity>>

    @Query("SELECT * FROM permission_rules WHERE permissionType = :type LIMIT 1")
    suspend fun getRule(type: String): PermissionRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: PermissionRuleEntity)

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 250")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("DELETE FROM audit_logs")
    suspend fun clearAuditLogs()
}

@Dao
interface BackupDao {
    @Query("SELECT * FROM file_backups WHERE projectId = :projectId AND relativePath = :path ORDER BY createdAt DESC LIMIT 30")
    fun observeForFile(projectId: Long, path: String): Flow<List<FileBackupEntity>>

    @Query("SELECT * FROM file_backups WHERE projectId = :projectId ORDER BY createdAt DESC LIMIT 50")
    fun observeForProject(projectId: Long): Flow<List<FileBackupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(backup: FileBackupEntity): Long

    @Query("DELETE FROM file_backups WHERE projectId = :projectId")
    suspend fun deleteForProject(projectId: Long)
}

@Dao
interface TerminalDao {
    @Query("SELECT * FROM terminal_history ORDER BY createdAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<TerminalHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: TerminalHistoryEntity): Long

    @Query("DELETE FROM terminal_history")
    suspend fun clear()
}
