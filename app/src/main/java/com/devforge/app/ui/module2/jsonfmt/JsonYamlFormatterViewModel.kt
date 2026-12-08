package com.devforge.app.ui.module2.jsonfmt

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
import org.json.JSONException
import org.json.JSONObject
import javax.inject.Inject

enum class FormatAction(val label: String) {
    PRETTY_2("Pretty 2sp"),
    PRETTY_4("Pretty 4sp"),
    MINIFY("Minify"),
    SORT_KEYS("Sort Keys"),
    TO_YAML("JSON -> YAML"),
    YAML_TO_JSON("YAML -> JSON")
}

data class JsonYamlUiState(
    val inputText: String = "{\n  \"service\": \"devforge\",\n  \"version\": 2,\n  \"offline\": true,\n  \"modules\": [\"net\", \"data\", \"sec\", \"sys\"]\n}",
    val outputText: String = "",
    val selectedAction: FormatAction = FormatAction.PRETTY_2,
    val isValid: Boolean = true,
    val statusMessage: String = "Valid JSON",
    val activePipe: PipePayload? = null
)

@HiltViewModel
class JsonYamlFormatterViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(JsonYamlUiState())
    val uiState: StateFlow<JsonYamlUiState> = _uiState.asStateFlow()

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.JSON_YAML_FORMATTER)
        if (staged != null) {
            applyPipePayload(staged)
        } else {
            runAction(FormatAction.PRETTY_2)
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        _uiState.update { it.copy(inputText = payload.data) }
        runAction(_uiState.value.selectedAction)
    }

    fun setInputText(text: String) {
        _uiState.update { it.copy(inputText = text) }
        runAction(_uiState.value.selectedAction)
    }

    fun loadSampleData() {
        val sampleJson = "{\n  \"project\": \"DevForge\",\n  \"maintainer\": \"GETMODDEVICE (Md Jubair)\",\n  \"version\": \"2.0.0\",\n  \"security\": {\n    \"keystore\": \"AES-256-GCM\",\n    \"strongBoxPreferred\": true,\n    \"allowBackup\": false\n  },\n  \"pipelines\": [\"rest-to-json\", \"json-to-kotlin\", \"jwt-audit\"]\n}"
        _uiState.update { it.copy(inputText = sampleJson) }
        runAction(if (_uiState.value.selectedAction == FormatAction.YAML_TO_JSON) FormatAction.PRETTY_2 else _uiState.value.selectedAction)
    }

    fun runAction(action: FormatAction) {
        val raw = _uiState.value.inputText.trim()
        if (raw.isEmpty()) {
            _uiState.update {
                it.copy(selectedAction = action, outputText = "", isValid = false, statusMessage = "Input is empty")
            }
            return
        }

        val outcome = runCatching {
            when (action) {
                FormatAction.PRETTY_2 -> parseJsonAny(raw).let { formatJson(it, 2) } to "Valid JSON (2-space)"
                FormatAction.PRETTY_4 -> parseJsonAny(raw).let { formatJson(it, 4) } to "Valid JSON (4-space)"
                FormatAction.MINIFY -> parseJsonAny(raw).let { minifyJson(it) } to "Minified JSON"
                FormatAction.SORT_KEYS -> parseJsonAny(raw).let { formatJson(sortJsonKeys(it), 2) } to "Keys sorted"
                FormatAction.TO_YAML -> jsonToYaml(parseJsonAny(raw), 0) to "Converted to YAML"
                FormatAction.YAML_TO_JSON -> formatJson(parseYamlToJson(raw), 2) to "Converted YAML -> JSON"
            }
        }

        outcome.fold(
            onSuccess = { (result, msg) ->
                _uiState.update {
                    it.copy(
                        selectedAction = action,
                        outputText = result,
                        isValid = true,
                        statusMessage = msg
                    )
                }
                toolPipeEngine.stageOutput(
                    PipePayload(
                        data = result,
                        mimeType = if (action == FormatAction.TO_YAML) PipePayload.MIME_TEXT_PLAIN else PipePayload.MIME_JSON,
                        sourceToolId = DevToolId.JSON_YAML_FORMATTER.id
                    )
                )
            },
            onFailure = { err ->
                val detail = (err as? JSONException)?.message ?: err.message ?: "Syntax error"
                _uiState.update {
                    it.copy(
                        selectedAction = action,
                        isValid = false,
                        statusMessage = detail
                    )
                }
            }
        )
    }

    fun buildOutputPayload(): PipePayload? {
        val out = _uiState.value.outputText
        if (out.isBlank()) return null
        val mime = if (_uiState.value.selectedAction == FormatAction.TO_YAML) {
            PipePayload.MIME_TEXT_PLAIN
        } else {
            PipePayload.MIME_JSON
        }
        return PipePayload(out, mime, DevToolId.JSON_YAML_FORMATTER.id)
    }

    private fun parseJsonAny(raw: String): Any {
        return when {
            raw.startsWith("{") -> JSONObject(raw)
            raw.startsWith("[") -> JSONArray(raw)
            else -> throw JSONException("JSON must start with '{' or '['")
        }
    }

    private fun formatJson(node: Any, indent: Int): String = when (node) {
        is JSONObject -> node.toString(indent)
        is JSONArray -> node.toString(indent)
        else -> node.toString()
    }

    private fun minifyJson(node: Any): String = when (node) {
        is JSONObject -> node.toString()
        is JSONArray -> node.toString()
        else -> node.toString()
    }

    private fun sortJsonKeys(node: Any): Any = when (node) {
        is JSONObject -> {
            val sorted = JSONObject()
            val keys = node.keys().asSequence().toList().sorted()
            for (k in keys) {
                sorted.put(k, sortJsonKeys(node.get(k)))
            }
            sorted
        }
        is JSONArray -> {
            val arr = JSONArray()
            for (i in 0 until node.length()) {
                arr.put(sortJsonKeys(node.get(i)))
            }
            arr
        }
        else -> node
    }

    private fun jsonToYaml(node: Any?, indent: Int): String {
        val pad = "  ".repeat(indent)
        return when (node) {
            null, JSONObject.NULL -> "null"
            is JSONObject -> {
                if (node.length() == 0) return "{}"
                node.keys().asSequence().joinToString("\n") { key ->
                    val v = node.get(key)
                    when (v) {
                        is JSONObject -> "$pad$key:\n${jsonToYaml(v, indent + 1)}"
                        is JSONArray -> "$pad$key:\n${jsonToYaml(v, indent + 1)}"
                        else -> "$pad$key: ${yamlScalar(v)}"
                    }
                }
            }
            is JSONArray -> {
                if (node.length() == 0) return "[]"
                (0 until node.length()).joinToString("\n") { idx ->
                    val v = node.get(idx)
                    when (v) {
                        is JSONObject -> {
                            val nested = jsonToYaml(v, indent + 1).lines()
                            val first = nested.firstOrNull()?.trimStart() ?: "{}"
                            val rest = nested.drop(1).joinToString("\n")
                            if (rest.isBlank()) "$pad- $first" else "$pad- $first\n$rest"
                        }
                        is JSONArray -> "$pad-\n${jsonToYaml(v, indent + 1)}"
                        else -> "$pad- ${yamlScalar(v)}"
                    }
                }
            }
            else -> yamlScalar(node)
        }
    }

    private fun yamlScalar(v: Any): String {
        if (v is Number || v is Boolean) return v.toString()
        val s = v.toString()
        return if (s.isEmpty() || s.contains(':') || s.contains('#') || s.startsWith(" ") || s.endsWith(" ")) {
            "\"${s.replace("\"", "\\\"")}\""
        } else s
    }

    private fun parseYamlToJson(yaml: String): Any {
        val lines = yaml.lines()
            .map { it.substringBefore(" #") }
            .filter { it.isNotBlank() && !it.trimStart().startsWith("#") && !it.trim().startsWith("---") }
        if (lines.isEmpty()) return JSONObject()
        val (parsed, _) = parseYamlBlock(lines, 0, leadingSpaces(lines[0]))
        return parsed
    }

    private fun parseYamlBlock(lines: List<String>, startIdx: Int, baseIndent: Int): Pair<Any, Int> {
        val firstTrim = lines[startIdx].trimStart()
        return if (firstTrim.startsWith("- ") || firstTrim == "-") {
            val arr = JSONArray()
            var idx = startIdx
            while (idx < lines.size) {
                val indent = leadingSpaces(lines[idx])
                if (indent < baseIndent) break
                val trimmed = lines[idx].trimStart()
                if (!trimmed.startsWith("-")) break
                val afterDash = trimmed.removePrefix("-").trimStart()
                if (afterDash.isEmpty()) {
                    if (idx + 1 < lines.size && leadingSpaces(lines[idx + 1]) > indent) {
                        val (child, nextIdx) = parseYamlBlock(lines, idx + 1, leadingSpaces(lines[idx + 1]))
                        arr.put(child)
                        idx = nextIdx
                    } else {
                        arr.put(JSONObject.NULL)
                        idx++
                    }
                } else if (afterDash.contains(":")) {
                    val obj = JSONObject()
                    val colon = afterDash.indexOf(':')
                    val k = afterDash.substring(0, colon).trim()
                    val v = afterDash.substring(colon + 1).trim()
                    obj.put(k, parseYamlScalar(v))
                    idx++
                    if (idx < lines.size && leadingSpaces(lines[idx]) > indent && !lines[idx].trimStart().startsWith("-")) {
                        val (extra, nextIdx) = parseYamlBlock(lines, idx, leadingSpaces(lines[idx]))
                        if (extra is JSONObject) {
                            extra.keys().forEach { ek -> obj.put(ek, extra.get(ek)) }
                        }
                        idx = nextIdx
                    }
                    arr.put(obj)
                } else {
                    arr.put(parseYamlScalar(afterDash))
                    idx++
                }
            }
            arr to idx
        } else {
            val obj = JSONObject()
            var idx = startIdx
            while (idx < lines.size) {
                val indent = leadingSpaces(lines[idx])
                if (indent < baseIndent) break
                val trimmed = lines[idx].trim()
                val colon = trimmed.indexOf(':')
                if (colon <= 0) {
                    idx++
                    continue
                }
                val key = trimmed.substring(0, colon).trim().removeSurrounding("\"").removeSurrounding("'")
                val rest = trimmed.substring(colon + 1).trim()
                if (rest.isEmpty()) {
                    if (idx + 1 < lines.size && leadingSpaces(lines[idx + 1]) > indent) {
                        val (child, nextIdx) = parseYamlBlock(lines, idx + 1, leadingSpaces(lines[idx + 1]))
                        obj.put(key, child)
                        idx = nextIdx
                    } else {
                        obj.put(key, JSONObject.NULL)
                        idx++
                    }
                } else {
                    obj.put(key, parseYamlScalar(rest))
                    idx++
                }
            }
            obj to idx
        }
    }

    private fun parseYamlScalar(raw: String): Any {
        val unquoted = raw.removeSurrounding("\"").removeSurrounding("'")
        if (raw.startsWith("\"") || raw.startsWith("'")) return unquoted
        return when {
            raw == "null" || raw == "~" -> JSONObject.NULL
            raw == "true" -> true
            raw == "false" -> false
            raw.toLongOrNull() != null -> raw.toLong()
            raw.toDoubleOrNull() != null -> raw.toDouble()
            else -> unquoted
        }
    }

    private fun leadingSpaces(line: String): Int = line.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) 0 else it }
}
