package com.devforge.app.ui.module1.rest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.data.local.HttpRequestEntity
import com.devforge.app.data.repository.DevForgeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import javax.inject.Inject

enum class RestMode { HTTP, WEBSOCKET }
enum class HttpMethod(val hasBody: Boolean) {
    GET(false), POST(true), PUT(true), PATCH(true), DELETE(true)
}

data class HeaderPair(val key: String, val value: String, val enabled: Boolean = true)

data class HttpExecutionResult(
    val statusCode: Int,
    val statusMessage: String,
    val latencyMs: Long,
    val sizeBytes: Int,
    val headersText: String,
    val bodyText: String,
    val isJson: Boolean
)

data class WsLogEntry(
    val direction: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class RestWsUiState(
    val mode: RestMode = RestMode.HTTP,
    val method: HttpMethod = HttpMethod.GET,
    val url: String = "https://httpbin.org/get",
    val headers: List<HeaderPair> = listOf(
        HeaderPair("Accept", "application/json"),
        HeaderPair("Content-Type", "application/json"),
        HeaderPair("User-Agent", "DevForge/2.0.0 (Android)")
    ),
    val requestBody: String = "{\n  \"service\": \"telemetry-ingest\",\n  \"level\": \"info\",\n  \"traceId\": \"4bf92f3577b34da6a3ce929d0e0e4736\"\n}",
    val isLoading: Boolean = false,
    val error: String? = null,
    val httpResult: HttpExecutionResult? = null,
    val wsUrl: String = "wss://echo.websocket.events",
    val wsConnected: Boolean = false,
    val wsConnecting: Boolean = false,
    val wsOutboundText: String = "{\"ping\":\"devforge\"}",
    val wsLogs: List<WsLogEntry> = emptyList(),
    val activePipe: PipePayload? = null
)

@HiltViewModel
class RestWsViewModel @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val repository: DevForgeRepository,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(RestWsUiState())
    val uiState: StateFlow<RestWsUiState> = _uiState.asStateFlow()

    val savedRequests: StateFlow<List<HttpRequestEntity>> = repository.savedHttpRequests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var activeWebSocket: WebSocket? = null

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.REST_WS_CLIENT)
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
        val trimmed = payload.data.trim()
        when {
            trimmed.startsWith("ws://") || trimmed.startsWith("wss://") -> {
                _uiState.update { it.copy(mode = RestMode.WEBSOCKET, wsUrl = trimmed, error = null) }
            }
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> {
                _uiState.update { it.copy(mode = RestMode.HTTP, url = trimmed, error = null) }
            }
            trimmed.startsWith("curl ", ignoreCase = true) -> {
                importCurl(trimmed)
            }
            trimmed.startsWith("{") || trimmed.startsWith("[") -> {
                _uiState.update {
                    it.copy(
                        mode = RestMode.HTTP,
                        method = if (!it.method.hasBody) HttpMethod.POST else it.method,
                        requestBody = trimmed,
                        error = null
                    )
                }
            }
            else -> {
                _uiState.update { it.copy(requestBody = trimmed, error = null) }
            }
        }
    }

    fun setMode(mode: RestMode) = _uiState.update { it.copy(mode = mode, error = null) }
    fun setMethod(method: HttpMethod) = _uiState.update { it.copy(method = method) }
    fun setUrl(url: String) = _uiState.update { it.copy(url = url, error = null) }
    fun setRequestBody(body: String) = _uiState.update { it.copy(requestBody = body) }
    fun setWsUrl(url: String) = _uiState.update { it.copy(wsUrl = url, error = null) }
    fun setWsOutboundText(text: String) = _uiState.update { it.copy(wsOutboundText = text) }

    fun loadSampleRequest() {
        _uiState.update { current ->
            if (current.mode == RestMode.HTTP) {
                current.copy(
                    method = HttpMethod.POST,
                    url = "https://httpbin.org/anything",
                    headers = listOf(
                        HeaderPair("Accept", "application/json"),
                        HeaderPair("Content-Type", "application/json"),
                        HeaderPair("X-DevForge-Client", "android-v2.0.0")
                    ),
                    requestBody = "{\n  \"service\": \"devforge-gateway\",\n  \"event\": \"health.check\",\n  \"region\": \"ap-south-1\",\n  \"retries\": 2\n}",
                    error = null
                )
            } else {
                current.copy(
                    wsUrl = "wss://echo.websocket.events",
                    wsOutboundText = "{\"type\":\"heartbeat\",\"client\":\"DevForge\",\"seq\":1}",
                    error = null
                )
            }
        }
    }

    fun addHeader() {
        _uiState.update { it.copy(headers = it.headers + HeaderPair("", "")) }
    }

    fun updateHeader(index: Int, key: String, value: String, enabled: Boolean) {
        _uiState.update { state ->
            val updated = state.headers.toMutableList()
            if (index in updated.indices) {
                updated[index] = HeaderPair(key, value, enabled)
            }
            state.copy(headers = updated)
        }
    }

    fun removeHeader(index: Int) {
        _uiState.update { state ->
            val updated = state.headers.toMutableList()
            if (index in updated.indices) updated.removeAt(index)
            state.copy(headers = updated)
        }
    }

    fun executeHttpRequest() {
        val snapshot = _uiState.value
        val targetUrl = snapshot.url.trim()
        if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) {
            _uiState.update { it.copy(error = "URL must start with http:// or https://") }
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val builder = Request.Builder().url(targetUrl)
                    snapshot.headers
                        .filter { it.enabled && it.key.isNotBlank() }
                        .forEach { builder.addHeader(it.key.trim(), it.value.trim()) }

                    val body = if (snapshot.method.hasBody) {
                        val contentType = snapshot.headers
                            .firstOrNull { it.enabled && it.key.equals("Content-Type", ignoreCase = true) }
                            ?.value
                            ?: "application/json; charset=utf-8"
                        snapshot.requestBody.toRequestBody(contentType.toMediaTypeOrNull())
                    } else null

                    builder.method(snapshot.method.name, body)

                    val startNs = System.nanoTime()
                    okHttpClient.newCall(builder.build()).execute().use { resp ->
                        val rawBytes = resp.body?.bytes() ?: ByteArray(0)
                        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                        val rawText = String(rawBytes, Charsets.UTF_8)
                        val (formattedBody, isJson) = formatIfJson(rawText)
                        val headersDump = buildString {
                            for (i in 0 until resp.headers.size) {
                                append(resp.headers.name(i))
                                append(": ")
                                append(resp.headers.value(i))
                                append('\n')
                            }
                        }.trimEnd()

                        HttpExecutionResult(
                            statusCode = resp.code,
                            statusMessage = resp.message.ifBlank { "HTTP ${resp.code}" },
                            latencyMs = elapsedMs,
                            sizeBytes = rawBytes.size,
                            headersText = headersDump,
                            bodyText = formattedBody,
                            isJson = isJson
                        )
                    }
                }
            }

            result.fold(
                onSuccess = { exec ->
                    _uiState.update { it.copy(isLoading = false, httpResult = exec, error = null) }
                    if (exec.bodyText.isNotBlank()) {
                        toolPipeEngine.stageOutput(
                            PipePayload(
                                data = exec.bodyText,
                                mimeType = if (exec.isJson) PipePayload.MIME_JSON else PipePayload.MIME_TEXT_PLAIN,
                                sourceToolId = DevToolId.REST_WS_CLIENT.id
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = err.message ?: "Request failed"
                        )
                    }
                }
            )
        }
    }

    fun exportCurl(): String {
        val s = _uiState.value
        val sb = StringBuilder("curl -X ${s.method.name} '${s.url.trim()}'")
        s.headers.filter { it.enabled && it.key.isNotBlank() }.forEach {
            sb.append(" \\\n  -H '${it.key.trim()}: ${it.value.trim()}'")
        }
        if (s.method.hasBody && s.requestBody.isNotBlank()) {
            val escaped = s.requestBody.replace("'", "'\\''")
            sb.append(" \\\n  -d '$escaped'")
        }
        return sb.toString()
    }

    fun importCurl(curlCommand: String) {
        val normalized = curlCommand.replace("\\\n", " ").trim()
        val tokens = tokenizeShellArgs(normalized)
        var method: HttpMethod? = null
        var url = ""
        val parsedHeaders = mutableListOf<HeaderPair>()
        var body = ""

        var i = 0
        while (i < tokens.size) {
            when (val tok = tokens[i]) {
                "curl" -> {}
                "-X", "--request" -> {
                    if (i + 1 < tokens.size) {
                        method = runCatching { HttpMethod.valueOf(tokens[++i].uppercase()) }.getOrNull()
                    }
                }
                "-H", "--header" -> {
                    if (i + 1 < tokens.size) {
                        val header = tokens[++i]
                        val idx = header.indexOf(':')
                        if (idx > 0) {
                            parsedHeaders.add(
                                HeaderPair(
                                    header.substring(0, idx).trim(),
                                    header.substring(idx + 1).trim()
                                )
                            )
                        }
                    }
                }
                "-d", "--data", "--data-raw", "--data-binary" -> {
                    if (i + 1 < tokens.size) {
                        body = tokens[++i]
                    }
                }
                else -> {
                    if (tok.startsWith("http://") || tok.startsWith("https://")) {
                        url = tok
                    }
                }
            }
            i++
        }

        val resolvedMethod = method ?: if (body.isNotEmpty()) HttpMethod.POST else HttpMethod.GET
        _uiState.update { state ->
            state.copy(
                mode = RestMode.HTTP,
                method = resolvedMethod,
                url = if (url.isNotBlank()) url else state.url,
                headers = if (parsedHeaders.isNotEmpty()) parsedHeaders else state.headers,
                requestBody = if (body.isNotEmpty()) body else state.requestBody,
                error = if (url.isBlank()) "No URL found in cURL command" else null
            )
        }
    }

    fun saveCurrentRequest(name: String) {
        val s = _uiState.value
        val headersJson = JSONArray().apply {
            s.headers.forEach { h ->
                put(JSONObject().apply {
                    put("key", h.key)
                    put("value", h.value)
                    put("enabled", h.enabled)
                })
            }
        }.toString()

        viewModelScope.launch {
            repository.saveHttpRequest(
                name = name,
                method = s.method.name,
                url = s.url.trim(),
                headersJson = headersJson,
                body = s.requestBody
            )
        }
    }

    fun loadSavedRequest(entity: HttpRequestEntity) {
        val parsedHeaders = runCatching {
            val arr = JSONArray(entity.headersJson)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                HeaderPair(
                    key = obj.optString("key"),
                    value = obj.optString("value"),
                    enabled = obj.optBoolean("enabled", true)
                )
            }
        }.getOrDefault(emptyList())

        _uiState.update {
            it.copy(
                mode = RestMode.HTTP,
                method = runCatching { HttpMethod.valueOf(entity.method) }.getOrDefault(HttpMethod.GET),
                url = entity.url,
                headers = parsedHeaders,
                requestBody = entity.body,
                error = null
            )
        }
    }

    fun deleteSavedRequest(id: Long) {
        viewModelScope.launch { repository.deleteHttpRequest(id) }
    }

    fun toggleWebSocketConnection() {
        if (_uiState.value.wsConnected || _uiState.value.wsConnecting) {
            activeWebSocket?.close(1000, "Client closed")
            activeWebSocket = null
            _uiState.update {
                it.copy(
                    wsConnected = false,
                    wsConnecting = false,
                    wsLogs = it.wsLogs + WsLogEntry("SYS", "Disconnected")
                )
            }
            return
        }

        val target = _uiState.value.wsUrl.trim()
        if (!target.startsWith("ws://") && !target.startsWith("wss://")) {
            _uiState.update { it.copy(error = "WebSocket URL must start with ws:// or wss://") }
            return
        }

        _uiState.update {
            it.copy(
                wsConnecting = true,
                error = null,
                wsLogs = it.wsLogs + WsLogEntry("SYS", "Connecting to $target...")
            )
        }

        val req = Request.Builder().url(target).build()
        activeWebSocket = okHttpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _uiState.update {
                    it.copy(
                        wsConnected = true,
                        wsConnecting = false,
                        wsLogs = it.wsLogs + WsLogEntry("SYS", "Connected (HTTP ${response.code})")
                    )
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                _uiState.update {
                    it.copy(wsLogs = (it.wsLogs + WsLogEntry("RX", text)).takeLast(100))
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                _uiState.update {
                    it.copy(
                        wsConnected = false,
                        wsConnecting = false,
                        wsLogs = it.wsLogs + WsLogEntry("SYS", "Closing ($code): $reason")
                    )
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _uiState.update {
                    it.copy(
                        wsConnected = false,
                        wsConnecting = false,
                        error = t.message ?: "WebSocket error",
                        wsLogs = it.wsLogs + WsLogEntry("ERR", t.message ?: "Connection failed")
                    )
                }
            }
        })
    }

    fun sendWebSocketMessage() {
        val text = _uiState.value.wsOutboundText
        if (text.isBlank()) return
        val sent = activeWebSocket?.send(text) == true
        if (sent) {
            _uiState.update {
                it.copy(wsLogs = (it.wsLogs + WsLogEntry("TX", text)).takeLast(100))
            }
        } else {
            _uiState.update { it.copy(error = "WebSocket is not connected") }
        }
    }

    fun buildCurrentOutputPayload(): PipePayload? {
        val state = _uiState.value
        return if (state.mode == RestMode.HTTP) {
            val res = state.httpResult ?: return null
            PipePayload(
                data = res.bodyText,
                mimeType = if (res.isJson) PipePayload.MIME_JSON else PipePayload.MIME_TEXT_PLAIN,
                sourceToolId = DevToolId.REST_WS_CLIENT.id
            )
        } else {
            val lastRx = state.wsLogs.lastOrNull { it.direction == "RX" }?.message
                ?: state.wsLogs.joinToString("\n") { "[${it.direction}] ${it.message}" }
            if (lastRx.isBlank()) return null
            val trimmed = lastRx.trim()
            PipePayload(
                data = trimmed,
                mimeType = if (trimmed.startsWith("{") || trimmed.startsWith("[")) PipePayload.MIME_JSON else PipePayload.MIME_TEXT_PLAIN,
                sourceToolId = DevToolId.REST_WS_CLIENT.id
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeWebSocket?.close(1000, "Screen closed")
    }

    private fun formatIfJson(raw: String): Pair<String, Boolean> {
        val trimmed = raw.trim()
        return try {
            when {
                trimmed.startsWith("{") -> JSONObject(trimmed).toString(2) to true
                trimmed.startsWith("[") -> JSONArray(trimmed).toString(2) to true
                else -> raw to false
            }
        } catch (_: JSONException) {
            raw to false
        }
    }

    private fun tokenizeShellArgs(input: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var inSingle = false
        var inDouble = false
        var escape = false
        for (ch in input) {
            when {
                escape -> {
                    current.append(ch)
                    escape = false
                }
                ch == '\\' && !inSingle -> escape = true
                ch == '\'' && !inDouble -> inSingle = !inSingle
                ch == '"' && !inSingle -> inDouble = !inDouble
                ch.isWhitespace() && !inSingle && !inDouble -> {
                    if (current.isNotEmpty()) {
                        out.add(current.toString())
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) out.add(current.toString())
        return out
    }
}
