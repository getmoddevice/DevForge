package com.devforge.app.ui.tools.net

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.net.ProtobufDecodedMessage
import com.devforge.app.core.net.ProtobufWireDecoder
import com.devforge.app.core.net.WirePayloadEncoding
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.ui.module1.rest.HeaderPair
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import javax.inject.Inject

enum class GrpcGraphqlTab(val label: String) {
    PROTOBUF("Protobuf Decoder"),
    GRAPHQL("GraphQL Client")
}

data class GraphqlResponseState(
    val statusCode: Int,
    val latencyMs: Long,
    val sizeBytes: Int,
    val formattedBody: String
)

data class GrpcGraphqlUiState(
    val selectedTab: GrpcGraphqlTab = GrpcGraphqlTab.PROTOBUF,
    val wireInput: String = ProtobufWireDecoder.SAMPLE_WIRE_HEX,
    val wireEncoding: WirePayloadEncoding = WirePayloadEncoding.AUTO,
    val detectGrpcFrame: Boolean = true,
    val decodedMessage: ProtobufDecodedMessage? = null,
    val decodedJson: String = "",
    val gqlEndpoint: String = "https://countries.trevorblades.com/graphql",
    val gqlQuery: String = SAMPLE_GRAPHQL_QUERY,
    val gqlVariablesJson: String = "{\n  \"code\": \"BD\"\n}",
    val gqlHeaders: List<HeaderPair> = listOf(
        HeaderPair("Accept", "application/json"),
        HeaderPair("User-Agent", "DevForge/2.0.0 (Android)")
    ),
    val isExecutingGraphql: Boolean = false,
    val gqlResponse: GraphqlResponseState? = null,
    val error: String? = null,
    val activePipe: PipePayload? = null
) {
    companion object {
        val SAMPLE_GRAPHQL_QUERY = """
            query CountryLookup(${'$'}code: ID!) {
              country(code: ${'$'}code) {
                code
                name
                capital
                currency
                emoji
              }
            }
        """.trimIndent()

        val INTROSPECTION_QUERY = """
            query IntrospectSchema {
              __schema {
                queryType {
                  name
                }
                mutationType {
                  name
                }
                types {
                  name
                  kind
                }
              }
            }
        """.trimIndent()
    }
}

@HiltViewModel
class GrpcGraphqlViewModel @Inject constructor(
    private val protobufWireDecoder: ProtobufWireDecoder,
    private val okHttpClient: OkHttpClient,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(GrpcGraphqlUiState())
    val uiState: StateFlow<GrpcGraphqlUiState> = _uiState.asStateFlow()

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.GRPC_GRAPHQL_LAB)
        if (staged != null) {
            applyPipePayload(staged)
        } else {
            decodeProtobuf()
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun selectTab(tab: GrpcGraphqlTab) {
        _uiState.update { it.copy(selectedTab = tab, error = null) }
    }

    fun applyPipePayload(payload: PipePayload) {
        val trimmed = payload.data.trim()
        when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> {
                _uiState.update { it.copy(selectedTab = GrpcGraphqlTab.GRAPHQL, gqlEndpoint = trimmed, error = null) }
            }
            trimmed.startsWith("query ") || trimmed.startsWith("mutation ") || trimmed.startsWith("{") -> {
                _uiState.update {
                    it.copy(
                        selectedTab = GrpcGraphqlTab.GRAPHQL,
                        gqlQuery = if (trimmed.startsWith("{")) trimmed else trimmed,
                        error = null
                    )
                }
            }
            else -> {
                _uiState.update {
                    it.copy(selectedTab = GrpcGraphqlTab.PROTOBUF, wireInput = trimmed, error = null)
                }
                decodeProtobuf()
            }
        }
    }

    fun setWireInput(text: String) {
        _uiState.update { it.copy(wireInput = text, error = null) }
    }

    fun setWireEncoding(encoding: WirePayloadEncoding) {
        _uiState.update { it.copy(wireEncoding = encoding, error = null) }
    }

    fun setDetectGrpcFrame(enabled: Boolean) {
        _uiState.update { it.copy(detectGrpcFrame = enabled, error = null) }
        decodeProtobuf()
    }

    fun loadSampleWirePayload() {
        _uiState.update {
            it.copy(
                wireInput = ProtobufWireDecoder.SAMPLE_WIRE_HEX,
                wireEncoding = WirePayloadEncoding.AUTO,
                detectGrpcFrame = true,
                error = null
            )
        }
        decodeProtobuf()
    }

    fun decodeProtobuf() {
        val s = _uiState.value
        viewModelScope.launch {
            val res = withContext(Dispatchers.Default) {
                protobufWireDecoder.decode(s.wireInput, s.wireEncoding, s.detectGrpcFrame)
            }
            res.fold(
                onSuccess = { msg ->
                    val jsonOut = msg.toJsonString()
                    _uiState.update {
                        it.copy(decodedMessage = msg, decodedJson = jsonOut, error = null)
                    }
                    toolPipeEngine.stageOutput(
                        PipePayload(
                            data = jsonOut,
                            mimeType = PipePayload.MIME_JSON,
                            sourceToolId = DevToolId.GRPC_GRAPHQL_LAB.id
                        )
                    )
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            decodedMessage = null,
                            decodedJson = "",
                            error = err.message ?: "Protobuf decode error"
                        )
                    }
                }
            )
        }
    }

    fun setGqlEndpoint(url: String) = _uiState.update { it.copy(gqlEndpoint = url, error = null) }
    fun setGqlQuery(query: String) = _uiState.update { it.copy(gqlQuery = query, error = null) }
    fun setGqlVariablesJson(vars: String) = _uiState.update { it.copy(gqlVariablesJson = vars, error = null) }

    fun loadSampleGraphqlQuery() {
        _uiState.update {
            it.copy(
                gqlEndpoint = "https://countries.trevorblades.com/graphql",
                gqlQuery = GrpcGraphqlUiState.SAMPLE_GRAPHQL_QUERY,
                gqlVariablesJson = "{\n  \"code\": \"BD\"\n}",
                error = null
            )
        }
    }

    fun loadIntrospectionQuery() {
        _uiState.update {
            it.copy(
                gqlQuery = GrpcGraphqlUiState.INTROSPECTION_QUERY,
                gqlVariablesJson = "{}",
                error = null
            )
        }
    }

    fun addHeader() {
        _uiState.update { it.copy(gqlHeaders = it.gqlHeaders + HeaderPair("", "")) }
    }

    fun updateHeader(index: Int, key: String, value: String, enabled: Boolean) {
        _uiState.update { state ->
            val updated = state.gqlHeaders.toMutableList()
            if (index in updated.indices) {
                updated[index] = HeaderPair(key, value, enabled)
            }
            state.copy(gqlHeaders = updated)
        }
    }

    fun removeHeader(index: Int) {
        _uiState.update { state ->
            val updated = state.gqlHeaders.toMutableList()
            if (index in updated.indices) updated.removeAt(index)
            state.copy(gqlHeaders = updated)
        }
    }

    fun executeGraphqlQuery() {
        val snapshot = _uiState.value
        val endpoint = snapshot.gqlEndpoint.trim()
        if (!endpoint.startsWith("http://") && !endpoint.startsWith("https://")) {
            _uiState.update { it.copy(error = "GraphQL endpoint must start with http:// or https://") }
            return
        }
        val query = snapshot.gqlQuery.trim()
        if (query.isEmpty()) {
            _uiState.update { it.copy(error = "GraphQL query cannot be empty") }
            return
        }

        val variablesObj = try {
            val vTrim = snapshot.gqlVariablesJson.trim()
            if (vTrim.isEmpty()) JSONObject() else JSONObject(vTrim)
        } catch (e: JSONException) {
            _uiState.update { it.copy(error = "Variables must be a valid JSON object: ${e.message}") }
            return
        }

        _uiState.update { it.copy(isExecutingGraphql = true, error = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = JSONObject().apply {
                        put("query", query)
                        put("variables", variablesObj)
                    }.toString()

                    val builder = Request.Builder()
                        .url(endpoint)
                        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    snapshot.gqlHeaders
                        .filter { it.enabled && it.key.isNotBlank() }
                        .forEach { builder.addHeader(it.key.trim(), it.value.trim()) }

                    val startNs = System.nanoTime()
                    okHttpClient.newCall(builder.build()).execute().use { resp ->
                        val rawBytes = resp.body?.bytes() ?: ByteArray(0)
                        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                        val rawText = String(rawBytes, Charsets.UTF_8)
                        val pretty = formatJsonSafely(rawText)
                        GraphqlResponseState(
                            statusCode = resp.code,
                            latencyMs = elapsedMs,
                            sizeBytes = rawBytes.size,
                            formattedBody = pretty
                        )
                    }
                }
            }

            result.fold(
                onSuccess = { respState ->
                    _uiState.update {
                        it.copy(isExecutingGraphql = false, gqlResponse = respState, error = null)
                    }
                    if (respState.formattedBody.isNotBlank()) {
                        toolPipeEngine.stageOutput(
                            PipePayload(
                                data = respState.formattedBody,
                                mimeType = PipePayload.MIME_JSON,
                                sourceToolId = DevToolId.GRPC_GRAPHQL_LAB.id
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isExecutingGraphql = false,
                            error = err.message ?: "GraphQL request failed"
                        )
                    }
                }
            )
        }
    }

    fun buildOutputPayload(): PipePayload? {
        val state = _uiState.value
        val data = if (state.selectedTab == GrpcGraphqlTab.PROTOBUF) {
            state.decodedJson
        } else {
            state.gqlResponse?.formattedBody.orEmpty()
        }
        return if (data.isBlank()) null else PipePayload(
            data = data,
            mimeType = PipePayload.MIME_JSON,
            sourceToolId = DevToolId.GRPC_GRAPHQL_LAB.id
        )
    }

    private fun formatJsonSafely(raw: String): String {
        val t = raw.trim()
        return try {
            when {
                t.startsWith("{") -> JSONObject(t).toString(2)
                t.startsWith("[") -> JSONArray(t).toString(2)
                else -> raw
            }
        } catch (_: JSONException) {
            raw
        }
    }
}
