# ForgeAgent

**ForgeAgent** is a modern Android AI Coding Agent built with **Kotlin**, **Jetpack Compose + Material 3**, **Room**, **DataStore**, **OkHttp**, and **Android Keystore** encryption.

## Key Capabilities
- **AI Chat**: Multi-session streaming chat, markdown rendering, syntax-highlighted code blocks, copy code/text, edit & resend, regenerate, stop generation, file attachments, and project-aware context.
- **Autonomous Agent Workspace**: Multi-step tool-calling loop with specialist roles (`Planner`, `Coder`, `Debugger`, `Reviewer`, `File Manager`), pause/resume/cancel controls, iteration limits, context compression, tool result caching, and delegation.
- **Custom BYOK API System**: Multiple configurable profiles supporting OpenAI-compatible Chat Completions (OpenAI, OpenRouter, Groq, local Ollama), Google Gemini REST API (`x-goog-api-key` header), and custom adapters with live connection testing. Keys are encrypted on-device with AES-256-GCM via Android Keystore.
- **Real Tool Handlers**: `list_files`, `read_file`, `write_file`, `edit_file`, `search_files`, `create_directory`, `rename_file`, `delete_file`, `analyze_project`, `detect_errors`, `run_command`, and `delegate_agent`.
- **Project Workspace & File Manager**: Create/open/rename/delete projects, project instructions & memory, Storage Access Framework file import, safe ZIP import/export (zip-slip protected), and full-text code search.
- **Code Editor & Diff Viewer**: Multi-tab editing, syntax highlighting, line numbers, undo/redo, find & replace, basic formatting, unsaved indicator, LCS diff comparison, automatic local backups before edits/deletes, restore previous versions, and AI quick actions (Explain, Review, Refactor, Debug, Unit Tests, Docs, Optimize).
- **Restricted Sandbox Terminal**: Allowlisted workspace inspection commands (`ls`, `tree`, `cat`, `head`, `tail`, `wc`, `find`, `grep`, `stat`, `mkdir`, `touch`, `pwd`, `echo`, `date`, `help`, `clear`) strictly confined to the project folder with user approval and timeout enforcement.
- **Permission Manager & Audit Log**: Configurable policies (`Always Ask`, `Allow`, `Deny`) for Read, Create, Modify, Delete, Shell, and Network operations, interactive approval dialogs with diff preview, and persistent Room audit logging.

## Architecture
- `core/common` — UI state, LCS `TextDiff`, `MarkdownParser`, `SyntaxHighlighter`
- `core/security` — `KeystoreCipher` (AES-256-GCM), `PathValidator`, `PromptGuard`
- `core/storage` — `WorkspaceStorage` (isolated project IO, ZIP/SAF, encoding detection)
- `core/database` — Room database (`AppDatabase`, Entities, DAOs)
- `core/preferences` — DataStore Preferences
- `core/network` — `OpenAiCompatibleClient`, `GeminiRestClient`, `AiClientRouter`
- `core/permissions` — `PermissionManager`
- `core/terminal` — `RestrictedTerminalRunner`
- `core/tools` — `ToolRegistry`, `ToolDispatcher`
- `core/agent` — `AgentEngine`, `AgentRole`
- `di` — `AppContainer`
- `ui/` — Compose theme, reusable components, ViewModels, and all 10 screens

## Building & Testing
```bash
./gradlew assembleDebug
./gradlew :app:testDebugUnitTest
```
