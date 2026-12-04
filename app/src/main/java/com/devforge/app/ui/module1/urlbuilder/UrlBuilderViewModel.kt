package com.devforge.app.ui.module1.urlbuilder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import javax.inject.Inject

data class QueryParamItem(
    val key: String,
    val value: String,
    val enabled: Boolean = true
)

data class UrlBuilderUiState(
    val rawUrl: String = "https://api.github.com/search/repositories?q=kotlin+compose&sort=stars&order=desc",
    val scheme: String = "https",
    val host: String = "api.github.com",
    val port: String = "",
    val path: String = "/search/repositories",
    val fragment: String = "",
    val queryParams: List<QueryParamItem> = emptyList(),
    val urlEncodeValues: Boolean = true,
    val parseError: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class UrlBuilderViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(UrlBuilderUiState())
    val uiState: StateFlow<UrlBuilderUiState> = _uiState.asStateFlow()

    init {
        parseRawUrl(_uiState.value.rawUrl)
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.URL_PARSER_BUILDER)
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
        parseRawUrl(payload.data.trim())
    }

    fun parseRawUrl(input: String) {
        _uiState.update { it.copy(rawUrl = input, parseError = null) }
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return

        runCatching {
            val uri = URI(if ("://" in trimmed) trimmed else "https://$trimmed")
            val params = parseQueryString(uri.rawQuery.orEmpty())
            _uiState.update {
                it.copy(
                    scheme = uri.scheme ?: "https",
                    host = uri.host ?: "",
                    port = if (uri.port > 0) uri.port.toString() else "",
                    path = uri.rawPath.orEmpty().ifEmpty { "/" },
                    fragment = uri.rawFragment.orEmpty(),
                    queryParams = params,
                    parseError = null
                )
            }
        }.onFailure { err ->
            _uiState.update { it.copy(parseError = err.message ?: "Invalid URL syntax") }
        }
    }

    fun updateComponents(
        scheme: String = _uiState.value.scheme,
        host: String = _uiState.value.host,
        port: String = _uiState.value.port,
        path: String = _uiState.value.path,
        fragment: String = _uiState.value.fragment,
        encode: Boolean = _uiState.value.urlEncodeValues
    ) {
        _uiState.update { state ->
            val next = state.copy(
                scheme = scheme,
                host = host,
                port = port.filter { c -> c.isDigit() },
                path = path,
                fragment = fragment,
                urlEncodeValues = encode
            )
            val rebuilt = rebuildUrl(next)
            next.copy(rawUrl = rebuilt, parseError = null)
        }
        toolPipeEngine.stageOutput(
            PipePayload(_uiState.value.rawUrl, PipePayload.MIME_URL, DevToolId.URL_PARSER_BUILDER.id)
        )
    }

    fun addQueryParam() {
        _uiState.update { state ->
            val next = state.copy(queryParams = state.queryParams + QueryParamItem("param", "value"))
            next.copy(rawUrl = rebuildUrl(next))
        }
    }

    fun updateQueryParam(index: Int, key: String, value: String, enabled: Boolean) {
        _uiState.update { state ->
            val list = state.queryParams.toMutableList()
            if (index in list.indices) {
                list[index] = QueryParamItem(key, value, enabled)
            }
            val next = state.copy(queryParams = list)
            next.copy(rawUrl = rebuildUrl(next))
        }
    }

    fun removeQueryParam(index: Int) {
        _uiState.update { state ->
            val list = state.queryParams.toMutableList()
            if (index in list.indices) list.removeAt(index)
            val next = state.copy(queryParams = list)
            next.copy(rawUrl = rebuildUrl(next))
        }
    }

    fun buildOutputPayload(): PipePayload {
        return PipePayload(
            data = _uiState.value.rawUrl.trim(),
            mimeType = PipePayload.MIME_URL,
            sourceToolId = DevToolId.URL_PARSER_BUILDER.id
        )
    }

    private fun parseQueryString(rawQuery: String): List<QueryParamItem> {
        if (rawQuery.isBlank()) return emptyList()
        return rawQuery.split('&').filter { it.isNotEmpty() }.map { pair ->
            val idx = pair.indexOf('=')
            if (idx >= 0) {
                val k = decodeSafe(pair.substring(0, idx))
                val v = decodeSafe(pair.substring(idx + 1))
                QueryParamItem(k, v, true)
            } else {
                QueryParamItem(decodeSafe(pair), "", true)
            }
        }
    }

    private fun rebuildUrl(state: UrlBuilderUiState): String {
        val sb = StringBuilder()
        val scheme = state.scheme.trim().ifBlank { "https" }
        sb.append(scheme).append("://").append(state.host.trim())
        if (state.port.isNotBlank()) {
            sb.append(":").append(state.port.trim())
        }
        val cleanPath = state.path.trim().let {
            if (it.isEmpty()) "" else if (it.startsWith("/")) it else "/$it"
        }
        sb.append(cleanPath)

        val activeParams = state.queryParams.filter { it.enabled && it.key.isNotBlank() }
        if (activeParams.isNotEmpty()) {
            sb.append("?")
            sb.append(activeParams.joinToString("&") { p ->
                val k = if (state.urlEncodeValues) encodeSafe(p.key) else p.key
                val v = if (state.urlEncodeValues) encodeSafe(p.value) else p.value
                "$k=$v"
            })
        }

        if (state.fragment.isNotBlank()) {
            sb.append("#").append(state.fragment.trim())
        }
        return sb.toString()
    }

    private fun encodeSafe(s: String): String =
        runCatching { URLEncoder.encode(s, "UTF-8") }.getOrDefault(s)

    private fun decodeSafe(s: String): String =
        runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)
}
