package com.devforge.app.ui.module2.regex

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
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

data class RegexPreset(val label: String, val pattern: String, val sample: String)

data class RegexMatchDetail(
    val index: Int,
    val start: Int,
    val end: Int,
    val fullMatch: String,
    val groups: List<String>
)

data class RegexTesterUiState(
    val pattern: String = """([a-zA-Z0-9._%+-]+)@([a-zA-Z0-9.-]+\.[a-zA-Z]{2,})""",
    val testText: String = "Contact security@devforge.io or ops+alerts@cloud.example.com for keys.",
    val ignoreCase: Boolean = false,
    val multiline: Boolean = false,
    val dotAll: Boolean = false,
    val matches: List<RegexMatchDetail> = emptyList(),
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class RegexTesterViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    val presets = listOf(
        RegexPreset("Email", """([a-zA-Z0-9._%+-]+)@([a-zA-Z0-9.-]+\.[a-zA-Z]{2,})""", "admin@devforge.app, test@example.org"),
        RegexPreset("IPv4", """\b((25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(25[0-5]|2[0-4]\d|[01]?\d\d?)\b""", "Gateway 192.168.1.1 -> 10.0.0.42"),
        RegexPreset("JWT", """eyJ[A-Za-z0-9_-]+\.eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""", "Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.sig123"),
        RegexPreset("UUID v4", """\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}\b""", "req=550e8400-e29b-41d4-a716-446655440000"),
        RegexPreset("SemVer", """\bv?(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-[0-9A-Za-z.-]+)?\b""", "Release v2.14.0-rc1 ready")
    )

    private val _uiState = MutableStateFlow(RegexTesterUiState())
    val uiState: StateFlow<RegexTesterUiState> = _uiState.asStateFlow()

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.REGEX_TESTER)
        if (staged != null) {
            applyPipePayload(staged)
        } else {
            evaluate()
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        _uiState.update { it.copy(testText = payload.data) }
        evaluate()
    }

    fun setPattern(pattern: String) {
        _uiState.update { it.copy(pattern = pattern) }
        evaluate()
    }

    fun setTestText(text: String) {
        _uiState.update { it.copy(testText = text) }
        evaluate()
    }

    fun toggleIgnoreCase() {
        _uiState.update { it.copy(ignoreCase = !it.ignoreCase) }
        evaluate()
    }

    fun toggleMultiline() {
        _uiState.update { it.copy(multiline = !it.multiline) }
        evaluate()
    }

    fun toggleDotAll() {
        _uiState.update { it.copy(dotAll = !it.dotAll) }
        evaluate()
    }

    fun applyPreset(preset: RegexPreset) {
        _uiState.update { it.copy(pattern = preset.pattern, testText = preset.sample) }
        evaluate()
    }

    fun loadSampleData() {
        _uiState.update {
            it.copy(
                pattern = """(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z)\s+\[(INFO|WARN|ERROR)]\s+([a-z0-9-]+):(\d+)""",
                testText = "2026-12-08T08:14:22Z [INFO] edge-proxy:443 tls=1.3\n2026-12-08T08:14:29Z [WARN] auth-vault:8443 retry=1\n2026-12-08T08:15:01Z [ERROR] gist-sync:443 timeout=5000ms",
                ignoreCase = false,
                multiline = true,
                dotAll = false
            )
        }
        evaluate()
    }

    private fun evaluate() {
        val s = _uiState.value
        if (s.pattern.isEmpty()) {
            _uiState.update { it.copy(matches = emptyList(), error = null) }
            return
        }
        val options = buildSet {
            if (s.ignoreCase) add(RegexOption.IGNORE_CASE)
            if (s.multiline) add(RegexOption.MULTILINE)
            if (s.dotAll) add(RegexOption.DOT_MATCHES_ALL)
        }
        runCatching {
            val regex = Regex(s.pattern, options)
            regex.findAll(s.testText).take(200).mapIndexed { idx, match ->
                val groups = match.groupValues.drop(1)
                RegexMatchDetail(
                    index = idx,
                    start = match.range.first,
                    end = match.range.last + 1,
                    fullMatch = match.value,
                    groups = groups
                )
            }.toList()
        }.fold(
            onSuccess = { found ->
                _uiState.update { it.copy(matches = found, error = null) }
            },
            onFailure = { err ->
                _uiState.update { it.copy(matches = emptyList(), error = err.message ?: "Invalid regex") }
            }
        )
    }

    fun buildOutputPayload(): PipePayload? {
        val matches = _uiState.value.matches
        if (matches.isEmpty()) return null
        val json = JSONObject().apply {
            put("pattern", _uiState.value.pattern)
            put("matchCount", matches.size)
            put("matches", JSONArray().apply {
                matches.forEach { m ->
                    put(JSONObject().apply {
                        put("value", m.fullMatch)
                        put("start", m.start)
                        put("end", m.end)
                        put("groups", JSONArray(m.groups))
                    })
                }
            })
        }.toString(2)
        return PipePayload(json, PipePayload.MIME_JSON, DevToolId.REGEX_TESTER.id)
    }
}
