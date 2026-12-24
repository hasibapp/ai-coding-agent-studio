package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.CodeTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "forgeagent_prefs")

enum class AutonomyLevel {
    SUPERVISED, // Ask before every write/delete/shell
    BALANCED,   // Auto-read, ask before modify/delete/shell
    AUTONOMOUS, // Follow configured permission rules up to max iterations
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val codeTheme: CodeTheme = CodeTheme.OBSIDIAN,
    val editorFontSizeSp: Int = 13,
    val autoIndent: Boolean = true,
    val wordWrap: Boolean = false,
    val showLineNumbers: Boolean = true,
    val maxAgentIterations: Int = 12,
    val terminalTimeoutSeconds: Int = 15,
    val autonomyLevel: AutonomyLevel = AutonomyLevel.BALANCED,
    val customSystemPrompt: String = "",
    val activeProjectId: Long = -1L,
    val activeChatSessionId: Long = -1L,
    val remoteRunnerUrl: String = "",
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CODE_THEME = stringPreferencesKey("code_theme")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size")
        val AUTO_INDENT = booleanPreferencesKey("auto_indent")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val SHOW_LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val MAX_ITERATIONS = intPreferencesKey("max_iterations")
        val TERMINAL_TIMEOUT = intPreferencesKey("terminal_timeout")
        val AUTONOMY_LEVEL = stringPreferencesKey("autonomy_level")
        val CUSTOM_SYSTEM_PROMPT = stringPreferencesKey("custom_system_prompt")
        val ACTIVE_PROJECT_ID = longPreferencesKey("active_project_id")
        val ACTIVE_CHAT_SESSION_ID = longPreferencesKey("active_chat_session_id")
        val REMOTE_RUNNER_URL = stringPreferencesKey("remote_runner_url")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
            codeTheme = prefs[Keys.CODE_THEME]?.let { runCatching { CodeTheme.valueOf(it) }.getOrNull() } ?: CodeTheme.OBSIDIAN,
            editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 13,
            autoIndent = prefs[Keys.AUTO_INDENT] ?: true,
            wordWrap = prefs[Keys.WORD_WRAP] ?: false,
            showLineNumbers = prefs[Keys.SHOW_LINE_NUMBERS] ?: true,
            maxAgentIterations = prefs[Keys.MAX_ITERATIONS] ?: 12,
            terminalTimeoutSeconds = prefs[Keys.TERMINAL_TIMEOUT] ?: 15,
            autonomyLevel = prefs[Keys.AUTONOMY_LEVEL]?.let { runCatching { AutonomyLevel.valueOf(it) }.getOrNull() } ?: AutonomyLevel.BALANCED,
            customSystemPrompt = prefs[Keys.CUSTOM_SYSTEM_PROMPT] ?: "",
            activeProjectId = prefs[Keys.ACTIVE_PROJECT_ID] ?: -1L,
            activeChatSessionId = prefs[Keys.ACTIVE_CHAT_SESSION_ID] ?: -1L,
            remoteRunnerUrl = prefs[Keys.REMOTE_RUNNER_URL] ?: "",
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setCodeTheme(theme: CodeTheme) = context.dataStore.edit { it[Keys.CODE_THEME] = theme.name }
    suspend fun setEditorFontSize(sizeSp: Int) = context.dataStore.edit { it[Keys.EDITOR_FONT_SIZE] = sizeSp.coerceIn(10, 24) }
    suspend fun setAutoIndent(enabled: Boolean) = context.dataStore.edit { it[Keys.AUTO_INDENT] = enabled }
    suspend fun setWordWrap(enabled: Boolean) = context.dataStore.edit { it[Keys.WORD_WRAP] = enabled }
    suspend fun setShowLineNumbers(enabled: Boolean) = context.dataStore.edit { it[Keys.SHOW_LINE_NUMBERS] = enabled }
    suspend fun setMaxAgentIterations(value: Int) = context.dataStore.edit { it[Keys.MAX_ITERATIONS] = value.coerceIn(1, 30) }
    suspend fun setTerminalTimeout(seconds: Int) = context.dataStore.edit { it[Keys.TERMINAL_TIMEOUT] = seconds.coerceIn(5, 120) }
    suspend fun setAutonomyLevel(level: AutonomyLevel) = context.dataStore.edit { it[Keys.AUTONOMY_LEVEL] = level.name }
    suspend fun setCustomSystemPrompt(prompt: String) = context.dataStore.edit { it[Keys.CUSTOM_SYSTEM_PROMPT] = prompt }
    suspend fun setActiveProjectId(id: Long) = context.dataStore.edit { it[Keys.ACTIVE_PROJECT_ID] = id }
    suspend fun setActiveChatSessionId(id: Long) = context.dataStore.edit { it[Keys.ACTIVE_CHAT_SESSION_ID] = id }
    suspend fun setRemoteRunnerUrl(url: String) = context.dataStore.edit { it[Keys.REMOTE_RUNNER_URL] = url.trim() }
}
