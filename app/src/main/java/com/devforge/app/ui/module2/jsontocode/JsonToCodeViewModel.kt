package com.devforge.app.ui.module2.jsontocode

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
import java.util.Locale
import javax.inject.Inject

enum class TargetLanguage(val label: String) {
    KOTLIN("Kotlin"),
    TYPESCRIPT("TypeScript"),
    DART("Dart"),
    RUST("Rust")
}

data class JsonToCodeUiState(
    val rootName: String = "ApiResponse",
    val language: TargetLanguage = TargetLanguage.KOTLIN,
    val nullableFields: Boolean = false,
    val jsonInput: String = """
{
  "id": 42,
  "username": "devforge",
  "verified": true,
  "score": 98.5,
  "tags": ["kotlin", "compose"],
  "profile": {
    "role": "architect",
    "active": true
  }
}
    """.trimIndent(),
    val generatedCode: String = "",
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class JsonToCodeViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(JsonToCodeUiState())
    val uiState: StateFlow<JsonToCodeUiState> = _uiState.asStateFlow()

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.JSON_TO_CODE)
        if (staged != null) {
            applyPipePayload(staged)
        } else {
            regenerate()
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        _uiState.update { it.copy(jsonInput = payload.data, error = null) }
        regenerate()
    }

    fun setRootName(name: String) {
        _uiState.update { it.copy(rootName = name) }
        regenerate()
    }

    fun setLanguage(lang: TargetLanguage) {
        _uiState.update { it.copy(language = lang) }
        regenerate()
    }

    fun setNullableFields(nullable: Boolean) {
        _uiState.update { it.copy(nullableFields = nullable) }
        regenerate()
    }

    fun setJsonInput(json: String) {
        _uiState.update { it.copy(jsonInput = json) }
        regenerate()
    }

    fun regenerate() {
        val s = _uiState.value
        val raw = s.jsonInput.trim()
        if (raw.isEmpty()) {
            _uiState.update { it.copy(generatedCode = "", error = "JSON input is empty") }
            return
        }

        val rootClass = sanitizeTypeName(s.rootName.ifBlank { "RootModel" })
        val result = runCatching {
            val rootObj = when {
                raw.startsWith("{") -> JSONObject(raw)
                raw.startsWith("[") -> {
                    val arr = JSONArray(raw)
                    if (arr.length() > 0 && arr.get(0) is JSONObject) arr.getJSONObject(0)
                    else throw IllegalArgumentException("JSON array must contain objects")
                }
                else -> throw IllegalArgumentException("Input must be a valid JSON object or array")
            }

            val classes = linkedMapOf<String, List<FieldDef>>()
            collectObjectSchema(rootClass, rootObj, classes)
            renderClasses(classes.values.zip(classes.keys), s.language, s.nullableFields)
        }

        result.fold(
            onSuccess = { code ->
                _uiState.update { it.copy(generatedCode = code, error = null) }
                toolPipeEngine.stageOutput(PipePayload(code, PipePayload.MIME_CODE, DevToolId.JSON_TO_CODE.id))
            },
            onFailure = { err ->
                _uiState.update { it.copy(error = err.message ?: "Failed to parse JSON") }
            }
        )
    }

    fun buildOutputPayload(): PipePayload? {
        val code = _uiState.value.generatedCode
        return if (code.isBlank()) null else PipePayload(code, PipePayload.MIME_CODE, DevToolId.JSON_TO_CODE.id)
    }

    private data class FieldDef(val rawName: String, val typeKind: FieldType)

    private sealed interface FieldType {
        data object Str : FieldType
        data object IntNum : FieldType
        data object FloatNum : FieldType
        data object Bool : FieldType
        data object AnyVal : FieldType
        data class Obj(val typeName: String) : FieldType
        data class Arr(val itemType: FieldType) : FieldType
    }

    private fun collectObjectSchema(
        typeName: String,
        obj: JSONObject,
        out: LinkedHashMap<String, List<FieldDef>>
    ) {
        if (out.containsKey(typeName)) return
        val fields = mutableListOf<FieldDef>()
        out[typeName] = fields
        obj.keys().forEach { key ->
            val value = obj.get(key)
            val fieldType = resolveType(key, value, out)
            fields.add(FieldDef(key, fieldType))
        }
    }

    private fun resolveType(
        key: String,
        value: Any?,
        out: LinkedHashMap<String, List<FieldDef>>
    ): FieldType = when (value) {
        null, JSONObject.NULL -> FieldType.AnyVal
        is Boolean -> FieldType.Bool
        is Int, is Long -> FieldType.IntNum
        is Double, is Float -> FieldType.FloatNum
        is String -> FieldType.Str
        is JSONObject -> {
            val childName = sanitizeTypeName(key)
            collectObjectSchema(childName, value, out)
            FieldType.Obj(childName)
        }
        is JSONArray -> {
            if (value.length() == 0) {
                FieldType.Arr(FieldType.AnyVal)
            } else {
                val first = value.get(0)
                val itemName = sanitizeTypeName(key.removeSuffix("s").ifBlank { "${key}Item" })
                FieldType.Arr(resolveType(itemName, first, out))
            }
        }
        else -> FieldType.AnyVal
    }

    private fun renderClasses(
        entries: List<Pair<List<FieldDef>, String>>,
        lang: TargetLanguage,
        nullable: Boolean
    ): String {
        val ordered = entries.reversed()
        return when (lang) {
            TargetLanguage.KOTLIN -> buildString {
                appendLine("import kotlinx.serialization.SerialName")
                appendLine("import kotlinx.serialization.Serializable")
                appendLine()
                ordered.forEach { (fields, name) ->
                    appendLine("@Serializable")
                    appendLine("data class $name(")
                    fields.forEachIndexed { idx, f ->
                        val camel = toCamelCase(f.rawName)
                        val typeStr = kotlinType(f.typeKind) + if (nullable) "? = null" else ""
                        val comma = if (idx < fields.lastIndex) "," else ""
                        if (camel != f.rawName) {
                            appendLine("    @SerialName(\"${f.rawName}\")")
                        }
                        appendLine("    val $camel: $typeStr$comma")
                    }
                    appendLine(")")
                    appendLine()
                }
            }.trimEnd()

            TargetLanguage.TYPESCRIPT -> ordered.joinToString("\n\n") { (fields, name) ->
                buildString {
                    appendLine("export interface $name {")
                    fields.forEach { f ->
                        val opt = if (nullable) "?" else ""
                        appendLine("  ${f.rawName}$opt: ${tsType(f.typeKind)};")
                    }
                    append("}")
                }
            }

            TargetLanguage.DART -> ordered.joinToString("\n\n") { (fields, name) ->
                buildString {
                    appendLine("class $name {")
                    fields.forEach { f ->
                        val camel = toCamelCase(f.rawName)
                        val suffix = if (nullable) "?" else ""
                        appendLine("  final ${dartType(f.typeKind)}$suffix $camel;")
                    }
                    appendLine()
                    appendLine("  const $name({")
                    fields.forEach { f ->
                        val camel = toCamelCase(f.rawName)
                        val req = if (nullable) "" else "required "
                        appendLine("    ${req}this.$camel,")
                    }
                    appendLine("  });")
                    append("}")
                }
            }

            TargetLanguage.RUST -> buildString {
                appendLine("use serde::{Deserialize, Serialize};")
                appendLine()
                ordered.forEach { (fields, name) ->
                    appendLine("#[derive(Debug, Clone, Serialize, Deserialize)]")
                    appendLine("pub struct $name {")
                    fields.forEach { f ->
                        val snake = toSnakeCase(f.rawName)
                        if (snake != f.rawName) {
                            appendLine("    #[serde(rename = \"${f.rawName}\")]")
                        }
                        val base = rustType(f.typeKind)
                        val finalType = if (nullable) "Option<$base>" else base
                        appendLine("    pub $snake: $finalType,")
                    }
                    appendLine("}")
                    appendLine()
                }
            }.trimEnd()
        }
    }

    private fun kotlinType(t: FieldType): String = when (t) {
        FieldType.Str -> "String"
        FieldType.IntNum -> "Long"
        FieldType.FloatNum -> "Double"
        FieldType.Bool -> "Boolean"
        FieldType.AnyVal -> "String?"
        is FieldType.Obj -> t.typeName
        is FieldType.Arr -> "List<${kotlinType(t.itemType)}>"
    }

    private fun tsType(t: FieldType): String = when (t) {
        FieldType.Str -> "string"
        FieldType.IntNum, FieldType.FloatNum -> "number"
        FieldType.Bool -> "boolean"
        FieldType.AnyVal -> "unknown"
        is FieldType.Obj -> t.typeName
        is FieldType.Arr -> "${tsType(t.itemType)}[]"
    }

    private fun dartType(t: FieldType): String = when (t) {
        FieldType.Str -> "String"
        FieldType.IntNum -> "int"
        FieldType.FloatNum -> "double"
        FieldType.Bool -> "bool"
        FieldType.AnyVal -> "dynamic"
        is FieldType.Obj -> t.typeName
        is FieldType.Arr -> "List<${dartType(t.itemType)}>"
    }

    private fun rustType(t: FieldType): String = when (t) {
        FieldType.Str -> "String"
        FieldType.IntNum -> "i64"
        FieldType.FloatNum -> "f64"
        FieldType.Bool -> "bool"
        FieldType.AnyVal -> "serde_json::Value"
        is FieldType.Obj -> t.typeName
        is FieldType.Arr -> "Vec<${rustType(t.itemType)}>"
    }

    private fun sanitizeTypeName(raw: String): String {
        val parts = raw.split(Regex("[^a-zA-Z0-9]+")).filter { it.isNotBlank() }
        val pascal = parts.joinToString("") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
        }
        return pascal.ifBlank { "Model" }.let { if (it[0].isDigit()) "M$it" else it }
    }

    private fun toCamelCase(raw: String): String {
        val pascal = sanitizeTypeName(raw)
        return pascal.replaceFirstChar { it.lowercase(Locale.US) }
    }

    private fun toSnakeCase(raw: String): String {
        return raw.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2")
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .lowercase(Locale.US)
            .trim('_')
            .ifBlank { "field" }
    }
}
