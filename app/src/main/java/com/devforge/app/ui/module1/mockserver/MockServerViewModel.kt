package com.devforge.app.ui.module1.mockserver

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class CapturedHttpRequest(
    val id: Long,
    val method: String,
    val path: String,
    val remoteAddress: String,
    val headers: String,
    val body: String,
    val timestamp: String
)

data class MockServerUiState(
    val isRunning: Boolean = false,
    val portText: String = "8080",
    val routePath: String = "/api/mock",
    val statusCodeText: String = "200",
    val contentType: String = "application/json",
    val responseBody: String = "{\n  \"status\": \"ok\",\n  \"source\": \"DevForge Mock Server\",\n  \"timestamp\": 1700000000\n}",
    val customHeadersText: String = "X-Mock-Engine: DevForge-ServerSocket",
    val logs: List<CapturedHttpRequest> = emptyList(),
    val error: String? = null,
    val selfTestStatus: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class MockServerViewModel @Inject constructor(
    private val okHttpClient: OkHttpClient,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(MockServerUiState())
    val uiState: StateFlow<MockServerUiState> = _uiState.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var requestCounter = 0L

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.MOCK_HTTP_SERVER)
        if (staged != null) {
            applyPipePayload(staged)
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        _uiState.update {
            it.copy(
                responseBody = payload.data,
                contentType = if (payload.mimeType == PipePayload.MIME_JSON) "application/json" else "text/plain",
                error = null
            )
        }
    }

    fun setPortText(port: String) = _uiState.update { it.copy(portText = port.filter { c -> c.isDigit() }, error = null) }
    fun setRoutePath(path: String) = _uiState.update { it.copy(routePath = path) }
    fun setStatusCodeText(code: String) = _uiState.update { it.copy(statusCodeText = code.filter { c -> c.isDigit() }) }
    fun setContentType(type: String) = _uiState.update { it.copy(contentType = type) }
    fun setResponseBody(body: String) = _uiState.update { it.copy(responseBody = body) }
    fun setCustomHeadersText(headers: String) = _uiState.update { it.copy(customHeadersText = headers) }
    fun clearLogs() = _uiState.update { it.copy(logs = emptyList()) }

    fun toggleServer() {
        if (_uiState.value.isRunning) {
            stopServer()
        } else {
            startServer()
        }
    }

    private fun startServer() {
        val port = _uiState.value.portText.toIntOrNull()
        if (port == null || port !in 1024..65535) {
            _uiState.update { it.copy(error = "Port must be between 1024 and 65535") }
            return
        }

        acceptJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val ss = ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"))
                serverSocket = ss
                _uiState.update { it.copy(isRunning = true, error = null, selfTestStatus = null) }

                while (isActive && !ss.isClosed) {
                    val client = try {
                        ss.accept()
                    } catch (_: SocketException) {
                        break
                    } catch (_: IOException) {
                        break
                    }
                    launch(Dispatchers.IO) {
                        handleClient(client)
                    }
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        error = e.message ?: "Failed to bind port $port"
                    )
                }
            } catch (e: SecurityException) {
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        error = e.message ?: "Socket permission denied for port $port"
                    )
                }
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            runCatching {
                client.soTimeout = 4000
                val input = BufferedInputStream(client.getInputStream())
                val rawHeaderBytes = ByteArrayOutputStream()
                var prev3 = 0
                var prev2 = 0
                var prev1 = 0
                var b: Int
                while (rawHeaderBytes.size() < 32_768) {
                    b = input.read()
                    if (b == -1) break
                    rawHeaderBytes.write(b)
                    if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                        break
                    }
                    prev3 = prev2
                    prev2 = prev1
                    prev1 = b
                }

                val headerBlock = rawHeaderBytes.toString(Charsets.UTF_8.name())
                val lines = headerBlock.split("\r\n")
                val requestLine = lines.firstOrNull().orEmpty()
                val parts = requestLine.split(" ")
                val method = parts.getOrElse(0) { "GET" }
                val path = parts.getOrElse(1) { "/" }

                var contentLength = 0
                val headersDisplay = StringBuilder()
                lines.drop(1).filter { it.isNotBlank() }.forEach { line ->
                    headersDisplay.append(line).append('\n')
                    val colon = line.indexOf(':')
                    if (colon > 0 && line.substring(0, colon).trim().equals("Content-Length", ignoreCase = true)) {
                        contentLength = line.substring(colon + 1).trim().toIntOrNull()?.coerceIn(0, 262_144) ?: 0
                    }
                }

                val bodyText = if (contentLength > 0) {
                    val buf = ByteArray(contentLength)
                    var readTotal = 0
                    while (readTotal < contentLength) {
                        val n = input.read(buf, readTotal, contentLength - readTotal)
                        if (n == -1) break
                        readTotal += n
                    }
                    String(buf, 0, readTotal, Charsets.UTF_8)
                } else ""

                val timeStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                val captured = CapturedHttpRequest(
                    id = ++requestCounter,
                    method = method,
                    path = path,
                    remoteAddress = client.inetAddress?.hostAddress ?: "127.0.0.1",
                    headers = headersDisplay.toString().trimEnd(),
                    body = bodyText,
                    timestamp = timeStr
                )
                _uiState.update { state ->
                    state.copy(logs = (listOf(captured) + state.logs).take(30))
                }

                val config = _uiState.value
                val expectedRoute = config.routePath.trim().ifBlank { "/" }
                val cleanReqPath = path.substringBefore('?')
                val matched = expectedRoute == "*" || cleanReqPath == expectedRoute

                val statusCode = if (matched) {
                    config.statusCodeText.toIntOrNull()?.coerceIn(100, 599) ?: 200
                } else {
                    404
                }
                val reason = httpReasonPhrase(statusCode)
                val respBody = if (matched) {
                    config.responseBody
                } else {
                    """{"error":"Route not mocked","expected":"$expectedRoute","actual":"$cleanReqPath"}"""
                }
                val respBytes = respBody.toByteArray(Charsets.UTF_8)

                val extraHeaders = config.customHeadersText
                    .lines()
                    .mapNotNull { line ->
                        val idx = line.indexOf(':')
                        if (idx > 0) "${line.substring(0, idx).trim()}: ${line.substring(idx + 1).trim()}" else null
                    }
                    .joinToString("\r\n")

                val responseHead = buildString {
                    append("HTTP/1.1 $statusCode $reason\r\n")
                    append("Content-Type: ${if (matched) config.contentType else "application/json"}; charset=utf-8\r\n")
                    append("Content-Length: ${respBytes.size}\r\n")
                    append("Connection: close\r\n")
                    append("Access-Control-Allow-Origin: *\r\n")
                    if (extraHeaders.isNotBlank()) {
                        append(extraHeaders).append("\r\n")
                    }
                    append("\r\n")
                }

                val out = client.getOutputStream()
                out.write(responseHead.toByteArray(Charsets.UTF_8))
                out.write(respBytes)
                out.flush()
            }
        }
    }

    fun sendSelfTestLoopback() {
        val s = _uiState.value
        val port = s.portText.toIntOrNull() ?: 8080
        val route = s.routePath.trim().let { if (it == "*" || it.isBlank()) "/api/mock" else if (it.startsWith("/")) it else "/$it" }
        val url = "http://127.0.0.1:$port$route"

        viewModelScope.launch {
            val status = withContext(Dispatchers.IO) {
                runCatching {
                    val req = Request.Builder().url(url).get().build()
                    okHttpClient.newCall(req).execute().use { resp ->
                        "Loopback OK: HTTP ${resp.code} (${resp.body?.string()?.length ?: 0} B)"
                    }
                }.getOrElse { "Loopback Error: ${it.message}" }
            }
            _uiState.update { it.copy(selfTestStatus = status) }
        }
    }

    fun buildLatestLogPayload(): PipePayload? {
        val logs = _uiState.value.logs
        if (logs.isEmpty()) return null
        val latest = logs.first()
        val json = JSONObject().apply {
            put("method", latest.method)
            put("path", latest.path)
            put("remote", latest.remoteAddress)
            put("timestamp", latest.timestamp)
            put("headers", latest.headers)
            put("body", latest.body)
        }.toString(2)
        return PipePayload(
            data = json,
            mimeType = PipePayload.MIME_JSON,
            sourceToolId = DevToolId.MOCK_HTTP_SERVER.id
        )
    }

    fun stopServer() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        _uiState.update { it.copy(isRunning = false) }
    }

    override fun onCleared() {
        super.onCleared()
        stopServer()
    }

    private fun httpReasonPhrase(code: Int): String = when (code) {
        200 -> "OK"
        201 -> "Created"
        204 -> "No Content"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        403 -> "Forbidden"
        404 -> "Not Found"
        429 -> "Too Many Requests"
        500 -> "Internal Server Error"
        503 -> "Service Unavailable"
        else -> "Custom"
    }
}
