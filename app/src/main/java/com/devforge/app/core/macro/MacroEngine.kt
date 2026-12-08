package com.devforge.app.core.macro

import android.util.Base64
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.data.repository.DevForgeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.UnsupportedEncodingException
import java.net.URI
import java.net.URLEncoder
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MacroEngine @Inject constructor(
    private val toolPipeEngine: ToolPipeEngine,
    private val repository: DevForgeRepository
) {
    suspend fun executeMacro(
        macro: MacroWorkflow,
        initialInput: String? = null
    ): MacroExecutionResult = withContext(Dispatchers.Default) {
        val seedData = initialInput?.takeIf { it.isNotBlank() }
            ?: toolPipeEngine.activePayload.value?.data
            ?: """{"service":"DevForge","status":"active","timestamp":${System.currentTimeMillis() / 1000}}"""

        var currentPayload = PipePayload(
            data = seedData,
            mimeType = guessMimeType(seedData),
            sourceToolId = "macro:${macro.name}"
        )
        val logs = mutableListOf<String>()
        logs.add("Seed input (${currentPayload.byteSize} B, ${currentPayload.mimeType})")

        if (macro.steps.isEmpty()) {
            return@withContext MacroExecutionResult(
                macroName = macro.name,
                stepLogs = logs + "No steps defined in macro.",
                outputPayload = currentPayload,
                success = false,
                error = "Macro has no steps"
            )
        }

        try {
            macro.steps.forEachIndexed { index, step ->
                val tool = DevToolId.fromId(step.toolId)
                if (tool == null) {
                    logs.add("Step ${index + 1}: Skipped unknown tool '${step.toolId}'")
                } else {
                    currentPayload = runStepTransform(tool, step.operation, currentPayload)
                    logs.add("Step ${index + 1} [${tool.title}]: ${currentPayload.byteSize} B (${currentPayload.mimeType})")
                }
            }
            toolPipeEngine.stageOutput(currentPayload)
            if (macro.id > 0L) {
                repository.markMacroRun(macro.id)
            }
            MacroExecutionResult(
                macroName = macro.name,
                stepLogs = logs,
                outputPayload = currentPayload,
                success = true
            )
        } catch (e: JSONException) {
            MacroExecutionResult(
                macroName = macro.name,
                stepLogs = logs + "JSON Error: ${e.message ?: "Malformed JSON payload"}",
                outputPayload = currentPayload,
                success = false,
                error = e.message ?: "Malformed JSON payload"
            )
        } catch (e: IllegalArgumentException) {
            MacroExecutionResult(
                macroName = macro.name,
                stepLogs = logs + "Input Error: ${e.message ?: "Invalid encoding or pattern"}",
                outputPayload = currentPayload,
                success = false,
                error = e.message ?: "Invalid step input"
            )
        } catch (e: GeneralSecurityException) {
            MacroExecutionResult(
                macroName = macro.name,
                stepLogs = logs + "Crypto Error: ${e.message ?: "Unsupported algorithm"}",
                outputPayload = currentPayload,
                success = false,
                error = e.message ?: "Cryptographic failure"
            )
        } catch (e: UnsupportedEncodingException) {
            MacroExecutionResult(
                macroName = macro.name,
                stepLogs = logs + "Encoding Error: ${e.message ?: "UTF-8 unsupported"}",
                outputPayload = currentPayload,
                success = false,
                error = e.message ?: "Unsupported encoding"
            )
        }
    }

    private fun runStepTransform(
        tool: DevToolId,
        operation: String,
        input: PipePayload
    ): PipePayload {
        val data = input.data
        return when (tool) {
            DevToolId.JSON_YAML_FORMATTER -> {
                val trimmed = data.trim()
                val formatted = when {
                    trimmed.startsWith("{") -> {
                        if (operation == "minify") JSONObject(trimmed).toString()
                        else JSONObject(trimmed).toString(2)
                    }
                    trimmed.startsWith("[") -> {
                        if (operation == "minify") JSONArray(trimmed).toString()
                        else JSONArray(trimmed).toString(2)
                    }
                    else -> JSONObject().apply { put("raw", data) }.toString(2)
                }
                PipePayload(formatted, PipePayload.MIME_JSON, tool.id)
            }

            DevToolId.JSON_TO_CODE -> {
                val obj = JSONObject(data.trim())
                val sb = StringBuilder()
                sb.appendLine("import kotlinx.serialization.Serializable")
                sb.appendLine()
                sb.appendLine("@Serializable")
                sb.appendLine("data class GeneratedPayload(")
                val keys = obj.keys().asSequence().toList()
                keys.forEachIndexed { idx, key ->
                    val valAny = obj.get(key)
                    val ktType = when (valAny) {
                        is Boolean -> "Boolean"
                        is Int, is Long -> "Long"
                        is Double, is Float -> "Double"
                        is JSONArray -> "List<String>"
                        is JSONObject -> "Map<String, String>"
                        else -> "String"
                    }
                    val comma = if (idx < keys.lastIndex) "," else ""
                    val camel = key.split('_', '-').mapIndexed { partIdx, part ->
                        if (partIdx == 0) part else part.replaceFirstChar { it.uppercaseChar() }
                    }.joinToString("")
                    sb.appendLine("    val $camel: $ktType$comma")
                }
                sb.append(")")
                PipePayload(sb.toString(), PipePayload.MIME_CODE, tool.id)
            }

            DevToolId.UNIVERSAL_ENCODER -> {
                val encoded = when (operation) {
                    "base64_decode" -> String(Base64.decode(data.trim(), Base64.DEFAULT), Charsets.UTF_8)
                    "url_encode" -> URLEncoder.encode(data, "UTF-8")
                    "hex_encode" -> data.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
                    else -> Base64.encodeToString(data.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                }
                PipePayload(encoded, PipePayload.MIME_TEXT_PLAIN, tool.id)
            }

            DevToolId.CRYPTO_HASH_LAB -> {
                val alg = when (operation.lowercase()) {
                    "md5" -> "MD5"
                    "sha1" -> "SHA-1"
                    "sha512" -> "SHA-512"
                    else -> "SHA-256"
                }
                val digest = MessageDigest.getInstance(alg)
                    .digest(data.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                PipePayload(digest, PipePayload.MIME_TEXT_PLAIN, tool.id)
            }

            DevToolId.JWT_DEBUGGER -> {
                val parts = data.trim().split('.')
                if (parts.size >= 2) {
                    val header = String(Base64.decode(parts[0], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8)
                    val claims = String(Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8)
                    val out = JSONObject().apply {
                        put("header", runCatching { JSONObject(header) }.getOrDefault(header))
                        put("payload", runCatching { JSONObject(claims) }.getOrDefault(claims))
                    }.toString(2)
                    PipePayload(out, PipePayload.MIME_JSON, tool.id)
                } else {
                    input.copy(sourceToolId = tool.id)
                }
            }

            DevToolId.URL_PARSER_BUILDER -> {
                val uri = runCatching { URI(data.trim()) }.getOrNull()
                val out = if (uri != null) {
                    JSONObject().apply {
                        put("scheme", uri.scheme ?: "")
                        put("host", uri.host ?: "")
                        put("port", uri.port)
                        put("path", uri.path ?: "")
                        put("query", uri.query ?: "")
                    }.toString(2)
                } else data
                PipePayload(out, PipePayload.MIME_JSON, tool.id)
            }

            DevToolId.SECRET_LEAK_SCANNER -> {
                val rules = listOf(
                    "AWS Access Key" to Regex("AKIA[0-9A-Z]{16}"),
                    "GitHub PAT" to Regex("(ghp|gho|ghu|ghs)_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}"),
                    "Private Key PEM" to Regex("-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----"),
                    "Bearer Token" to Regex("Bearer\\s+[A-Za-z0-9._\\-]{16,}")
                )
                val findings = JSONArray()
                rules.forEach { (label, regex) ->
                    regex.findAll(data).forEach { match ->
                        findings.put(
                            JSONObject().apply {
                                put("rule", label)
                                put("preview", match.value.take(12) + "***")
                                put("index", match.range.first)
                            }
                        )
                    }
                }
                val report = JSONObject().apply {
                    put("findingsCount", findings.length())
                    put("findings", findings)
                }.toString(2)
                PipePayload(report, PipePayload.MIME_JSON, tool.id)
            }

            DevToolId.UUID_PASSWORD_GEN -> {
                val uuid = UUID.randomUUID().toString()
                PipePayload(uuid, PipePayload.MIME_TEXT_PLAIN, tool.id)
            }

            DevToolId.MARKDOWN_PREVIEWER -> {
                val md = if (input.mimeType == PipePayload.MIME_JSON) {
                    "```json\n$data\n```"
                } else data
                PipePayload(md, PipePayload.MIME_MARKDOWN, tool.id)
            }

            else -> input.copy(sourceToolId = tool.id)
        }
    }

    private fun guessMimeType(text: String): String {
        val trimmed = text.trim()
        return when {
            trimmed.startsWith("{") || trimmed.startsWith("[") -> PipePayload.MIME_JSON
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> PipePayload.MIME_URL
            else -> PipePayload.MIME_TEXT_PLAIN
        }
    }
}
