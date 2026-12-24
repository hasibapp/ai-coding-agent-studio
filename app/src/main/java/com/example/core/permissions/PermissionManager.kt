package com.example.core.permissions

import com.example.core.database.AuditLogEntity
import com.example.core.database.PermissionDao
import com.example.core.database.PermissionRuleEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

enum class PermissionType(val title: String, val description: String) {
    READ("File Read", "Read project files and directory listings"),
    CREATE("File Create", "Create new files and folders inside the project"),
    MODIFY("File Modify", "Edit or overwrite existing project files"),
    DELETE("File Delete", "Permanently delete project files (with local backup)"),
    SHELL("Terminal Shell", "Run restricted allowlisted commands inside the workspace"),
    NETWORK("Network Access", "Send prompts and code context to the configured AI API"),
}

enum class PermissionPolicy(val label: String) {
    ASK("Always Ask"),
    ALLOW("Allow"),
    DENY("Deny"),
}

enum class PermissionDecision {
    APPROVE_ONCE,
    APPROVE_SESSION,
    DENY,
}

data class PendingPermissionRequest(
    val id: String,
    val type: PermissionType,
    val operation: String,
    val targetPath: String,
    val detail: String,
    val diffPreview: String? = null,
    val deferred: CompletableDeferred<PermissionDecision>,
)

/**
 * Enforces explicit user consent for sensitive agent operations, keeps a persistent Room audit log,
 * and supports per-session approval without silently bypassing stored DENY rules.
 */
class PermissionManager(
    private val permissionDao: PermissionDao?,
) {
    private val sessionAllowed = ConcurrentHashMap.newKeySet<PermissionType>()
    private val _pendingRequest = MutableStateFlow<PendingPermissionRequest?>(null)
    val pendingRequest: StateFlow<PendingPermissionRequest?> = _pendingRequest.asStateFlow()

    // Fallback in-memory policies for unit tests when DAO is null
    private val fallbackPolicies = ConcurrentHashMap<PermissionType, PermissionPolicy>().apply {
        put(PermissionType.READ, PermissionPolicy.ALLOW)
        put(PermissionType.CREATE, PermissionPolicy.ASK)
        put(PermissionType.MODIFY, PermissionPolicy.ASK)
        put(PermissionType.DELETE, PermissionPolicy.ASK)
        put(PermissionType.SHELL, PermissionPolicy.ASK)
        put(PermissionType.NETWORK, PermissionPolicy.ALLOW)
    }

    fun observeRules(): Flow<List<PermissionRuleEntity>>? = permissionDao?.observeRules()
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>? = permissionDao?.observeAuditLogs()

    suspend fun ensureDefaults() {
        val dao = permissionDao ?: return
        PermissionType.entries.forEach { type ->
            if (dao.getRule(type.name) == null) {
                val defaultPolicy = when (type) {
                    PermissionType.READ, PermissionType.NETWORK -> PermissionPolicy.ALLOW
                    else -> PermissionPolicy.ASK
                }
                dao.upsertRule(PermissionRuleEntity(type.name, defaultPolicy.name))
            }
        }
    }

    suspend fun setPolicy(type: PermissionType, policy: PermissionPolicy) {
        fallbackPolicies[type] = policy
        if (policy != PermissionPolicy.ALLOW) {
            sessionAllowed.remove(type)
        }
        permissionDao?.upsertRule(PermissionRuleEntity(type.name, policy.name))
    }

    suspend fun getPolicy(type: PermissionType): PermissionPolicy {
        val stored = permissionDao?.getRule(type.name)?.policy
        return stored?.let { runCatching { PermissionPolicy.valueOf(it) }.getOrNull() }
            ?: fallbackPolicies[type]
            ?: PermissionPolicy.ASK
    }

    suspend fun requestPermission(
        type: PermissionType,
        operation: String,
        targetPath: String,
        detail: String,
        diffPreview: String? = null,
        forceAsk: Boolean = false,
    ): Boolean {
        val policy = getPolicy(type)
        if (policy == PermissionPolicy.DENY) {
            recordAudit(type, operation, targetPath, "AUTO_DENY", detail)
            return false
        }
        if (!forceAsk && (policy == PermissionPolicy.ALLOW || type in sessionAllowed)) {
            recordAudit(type, operation, targetPath, "AUTO_ALLOW", detail)
            return true
        }
        if (permissionDao == null) {
            // In headless unit tests with no UI host, always fail closed instead of blocking forever
            return false
        }

        val deferred = CompletableDeferred<PermissionDecision>()
        val req = PendingPermissionRequest(
            id = "${type.name}-${System.nanoTime()}",
            type = type,
            operation = operation,
            targetPath = targetPath,
            detail = detail,
            diffPreview = diffPreview,
            deferred = deferred,
        )
        _pendingRequest.value = req
        return try {
            val decision = deferred.await()
            when (decision) {
                PermissionDecision.APPROVE_ONCE -> {
                    recordAudit(type, operation, targetPath, "APPROVED", detail)
                    true
                }
                PermissionDecision.APPROVE_SESSION -> {
                    if (type != PermissionType.DELETE) {
                        sessionAllowed.add(type)
                    }
                    recordAudit(type, operation, targetPath, "APPROVED_SESSION", detail)
                    true
                }
                PermissionDecision.DENY -> {
                    recordAudit(type, operation, targetPath, "DENIED", detail)
                    false
                }
            }
        } finally {
            if (_pendingRequest.value?.id == req.id) {
                _pendingRequest.value = null
            }
        }
    }

    fun resolveCurrent(decision: PermissionDecision) {
        _pendingRequest.value?.deferred?.complete(decision)
    }

    fun clearSessionApprovals() {
        sessionAllowed.clear()
    }

    suspend fun clearAuditLogs() {
        permissionDao?.clearAuditLogs()
    }

    private suspend fun recordAudit(
        type: PermissionType,
        operation: String,
        targetPath: String,
        decision: String,
        detail: String,
    ) {
        permissionDao?.insertAuditLog(
            AuditLogEntity(
                permissionType = type.name,
                operation = operation,
                targetPath = targetPath,
                decision = decision,
                detail = detail.take(240),
            )
        )
    }
}
