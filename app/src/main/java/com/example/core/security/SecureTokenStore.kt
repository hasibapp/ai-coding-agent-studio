package com.example.core.security

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Stores Browser MCP auth tokens, ports, and OpenCode connection credentials.
 * All secrets are encrypted at rest via Android Keystore AES-256-GCM ([KeystoreCipher]).
 * Token comparison uses constant-time equality ([MessageDigest.isEqual]) to avoid timing leaks.
 */
class SecureTokenStore(
    private val context: Context,
    private val cipher: KeystoreCipher,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun getOrCreateMcpToken(): String {
        val encrypted = prefs.getString(KEY_MCP_TOKEN_ENC, null)
        if (!encrypted.isNullOrBlank()) {
            val decrypted = cipher.decrypt(encrypted)
            if (decrypted.length >= 32) return decrypted
        }
        return regenerateMcpToken()
    }

    @Synchronized
    fun regenerateMcpToken(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        prefs.edit().putString(KEY_MCP_TOKEN_ENC, cipher.encrypt(hex)).apply()
        return hex
    }

    fun getMcpPort(): Int = prefs.getInt(KEY_MCP_PORT, DEFAULT_MCP_PORT).coerceIn(1024, 65535)

    fun setMcpPort(port: Int) {
        prefs.edit().putInt(KEY_MCP_PORT, port.coerceIn(1024, 65535)).apply()
    }

    fun getOpenCodeMode(): String = prefs.getString(KEY_OPENCODE_MODE, MODE_REMOTE) ?: MODE_REMOTE

    fun setOpenCodeMode(mode: String) {
        prefs.edit().putString(KEY_OPENCODE_MODE, mode).apply()
    }

    fun getOpenCodeBaseUrl(): String =
        prefs.getString(KEY_OPENCODE_URL, DEFAULT_OPENCODE_URL) ?: DEFAULT_OPENCODE_URL

    fun setOpenCodeBaseUrl(url: String) {
        prefs.edit().putString(KEY_OPENCODE_URL, url.trim()).apply()
    }

    fun getOpenCodePort(): Int = prefs.getInt(KEY_OPENCODE_PORT, DEFAULT_OPENCODE_PORT).coerceIn(1024, 65535)

    fun setOpenCodePort(port: Int) {
        prefs.edit().putInt(KEY_OPENCODE_PORT, port.coerceIn(1024, 65535)).apply()
    }

    fun getOpenCodeAuthHeader(): String {
        val enc = prefs.getString(KEY_OPENCODE_AUTH_ENC, null) ?: return ""
        return cipher.decrypt(enc)
    }

    fun setOpenCodeAuthHeader(headerValue: String) {
        val clean = headerValue.trim()
        if (clean.isEmpty()) {
            prefs.edit().remove(KEY_OPENCODE_AUTH_ENC).apply()
        } else {
            prefs.edit().putString(KEY_OPENCODE_AUTH_ENC, cipher.encrypt(clean)).apply()
        }
    }

    fun getOpenCodeTimeoutSeconds(): Int = prefs.getInt(KEY_OPENCODE_TIMEOUT, 90).coerceIn(0, 3600)

    fun setOpenCodeTimeoutSeconds(seconds: Int) {
        prefs.edit().putInt(KEY_OPENCODE_TIMEOUT, seconds.coerceIn(0, 3600)).apply()
    }

    companion object {
        private const val PREFS_NAME = "forgeagent_secure_tokens"
        private const val KEY_MCP_TOKEN_ENC = "mcp_token_enc"
        private const val KEY_MCP_PORT = "mcp_port"
        private const val KEY_OPENCODE_MODE = "opencode_mode"
        private const val KEY_OPENCODE_URL = "opencode_url"
        private const val KEY_OPENCODE_PORT = "opencode_port"
        private const val KEY_OPENCODE_AUTH_ENC = "opencode_auth_enc"
        private const val KEY_OPENCODE_TIMEOUT = "opencode_timeout_s"

        const val DEFAULT_MCP_PORT = 8867
        const val DEFAULT_OPENCODE_PORT = 4096
        const val DEFAULT_OPENCODE_URL = "http://127.0.0.1:4096"
        const val MODE_REMOTE = "REMOTE"
        const val MODE_ON_DEVICE = "ON_DEVICE"

        fun constantTimeEquals(a: String, b: String): Boolean {
            if (a.isEmpty() || b.isEmpty()) return false
            return MessageDigest.isEqual(
                a.toByteArray(Charsets.UTF_8),
                b.toByteArray(Charsets.UTF_8),
            )
        }

        fun redactToken(input: String, token: String): String {
            var out = PromptGuard.redactSecrets(input)
            if (token.length >= 6) out = out.replace(token, "[REDACTED_TOKEN]")
            return out
        }

        fun maskToken(token: String): String = when {
            token.isBlank() -> "Not generated"
            token.length <= 12 -> "••••••••"
            else -> "${token.take(6)}••••••${token.takeLast(6)}"
        }
    }
}
