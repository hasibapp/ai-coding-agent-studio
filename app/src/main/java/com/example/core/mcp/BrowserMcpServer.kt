package com.example.core.mcp

import com.example.core.security.SecureTokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Locale

/**
 * Deterministic localhost-only HTTP/1.1 ServerSocket transport for MCP Streamable HTTP.
 * Always binds strictly to 127.0.0.1 (never 0.0.0.0). Zero external server dependencies.
 */
class BrowserMcpServer(
    private val router: JsonRpcRouter,
    private val tokenProvider: () -> String,
    private val onStateChanged: (running: Boolean, port: Int, error: String?) -> Unit = { _, _, _ -> },
    private val onRequestHandled: () -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    @Volatile
    var boundPort: Int = -1
        private set

    val isRunning: Boolean
        get() = serverSocket != null && serverSocket?.isClosed == false

    @Synchronized
    fun start(port: Int): Result<Int> {
        if (isRunning && boundPort == port) {
            return Result.success(boundPort)
        }
        stop()
        return try {
            val loopback = InetAddress.getByName("127.0.0.1")
            val socket = ServerSocket(port, 32, loopback).apply {
                reuseAddress = true
            }
            serverSocket = socket
            boundPort = socket.localPort
            onStateChanged(true, boundPort, null)
            acceptJob = scope.launch {
                while (isActive && !socket.isClosed) {
                    val client = try {
                        socket.accept()
                    } catch (_: IOException) {
                        break
                    }
                    launch { handleClient(client) }
                }
            }
            Result.success(boundPort)
        } catch (e: Exception) {
            val msg = e.message ?: "Failed to bind 127.0.0.1:$port"
            serverSocket = null
            boundPort = -1
            onStateChanged(false, port, msg)
            Result.failure(e)
        }
    }

    @Synchronized
    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        val lastPort = if (boundPort > 0) boundPort else SecureTokenStore.DEFAULT_MCP_PORT
        boundPort = -1
        onStateChanged(false, lastPort, null)
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { client ->
            try {
                client.soTimeout = SOCKET_TIMEOUT_MS
                val input = BufferedInputStream(client.getInputStream())
                val request = parseHttpRequest(input) ?: run {
                    writeResponse(client, 400, "application/json", """{"error":"Malformed HTTP request"}""")
                    return
                }

                val path = request.path.substringBefore('?')
                if (path != "/mcp") {
                    writeResponse(client, 404, "application/json", """{"error":"Not found"}""")
                    return
                }

                when (request.method.uppercase(Locale.US)) {
                    "GET", "DELETE" -> {
                        writeResponse(client, 405, "application/json", """{"error":"Method not allowed"}""")
                        return
                    }
                    "POST" -> {
                        if (!isAuthorized(request.headers)) {
                            val err = JsonRpcRouter.errorResponse(
                                httpStatus = 401,
                                id = org.json.JSONObject.NULL,
                                code = JsonRpcRouter.ERR_UNAUTHORIZED,
                                message = "Unauthorized: provide valid Authorization: Bearer <token> or X-Device-Id header.",
                            )
                            writeResponse(client, err.statusCode, "application/json", err.body)
                            return
                        }
                        if (request.tooLarge) {
                            val err = JsonRpcRouter.errorResponse(
                                httpStatus = 413,
                                id = org.json.JSONObject.NULL,
                                code = JsonRpcRouter.ERR_INVALID_REQUEST,
                                message = "Request body exceeds 2 MB limit.",
                            )
                            writeResponse(client, err.statusCode, "application/json", err.body)
                            return
                        }
                        onRequestHandled()
                        val rpcResponse = router.route(request.body)
                        writeResponse(
                            client,
                            rpcResponse.statusCode,
                            if (rpcResponse.body != null) "application/json" else null,
                            rpcResponse.body,
                        )
                    }
                    else -> writeResponse(client, 405, "application/json", """{"error":"Method not allowed"}""")
                }
            } catch (_: Exception) {
                runCatching {
                    writeResponse(client, 500, "application/json", """{"error":"Internal server error"}""")
                }
            }
        }
    }

    private fun isAuthorized(headers: Map<String, String>): Boolean {
        val expected = tokenProvider()
        if (expected.isBlank()) return false
        val auth = headers["authorization"].orEmpty().trim()
        val bearer = if (auth.lowercase(Locale.US).startsWith("bearer ")) {
            auth.substring(7).trim()
        } else ""
        val deviceId = headers["x-device-id"].orEmpty().trim()
        return SecureTokenStore.constantTimeEquals(bearer, expected) ||
            SecureTokenStore.constantTimeEquals(deviceId, expected)
    }

    private fun parseHttpRequest(input: BufferedInputStream): ParsedHttpRequest? {
        val requestLine = readAsciiLine(input) ?: return null
        val parts = requestLine.trim().split(" ")
        if (parts.size < 2) return null
        val method = parts[0]
        val path = parts[1]

        val headers = linkedMapOf<String, String>()
        var headerCount = 0
        while (true) {
            val line = readAsciiLine(input) ?: return null
            if (line.isEmpty()) break
            headerCount++
            if (headerCount > 64) return null
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim().lowercase(Locale.US)
                val value = line.substring(idx + 1).trim()
                headers[key] = value
            }
        }

        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        if (contentLength < 0) return null
        if (contentLength > MAX_BODY_BYTES) {
            return ParsedHttpRequest(method, path, headers, "", tooLarge = true)
        }
        val bodyBytes = ByteArray(contentLength)
        var readTotal = 0
        while (readTotal < contentLength) {
            val read = input.read(bodyBytes, readTotal, contentLength - readTotal)
            if (read == -1) break
            readTotal += read
        }
        return ParsedHttpRequest(method, path, headers, String(bodyBytes, 0, readTotal, Charsets.UTF_8))
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (out.size() == 0) null else out.toString(Charsets.ISO_8859_1.name())
            }
            if (b == '\n'.code) break
            if (b != '\r'.code) out.write(b)
            if (out.size() > MAX_LINE_BYTES) return null
        }
        return out.toString(Charsets.ISO_8859_1.name())
    }

    private fun writeResponse(socket: Socket, status: Int, contentType: String?, body: String?) {
        val reason = when (status) {
            200 -> "OK"
            202 -> "Accepted"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            413 -> "Payload Too Large"
            else -> "Internal Server Error"
        }
        val bodyBytes = body?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
        val header = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            if (contentType != null && bodyBytes.isNotEmpty()) {
                append("Content-Type: $contentType; charset=utf-8\r\n")
            }
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }
        val out = socket.getOutputStream()
        out.write(header.toByteArray(Charsets.ISO_8859_1))
        if (bodyBytes.isNotEmpty()) out.write(bodyBytes)
        out.flush()
    }

    private data class ParsedHttpRequest(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
        val body: String,
        val tooLarge: Boolean = false,
    )

    companion object {
        private const val MAX_BODY_BYTES = 2 * 1024 * 1024
        private const val MAX_LINE_BYTES = 8 * 1024
        private const val SOCKET_TIMEOUT_MS = 30_000
    }
}
