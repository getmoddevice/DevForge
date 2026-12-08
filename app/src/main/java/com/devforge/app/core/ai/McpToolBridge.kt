package com.devforge.app.core.ai

import android.util.Base64
import com.devforge.app.core.plugins.CommunityPluginEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLContext

data class McpToolDescriptor(
    val name: String,
    val title: String,
    val description: String,
    val schemaJson: String,
    val sampleCallJson: String
)

data class McpToolCall(
    val tool: String,
    val args: JSONObject
)

data class McpInvocationResult(
    val tool: String,
    val success: Boolean,
    val outputJson: String,
    val summary: String,
    val durationMs: Long
)

data class McpAgentTrace(
    val usedFallbackRouter: Boolean,
    val toolCalls: List<McpInvocationResult>,
    val synthesizedAnswer: String
)

/**
 * Offline Model Context Protocol (MCP) host bridging Local AI Co-Pilot with DevForge's
 * native inspection, parsing, and cryptographic engines via structured `@tool` JSON invocations.
 */
@Singleton
class McpToolBridge @Inject constructor() {

    fun listTools(): List<McpToolDescriptor> = TOOL_CATALOG

    /** Builds system instructions teaching an on-device LLM how to invoke DevForge tools via `@tool`. */
    fun buildMcpSystemPrompt(): String = buildString {
        appendLine("You are DevForge Agentic Co-Pilot running 100% offline with local MCP tools.")
        appendLine("When a native calculation, parse, decode, or inspection is needed, emit one line:")
        appendLine("""@tool {"tool":"<tool_name>","args":{...}}""")
        appendLine("Available MCP tools:")
        TOOL_CATALOG.forEach { desc ->
            appendLine("- ${desc.name}: ${desc.description} Schema: ${desc.schemaJson}")
        }
    }

    /** Extracts a structured `@tool { ... }` invocation emitted by an LLM or typed by a user. */
    fun parseToolCall(rawText: String): McpToolCall? {
        val markerIdx = rawText.indexOf("@tool")
        val searchRegion = if (markerIdx >= 0) {
            rawText.substring(markerIdx + "@tool".length)
        } else {
            val trimmed = rawText.trim()
            if (trimmed.startsWith("{") && trimmed.contains("\"tool\"")) trimmed else return null
        }

        val jsonStart = searchRegion.indexOf('{')
        if (jsonStart < 0) return null

        var depth = 0
        var inString = false
        var escape = false
        var jsonEnd = -1
        for (i in jsonStart until searchRegion.length) {
            val ch = searchRegion[i]
            when {
                escape -> escape = false
                ch == '\\' && inString -> escape = true
                ch == '"' -> inString = !inString
                !inString && ch == '{' -> depth++
                !inString && ch == '}' -> {
                    depth--
                    if (depth == 0) {
                        jsonEnd = i + 1
                        break
                    }
                }
            }
        }
        if (jsonEnd <= jsonStart) return null

        return runCatching {
            val obj = JSONObject(searchRegion.substring(jsonStart, jsonEnd))
            val toolName = obj.optString("tool").trim()
            if (toolName.isEmpty()) return null
            val args = obj.optJSONObject("args") ?: JSONObject()
            McpToolCall(tool = toolName, args = args)
        }.getOrNull()
    }

    /** Executes an explicit MCP tool invocation deterministically inside the app sandbox. */
    suspend fun invokeTool(call: McpToolCall): McpInvocationResult = withContext(Dispatchers.Default) {
        val startNs = System.nanoTime()
        val outcome = runCatching {
            when (call.tool.lowercase(Locale.US)) {
                TOOL_DNS_SSL -> executeDnsSsl(call.args)
                TOOL_JWT_DECODE -> executeJwtDecode(call.args)
                TOOL_CRON_NEXT -> executeCronNextRun(call.args)
                TOOL_BASE58_HASH -> executeBase58Hash(call.args)
                TOOL_REGEX_MATCH -> executeRegexMatch(call.args)
                TOOL_UUID_ULID -> executeUuidUlid(call.args)
                else -> throw IllegalArgumentException("Unknown MCP tool '${call.tool}'")
            }
        }
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        outcome.fold(
            onSuccess = { (jsonText, summary) ->
                McpInvocationResult(
                    tool = call.tool,
                    success = true,
                    outputJson = jsonText,
                    summary = summary,
                    durationMs = elapsedMs
                )
            },
            onFailure = { err ->
                val msg = err.message ?: "MCP tool error"
                McpInvocationResult(
                    tool = call.tool,
                    success = false,
                    outputJson = JSONObject().put("error", msg).toString(2),
                    summary = "Failed: $msg",
                    durationMs = elapsedMs
                )
            }
        )
    }

    /**
     * Deterministic offline fallback router used when Agentic MCP Mode is active without loaded
     * GGUF/MediaPipe model weights, or to resolve `@tool` invocations automatically.
     */
    suspend fun routeOfflinePrompt(prompt: String): McpAgentTrace {
        val explicitCall = parseToolCall(prompt)
        if (explicitCall != null) {
            val result = invokeTool(explicitCall)
            return McpAgentTrace(
                usedFallbackRouter = true,
                toolCalls = listOf(result),
                synthesizedAnswer = formatAgentOutput("Direct @tool Invocation", listOf(result))
            )
        }

        val lower = prompt.lowercase(Locale.US)
        val matchedCalls = mutableListOf<McpToolCall>()

        val jwtToken = Regex("""eyJ[A-Za-z0-9_-]{4,}\.eyJ[A-Za-z0-9_-]{4,}(?:\.[A-Za-z0-9_-]*)?""")
            .find(prompt)?.value
        if (jwtToken != null) {
            matchedCalls.add(McpToolCall(TOOL_JWT_DECODE, JSONObject().put("token", jwtToken)))
        }

        val cronMatch = Regex("""(?:^|\s)([*/0-9,-]+\s+[*/0-9,-]+\s+[*/0-9,-]+\s+[*/0-9,-]+\s+[*/0-9,-]+)(?:\s|$)""")
            .find(prompt)?.groupValues?.getOrNull(1)?.trim()
        if (cronMatch != null || "cron" in lower) {
            matchedCalls.add(
                McpToolCall(
                    TOOL_CRON_NEXT,
                    JSONObject()
                        .put("expression", cronMatch ?: "*/15 * * * *")
                        .put("count", 5)
                )
            )
        }

        if ("uuid" in lower || "ulid" in lower || "generate id" in lower) {
            matchedCalls.add(McpToolCall(TOOL_UUID_ULID, JSONObject().put("count", 3)))
        }

        if ("base58" in lower || "bech32" in lower || "sha256" in lower || "hash" in lower) {
            val mode = when {
                "base58_decode" in lower || ("base58" in lower && "decode" in lower) -> "base58_decode"
                "base58" in lower -> "base58_encode"
                "bech32" in lower -> "bech32_encode"
                "sha512" in lower -> "sha512"
                else -> "sha256"
            }
            val candidateInput = extractQuotedOrAfterColon(prompt) ?: prompt.trim()
            matchedCalls.add(
                McpToolCall(
                    TOOL_BASE58_HASH,
                    JSONObject().put("input", candidateInput).put("mode", mode)
                )
            )
        }

        if ("regex" in lower) {
            val pat = Regex("""/([^/]+)/""").find(prompt)?.groupValues?.getOrNull(1)
                ?: extractQuotedOrAfterColon(prompt)
                ?: """\d{4}-\d{2}-\d{2}"""
            val sampleInput = prompt.substringAfter("on ", missingDelimiterValue = "").ifBlank {
                "release=2026-12-08 host=devforge"
            }
            matchedCalls.add(
                McpToolCall(
                    TOOL_REGEX_MATCH,
                    JSONObject().put("pattern", pat).put("input", sampleInput)
                )
            )
        }

        if ("dns" in lower || "ssl" in lower || "tls" in lower || "lookup" in lower) {
            val host = Regex("""([a-zA-Z0-9-]+(?:\.[a-zA-Z0-9-]+)+|localhost|127\.0\.0\.1)""")
                .find(prompt)?.groupValues?.getOrNull(1) ?: "127.0.0.1"
            matchedCalls.add(McpToolCall(TOOL_DNS_SSL, JSONObject().put("host", host)))
        }

        if (matchedCalls.isEmpty()) {
            val hashProbe = McpToolCall(
                TOOL_BASE58_HASH,
                JSONObject().put("input", prompt.trim().ifBlank { "DevForge" }).put("mode", "sha256")
            )
            matchedCalls.add(hashProbe)
        }

        val results = matchedCalls.take(3).map { invokeTool(it) }
        return McpAgentTrace(
            usedFallbackRouter = true,
            toolCalls = results,
            synthesizedAnswer = formatAgentOutput("Offline MCP Fallback Router", results)
        )
    }

    /** Executes an LLM-emitted `@tool` call (if present) and appends verified MCP telemetry. */
    suspend fun processLlmResponseWithMcp(rawLlmOutput: String): McpAgentTrace {
        val call = parseToolCall(rawLlmOutput) ?: return McpAgentTrace(
            usedFallbackRouter = false,
            toolCalls = emptyList(),
            synthesizedAnswer = rawLlmOutput
        )
        val result = invokeTool(call)
        val combined = buildString {
            appendLine(rawLlmOutput.trim())
            appendLine()
            appendLine("--- MCP TOOL RESULT (${result.tool} • ${result.durationMs}ms) ---")
            appendLine(result.outputJson)
        }.trim()
        return McpAgentTrace(
            usedFallbackRouter = false,
            toolCalls = listOf(result),
            synthesizedAnswer = combined
        )
    }

    private fun executeDnsSsl(args: JSONObject): Pair<String, String> {
        val host = args.optString("host").trim().ifBlank { "127.0.0.1" }
        val cleanHost = host.removePrefix("https://").removePrefix("http://").substringBefore('/').substringBefore(':')
        val addresses = runCatching {
            InetAddress.getAllByName(cleanHost).mapNotNull { it.hostAddress }.distinct()
        }.getOrElse { emptyList() }
        val sslContext = SSLContext.getDefault()
        val ciphers = sslContext.socketFactory.defaultCipherSuites
        val out = JSONObject().apply {
            put("host", cleanHost)
            put("resolvedIps", JSONArray(addresses))
            put("ipCount", addresses.size)
            put("tlsProtocolsSupported", JSONArray(sslContext.supportedSSLParameters.protocols.toList()))
            put("cipherSuiteCount", ciphers.size)
            put("offlineNote", if (addresses.isEmpty()) "No DNS resolution (offline or unreachable)" else "Resolved")
        }
        return out.toString(2) to "$cleanHost -> ${addresses.firstOrNull() ?: "offline"} (${ciphers.size} TLS ciphers)"
    }

    private fun executeJwtDecode(args: JSONObject): Pair<String, String> {
        val token = args.optString("token").trim()
        val parts = token.split('.')
        require(parts.size >= 2) { "JWT must contain at least header.payload segments" }
        val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        val headerStr = String(Base64.decode(parts[0], flags), Charsets.UTF_8)
        val claimsStr = String(Base64.decode(parts[1], flags), Charsets.UTF_8)
        val headerJson = runCatching { JSONObject(headerStr) }.getOrNull()
        val claimsJson = runCatching { JSONObject(claimsStr) }.getOrNull()
        val nowEpoch = System.currentTimeMillis() / 1000L
        val exp = claimsJson?.optLong("exp", -1L) ?: -1L
        val expStatus = when {
            exp <= 0L -> "NO_EXP_CLAIM"
            exp < nowEpoch -> "EXPIRED"
            else -> "ACTIVE (${exp - nowEpoch}s remaining)"
        }
        val out = JSONObject().apply {
            put("header", headerJson ?: headerStr)
            put("claims", claimsJson ?: claimsStr)
            put("hasSignatureSegment", parts.size >= 3 && parts[2].isNotBlank())
            put("expiryStatus", expStatus)
        }
        val alg = headerJson?.optString("alg", "?") ?: "?"
        return out.toString(2) to "Decoded JWT (alg=$alg, status=$expStatus)"
    }

    private fun executeCronNextRun(args: JSONObject): Pair<String, String> {
        val expr = args.optString("expression").trim().ifBlank { "*/15 * * * *" }
        val count = args.optInt("count", 5).coerceIn(1, 10)
        val fields = expr.split(Regex("\\s+"))
        require(fields.size == 5) { "Cron expression requires 5 fields (min hour dom month dow)" }

        val minSet = parseCronField(fields[0], 0, 59)
        val hourSet = parseCronField(fields[1], 0, 23)
        val domSet = parseCronField(fields[2], 1, 31)
        val monthSet = parseCronField(fields[3], 1, 12)
        val dowSet = parseCronField(fields[4], 0, 6)

        val cal = Calendar.getInstance().apply {
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, 1)
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val runs = mutableListOf<String>()
        var scanned = 0
        while (runs.size < count && scanned < 525_600) {
            scanned++
            val m = cal.get(Calendar.MINUTE)
            val h = cal.get(Calendar.HOUR_OF_DAY)
            val dom = cal.get(Calendar.DAY_OF_MONTH)
            val month = cal.get(Calendar.MONTH) + 1
            val dow = cal.get(Calendar.DAY_OF_WEEK) - 1
            if (m in minSet && h in hourSet && dom in domSet && month in monthSet && dow in dowSet) {
                runs.add(fmt.format(Date(cal.timeInMillis)))
            }
            cal.add(Calendar.MINUTE, 1)
        }

        val out = JSONObject().apply {
            put("expression", expr)
            put("nextRuns", JSONArray(runs))
        }
        return out.toString(2) to "Next run for '$expr': ${runs.firstOrNull() ?: "none in 365d"}"
    }

    private fun executeBase58Hash(args: JSONObject): Pair<String, String> {
        val input = args.optString("input")
        val mode = args.optString("mode", "base58_encode").trim().lowercase(Locale.US)
        val bytes = input.toByteArray(Charsets.UTF_8)
        val sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val resultValue = when (mode) {
            "base58_encode" -> CommunityPluginEngine.encodeBase58(bytes)
            "base58_decode" -> String(CommunityPluginEngine.decodeBase58(input.trim()), Charsets.UTF_8)
            "bech32_encode" -> CommunityPluginEngine.encodeBech32("df", bytes)
            "sha512" -> MessageDigest.getInstance("SHA-512").digest(bytes).joinToString("") { "%02x".format(it) }
            else -> sha256
        }
        val out = JSONObject().apply {
            put("mode", mode)
            put("result", resultValue)
            put("sha256", sha256)
            put("inputBytes", bytes.size)
        }
        return out.toString(2) to "$mode -> ${resultValue.take(40)}"
    }

    private fun executeRegexMatch(args: JSONObject): Pair<String, String> {
        val pattern = args.optString("pattern")
        require(pattern.isNotEmpty()) { "Regex 'pattern' is required" }
        val input = args.optString("input")
        val regex = Regex(pattern)
        val matches = regex.findAll(input).take(50).toList()
        val arr = JSONArray()
        matches.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("value", m.value)
                    put("start", m.range.first)
                    put("endExclusive", m.range.last + 1)
                    put("groups", JSONArray(m.groupValues.drop(1)))
                }
            )
        }
        val out = JSONObject().apply {
            put("pattern", pattern)
            put("matchCount", matches.size)
            put("matches", arr)
        }
        return out.toString(2) to "Matched ${matches.size} occurrence(s) for /$pattern/"
    }

    private fun executeUuidUlid(args: JSONObject): Pair<String, String> {
        val count = args.optInt("count", 3).coerceIn(1, 10)
        val rnd = SecureRandom()
        val alphabet = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        val uuids = JSONArray()
        val ulids = JSONArray()
        repeat(count) {
            uuids.put(UUID.randomUUID().toString())
            val ulid = buildString(26) {
                var ts = System.currentTimeMillis()
                val timeChars = CharArray(10)
                for (i in 9 downTo 0) {
                    timeChars[i] = alphabet[(ts and 31L).toInt()]
                    ts = ts ushr 5
                }
                append(timeChars)
                repeat(16) { append(alphabet[rnd.nextInt(alphabet.length)]) }
            }
            ulids.put(ulid)
        }
        val out = JSONObject().apply {
            put("count", count)
            put("uuids", uuids)
            put("ulids", ulids)
        }
        return out.toString(2) to "Generated $count UUID v4 & ULID pair(s)"
    }

    private fun parseCronField(field: String, min: Int, max: Int): Set<Int> {
        val values = HashSet<Int>()
        for (part in field.split(',')) {
            val stepSplit = part.split('/')
            require(stepSplit.size <= 2) { "Invalid cron token '$part'" }
            val step = if (stepSplit.size == 2) stepSplit[1].toInt().also { require(it > 0) } else 1
            val rangePart = stepSplit[0]
            val (start, end) = when {
                rangePart == "*" -> min to max
                '-' in rangePart -> {
                    val bounds = rangePart.split('-')
                    require(bounds.size == 2) { "Invalid range '$rangePart'" }
                    bounds[0].toInt() to bounds[1].toInt()
                }
                else -> {
                    val v = rangePart.toInt()
                    v to if (stepSplit.size == 2) max else v
                }
            }
            require(start in min..max && end in min..max && start <= end) {
                "Cron value out of bounds $min..$max in '$field'"
            }
            var cur = start
            while (cur <= end) {
                values.add(cur)
                cur += step
            }
        }
        return values
    }

    private fun extractQuotedOrAfterColon(prompt: String): String? {
        val quoted = Regex(""""([^"]+)"""").find(prompt)?.groupValues?.getOrNull(1)
        if (!quoted.isNullOrBlank()) return quoted
        val idx = prompt.indexOf(':')
        if (idx >= 0 && idx + 1 < prompt.length) {
            return prompt.substring(idx + 1).trim().takeIf { it.isNotEmpty() }
        }
        return null
    }

    private fun formatAgentOutput(modeLabel: String, results: List<McpInvocationResult>): String = buildString {
        appendLine("[$modeLabel • Offline Agentic MCP]")
        results.forEachIndexed { idx, res ->
            appendLine()
            appendLine("${idx + 1}. @tool ${res.tool} (${res.durationMs}ms) -> ${if (res.success) "OK" else "ERR"}")
            appendLine("   Summary: ${res.summary}")
            appendLine(res.outputJson)
        }
    }.trim()

    companion object {
        const val TOOL_DNS_SSL = "dns_ssl_lookup"
        const val TOOL_JWT_DECODE = "jwt_decode"
        const val TOOL_CRON_NEXT = "cron_next_run"
        const val TOOL_BASE58_HASH = "base58_hash"
        const val TOOL_REGEX_MATCH = "regex_match"
        const val TOOL_UUID_ULID = "uuid_ulid"

        val TOOL_CATALOG: List<McpToolDescriptor> = listOf(
            McpToolDescriptor(
                name = TOOL_DNS_SSL,
                title = "DNS/SSL Lookup",
                description = "Resolve DNS IPs and inspect supported local TLS cipher suites for a host.",
                schemaJson = """{"host":"string"}""",
                sampleCallJson = """@tool {"tool":"dns_ssl_lookup","args":{"host":"127.0.0.1"}}"""
            ),
            McpToolDescriptor(
                name = TOOL_JWT_DECODE,
                title = "JWT Decode",
                description = "Decode JWT header, claims JSON, and validate expiry timestamp.",
                schemaJson = """{"token":"jwt_string"}""",
                sampleCallJson = """@tool {"tool":"jwt_decode","args":{"token":"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJkZXZmb3JnZSIsInJvbGUiOiJhcmNoaXRlY3QiLCJleHAiOjE5OTk5OTk5OTl9.sig"}}"""
            ),
            McpToolDescriptor(
                name = TOOL_CRON_NEXT,
                title = "Cron Next-Run",
                description = "Calculate upcoming timestamps for a 5-field Linux Cron expression.",
                schemaJson = """{"expression":"string","count":5}""",
                sampleCallJson = """@tool {"tool":"cron_next_run","args":{"expression":"*/15 * * * *","count":5}}"""
            ),
            McpToolDescriptor(
                name = TOOL_BASE58_HASH,
                title = "Base58 & Hash",
                description = "Encode/decode Base58, Bech32, SHA-256, or SHA-512.",
                schemaJson = """{"input":"string","mode":"base58_encode|base58_decode|bech32_encode|sha256|sha512"}""",
                sampleCallJson = """@tool {"tool":"base58_hash","args":{"input":"DevForge-v2.0.0","mode":"base58_encode"}}"""
            ),
            McpToolDescriptor(
                name = TOOL_REGEX_MATCH,
                title = "Regex Match",
                description = "Run Kotlin regex and extract matches + capture groups.",
                schemaJson = """{"pattern":"regex","input":"string"}""",
                sampleCallJson = """@tool {"tool":"regex_match","args":{"pattern":"(\\d{4})-(\\d{2})-(\\d{2})","input":"release=2026-12-08"}}"""
            ),
            McpToolDescriptor(
                name = TOOL_UUID_ULID,
                title = "UUID / ULID",
                description = "Generate CSPRNG UUID v4 and Crockford Base32 ULID identifiers.",
                schemaJson = """{"count":3}""",
                sampleCallJson = """@tool {"tool":"uuid_ulid","args":{"count":3}}"""
            )
        )
    }
}
