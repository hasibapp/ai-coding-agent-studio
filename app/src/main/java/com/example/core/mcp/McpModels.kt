package com.example.core.mcp

import org.json.JSONArray
import org.json.JSONObject

data class BrowserMcpState(
    val running: Boolean = false,
    val port: Int = 8867,
    val tokenMasked: String = "",
    val browserAttached: Boolean = false,
    val currentUrl: String = "",
    val lastError: String? = null,
    val requestCount: Long = 0L,
)

data class BrowserToolResult(
    val text: String,
    val isError: Boolean = false,
    val imageBase64Png: String? = null,
) {
    fun toMcpResultJson(): JSONObject {
        val content = JSONArray()
        content.put(JSONObject().put("type", "text").put("text", text))
        if (!imageBase64Png.isNullOrBlank()) {
            content.put(
                JSONObject()
                    .put("type", "image")
                    .put("data", imageBase64Png)
                    .put("mimeType", "image/png")
            )
        }
        return JSONObject()
            .put("content", content)
            .put("isError", isError)
    }
}

interface BrowserToolHandler {
    fun isReady(): Boolean
    suspend fun openUrl(url: String): BrowserToolResult
    suspend fun readPage(maxChars: Int): BrowserToolResult
    suspend fun click(selector: String?, elementId: String?, x: Double?, y: Double?): BrowserToolResult
    suspend fun typeText(selector: String?, elementId: String?, text: String, submit: Boolean): BrowserToolResult
    suspend fun scroll(direction: String, amount: Int): BrowserToolResult
    suspend fun goBack(): BrowserToolResult
    suspend fun waitFor(ms: Long?, selector: String?): BrowserToolResult
    suspend fun screenshot(fullPage: Boolean): BrowserToolResult
    suspend fun evalJs(script: String): BrowserToolResult
}

object BrowserUrlValidator {
    fun validate(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("URL cannot be empty."))
        val lower = trimmed.lowercase()
        if (lower == "about:blank") return Result.success("about:blank")

        val blockedSchemes = listOf("javascript:", "file:", "content:", "intent:", "data:", "vbscript:", "blob:")
        if (blockedSchemes.any { lower.startsWith(it) }) {
            return Result.failure(IllegalArgumentException("Blocked URL scheme. Only http://, https://, and about:blank are allowed."))
        }
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Unsupported URL scheme. URL must begin with http:// or https://."))
        }
        return Result.success(trimmed)
    }

    fun isSafeNavigationUrl(rawUrl: String): Boolean = validate(rawUrl).isSuccess
}

object BrowserToolSchemas {
    fun buildToolsArray(): JSONArray = JSONArray().apply {
        put(
            tool(
                name = "browser_open",
                description = "Load an http:// or https:// URL (or about:blank) in the in-app Android WebView and wait until loaded.",
                properties = JSONObject().put("url", prop("string", "Target URL to load.")),
                required = listOf("url"),
            )
        )
        put(
            tool(
                name = "browser_read_page",
                description = "Read the current page title, URL, readable text, links, inputs (never password values), buttons, and forms. Assigns data-aiagent-id attributes for clicking/typing.",
                properties = JSONObject().put(
                    "max_chars",
                    JSONObject()
                        .put("type", "integer")
                        .put("description", "Max text characters to return (default 12000, max 60000).")
                        .put("minimum", 500)
                        .put("maximum", 60000),
                ),
            )
        )
        put(
            tool(
                name = "browser_click",
                description = "Click an element by CSS selector, data-aiagent-id (element_id), or viewport CSS coordinates (x, y).",
                properties = JSONObject()
                    .put("selector", prop("string", "CSS selector to click."))
                    .put("element_id", prop("string", "data-aiagent-id returned by browser_read_page."))
                    .put("x", prop("number", "Viewport X coordinate in CSS pixels."))
                    .put("y", prop("number", "Viewport Y coordinate in CSS pixels.")),
            )
        )
        put(
            tool(
                name = "browser_type",
                description = "Focus an input/textarea by selector or element_id, enter text, fire input/change events, and optionally submit.",
                properties = JSONObject()
                    .put("selector", prop("string", "CSS selector for input element."))
                    .put("element_id", prop("string", "data-aiagent-id returned by browser_read_page."))
                    .put("text", prop("string", "Text to type into the field."))
                    .put("submit", prop("boolean", "Submit the enclosing form or send Enter after typing.")),
                required = listOf("text"),
            )
        )
        put(
            tool(
                name = "browser_scroll",
                description = "Scroll the current WebView page up or down by pixels.",
                properties = JSONObject()
                    .put("direction", JSONObject().put("type", "string").put("enum", JSONArray(listOf("up", "down"))).put("description", "Scroll direction."))
                    .put("amount", JSONObject().put("type", "integer").put("description", "Pixels to scroll (default 600).")),
                required = listOf("direction"),
            )
        )
        put(
            tool(
                name = "browser_back",
                description = "Navigate back in WebView history if available.",
                properties = JSONObject(),
            )
        )
        put(
            tool(
                name = "browser_wait",
                description = "Wait for a duration in milliseconds (0..15000) or until a CSS selector appears.",
                properties = JSONObject()
                    .put("ms", JSONObject().put("type", "integer").put("minimum", 0).put("maximum", 15000).put("description", "Milliseconds to wait."))
                    .put("selector", prop("string", "CSS selector to wait for (max 15s).")),
            )
        )
        put(
            tool(
                name = "browser_screenshot",
                description = "Capture the visible WebView viewport as a downscaled PNG (max 1280px wide) encoded as base64.",
                properties = JSONObject()
                    .put("full_page", prop("boolean", "Optional hint (captures visible viewport in this version).")),
            )
        )
        put(
            tool(
                name = "browser_eval_js",
                description = "Evaluate utility JavaScript in the current page and return the string/JSON result (untrusted data).",
                properties = JSONObject()
                    .put("script", prop("string", "JavaScript expression or snippet to evaluate.")),
                required = listOf("script"),
            )
        )
    }

    private fun tool(
        name: String,
        description: String,
        properties: JSONObject,
        required: List<String> = emptyList(),
    ): JSONObject {
        val schema = JSONObject()
            .put("type", "object")
            .put("properties", properties)
            .put("additionalProperties", false)
        if (required.isNotEmpty()) {
            schema.put("required", JSONArray(required))
        }
        return JSONObject()
            .put("name", name)
            .put("description", description)
            .put("inputSchema", schema)
    }

    private fun prop(type: String, description: String): JSONObject =
        JSONObject().put("type", type).put("description", description)
}
