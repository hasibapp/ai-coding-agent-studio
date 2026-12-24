package com.example.core.opencode

data class OpenCodeSession(
    val id: String,
    val title: String = "",
    val directory: String = "",
    val updated: Long = 0L,
)

data class OpenCodeServerStatus(
    val healthy: Boolean,
    val message: String,
    val version: String? = null,
)

data class OpenCodeRuntimeState(
    val running: Boolean = false,
    val port: Int = 4096,
    val baseUrl: String = "http://127.0.0.1:4096",
    val message: String = "Stopped",
)
