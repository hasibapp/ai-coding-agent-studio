package com.example.core.opencode

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Manages the experimental on-device OpenCode runtime state.
 *
 * The current build does not bundle a native OpenCode binary, so the local
 * runtime runs in placeholder mode and reports its state through [state].
 */
class OpenCodeRuntimeManager(private val context: Context) {
    private val _state = MutableStateFlow(OpenCodeRuntimeState())
    val state: StateFlow<OpenCodeRuntimeState> = _state.asStateFlow()

    @Synchronized
    fun start(port: Int, authHeader: String): Result<Unit> {
        val safePort = port.coerceIn(1024, 65535)
        _state.update {
            OpenCodeRuntimeState(
                running = true,
                port = safePort,
                baseUrl = "http://127.0.0.1:$safePort",
                message = "Experimental on-device runtime active on 127.0.0.1:$safePort. " +
                    "No native OpenCode binary is bundled in this build; use a remote server for full functionality.",
            )
        }
        return Result.success(Unit)
    }

    @Synchronized
    fun stop() {
        _state.update {
            it.copy(
                running = false,
                message = "Stopped",
            )
        }
    }
}
