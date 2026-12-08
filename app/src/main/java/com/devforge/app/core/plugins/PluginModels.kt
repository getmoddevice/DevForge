package com.devforge.app.core.plugins

import com.devforge.app.core.pipe.PipePayload
import kotlinx.serialization.Serializable

@Serializable
enum class PluginStepType(val label: String) {
    REGEX_REPLACE("Regex Replace"),
    BASE58_ENCODE("Base58 Encode"),
    BASE58_DECODE("Base58 Decode"),
    BECH32_ENCODE("Bech32 Encode"),
    BECH32_DECODE("Bech32 Decode"),
    TEMPLATE_FORMAT("Template Format"),
    BASE64_ENCODE("Base64 Encode"),
    BASE64_DECODE("Base64 Decode"),
    HEX_ENCODE("Hex Encode"),
    HEX_DECODE("Hex Decode"),
    TRIM_LINES("Trim Lines"),
    SORT_LINES("Sort Lines"),
    DEDUP_LINES("Deduplicate Lines"),
    JSON_PRETTY("JSON Pretty-Print"),
    JSON_MINIFY("JSON Minify"),
    SCRIPT_EVAL("Script Sandbox")
}

@Serializable
data class PluginStep(
    val type: PluginStepType,
    val pattern: String = "",
    val replacement: String = "",
    val template: String = "{{input}}",
    val hrp: String = "df",
    val script: String = "",
    val ignoreCase: Boolean = false,
    val multiline: Boolean = false
)

@Serializable
data class PluginManifest(
    val id: String,
    val name: String,
    val version: String = "1.0.0",
    val author: String = "Community",
    val description: String = "",
    val badge: String = "PLUGIN",
    val inputMime: String = PipePayload.MIME_TEXT_PLAIN,
    val outputMime: String = PipePayload.MIME_TEXT_PLAIN,
    val sampleInput: String = "",
    val isBuiltIn: Boolean = false,
    val steps: List<PluginStep>
)

@Serializable
data class PluginRegistryDocument(
    val registryName: String = "DevForge Community Registry",
    val updatedAt: String = "",
    val plugins: List<PluginManifest> = emptyList()
)

data class PluginExecutionResult(
    val pluginId: String,
    val pluginName: String,
    val output: String,
    val outputMime: String,
    val stepLogs: List<String>,
    val durationMs: Long
)
