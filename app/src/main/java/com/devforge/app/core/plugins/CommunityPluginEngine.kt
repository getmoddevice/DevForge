package com.devforge.app.core.plugins

import android.content.Context
import android.util.Base64
import com.devforge.app.core.pipe.PipePayload
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import java.util.Locale
import java.util.regex.PatternSyntaxException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.system.measureTimeMillis

/**
 * Sandboxed local execution engine and manifest store for community JSON micro-plugins.
 * Executes declarative regex chains, Base58/Bech32 codecs, and template transforms without
 * dynamic binary or bytecode loading.
 */
@Singleton
class CommunityPluginEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        isLenient = true
    }

    private val storageFile: File by lazy {
        File(context.filesDir, "community_plugins.json")
    }

    private val _plugins = MutableStateFlow(loadAllPlugins())
    val plugins: StateFlow<List<PluginManifest>> = _plugins.asStateFlow()

    /** Executes [manifest] step-by-step over [input] inside strict size and regex bounds. */
    fun executePlugin(manifest: PluginManifest, input: String): Result<PluginExecutionResult> {
        if (input.length > MAX_INPUT_CHARS) {
            return Result.failure(IllegalArgumentException("Input exceeds $MAX_INPUT_CHARS character limit"))
        }
        if (manifest.steps.isEmpty() || manifest.steps.size > MAX_STEPS) {
            return Result.failure(IllegalArgumentException("Plugin must declare 1 to $MAX_STEPS steps"))
        }

        return try {
            var current = input
            val stepLogs = mutableListOf<String>()
            val elapsedMs = measureTimeMillis {
                manifest.steps.forEachIndexed { idx, step ->
                    val (next, detail) = applyStep(step, current)
                    current = next
                    stepLogs.add("Step ${idx + 1} [${step.type.label}]: $detail")
                }
            }
            Result.success(
                PluginExecutionResult(
                    pluginId = manifest.id,
                    pluginName = manifest.name,
                    output = current,
                    outputMime = manifest.outputMime.ifBlank { PipePayload.MIME_TEXT_PLAIN },
                    stepLogs = stepLogs,
                    durationMs = elapsedMs.coerceAtLeast(1L)
                )
            )
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: PatternSyntaxException) {
            Result.failure(IllegalArgumentException("Invalid plugin regex '${e.pattern}': ${e.description}", e))
        } catch (e: JSONException) {
            Result.failure(IllegalArgumentException("Malformed JSON input for plugin step: ${e.message}", e))
        }
    }

    /** Parses and installs one or more manifests from a local `.json` file or raw snippet. */
    fun importManifestJson(rawJson: String): Result<List<PluginManifest>> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Manifest JSON cannot be empty"))
        }
        if (trimmed.length > MAX_MANIFEST_CHARS) {
            return Result.failure(IllegalArgumentException("Manifest exceeds 512 KB limit"))
        }

        return try {
            val parsedList = when {
                trimmed.startsWith("[") -> json.decodeFromString<List<PluginManifest>>(trimmed)
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    if (obj.has("plugins")) {
                        json.decodeFromString<PluginRegistryDocument>(trimmed).plugins
                    } else {
                        listOf(json.decodeFromString<PluginManifest>(trimmed))
                    }
                }
                else -> throw IllegalArgumentException("Expected JSON object or array")
            }

            require(parsedList.isNotEmpty()) { "No plugin definitions found in JSON" }
            val sanitized = parsedList.map { sanitizeManifest(it, builtIn = false) }
            persistUserPlugins(mergeUserPlugins(sanitized))
            Result.success(sanitized)
        } catch (e: SerializationException) {
            Result.failure(IllegalArgumentException("Invalid plugin manifest schema: ${e.message}", e))
        } catch (e: JSONException) {
            Result.failure(IllegalArgumentException("Malformed JSON manifest: ${e.message}", e))
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        }
    }

    /** Fetches an open-source registry JSON from `githubusercontent.com` and installs its plugins. */
    suspend fun syncFromRegistry(registryUrl: String): Result<List<PluginManifest>> = withContext(Dispatchers.IO) {
        val cleanUrl = registryUrl.trim()
        val parsedUri = runCatching { URI(cleanUrl) }.getOrNull()
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid registry URL"))

        if (!parsedUri.scheme.equals("https", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Registry sync requires HTTPS"))
        }
        val host = parsedUri.host?.lowercase(Locale.US).orEmpty()
        if (host != "githubusercontent.com" && !host.endsWith(".githubusercontent.com")) {
            return@withContext Result.failure(
                IllegalArgumentException("Registry host must be *.githubusercontent.com")
            )
        }

        try {
            val req = Request.Builder()
                .url(cleanUrl)
                .header("Accept", "application/json")
                .header("User-Agent", "DevForge-PluginHub/2.0.0")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("Registry HTTP ${resp.code}: ${resp.message}")
                    )
                }
                val body = resp.body?.string().orEmpty()
                importManifestJson(body)
            }
        } catch (e: IOException) {
            Result.failure(e)
        } catch (e: SecurityException) {
            Result.failure(e)
        }
    }

    fun removeCustomPlugin(pluginId: String) {
        val existingCustom = loadUserPlugins().filterNot { it.id == pluginId }
        persistUserPlugins(existingCustom)
    }

    private fun applyStep(step: PluginStep, input: String): Pair<String, String> {
        return when (step.type) {
            PluginStepType.REGEX_REPLACE -> {
                require(step.pattern.isNotEmpty() && step.pattern.length <= MAX_REGEX_CHARS) {
                    "Regex pattern must be 1..$MAX_REGEX_CHARS characters"
                }
                val options = buildSet {
                    if (step.ignoreCase) add(RegexOption.IGNORE_CASE)
                    if (step.multiline) add(RegexOption.MULTILINE)
                }
                val regex = Regex(step.pattern, options)
                val matches = regex.findAll(input).count()
                val replaced = regex.replace(input, step.replacement)
                replaced to "matched $matches occurrence(s)"
            }
            PluginStepType.BASE58_ENCODE -> {
                val encoded = encodeBase58(input.toByteArray(Charsets.UTF_8))
                encoded to "${encoded.length} Base58 chars"
            }
            PluginStepType.BASE58_DECODE -> {
                val decoded = String(decodeBase58(input.trim()), Charsets.UTF_8)
                decoded to "${decoded.toByteArray(Charsets.UTF_8).size} decoded bytes"
            }
            PluginStepType.BECH32_ENCODE -> {
                val hrp = step.hrp.trim().lowercase(Locale.US).ifBlank { "df" }
                val encoded = encodeBech32(hrp, input.toByteArray(Charsets.UTF_8))
                encoded to "hrp='$hrp', ${encoded.length} chars"
            }
            PluginStepType.BECH32_DECODE -> {
                val (hrp, bytes) = decodeBech32(input.trim())
                val text = String(bytes, Charsets.UTF_8)
                text to "verified hrp='$hrp', ${bytes.size} bytes"
            }
            PluginStepType.TEMPLATE_FORMAT -> {
                val byteLen = input.toByteArray(Charsets.UTF_8).size
                val lineCount = if (input.isEmpty()) 0 else input.lines().size
                val formatted = step.template
                    .replace("{{input}}", input)
                    .replace("{{trim}}", input.trim())
                    .replace("{{upper}}", input.uppercase(Locale.US))
                    .replace("{{lower}}", input.lowercase(Locale.US))
                    .replace("{{length}}", input.length.toString())
                    .replace("{{bytes}}", byteLen.toString())
                    .replace("{{lines}}", lineCount.toString())
                formatted to "rendered ${formatted.length} chars"
            }
            PluginStepType.BASE64_ENCODE -> {
                val enc = Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                enc to "${enc.length} chars"
            }
            PluginStepType.BASE64_DECODE -> {
                val dec = String(Base64.decode(input.trim(), Base64.DEFAULT), Charsets.UTF_8)
                dec to "${dec.length} chars"
            }
            PluginStepType.HEX_ENCODE -> {
                val hex = input.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
                hex to "${hex.length} hex digits"
            }
            PluginStepType.HEX_DECODE -> {
                val clean = input.replace(Regex("\\s+"), "")
                require(clean.length % 2 == 0) { "Hex payload must have even length" }
                val bytes = clean.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                val text = String(bytes, Charsets.UTF_8)
                text to "${bytes.size} bytes"
            }
            PluginStepType.TRIM_LINES -> {
                val out = input.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
                out to "${out.lines().size} non-empty lines"
            }
            PluginStepType.SORT_LINES -> {
                val sorted = input.lines().sorted().joinToString("\n")
                sorted to "${sorted.lines().size} lines sorted"
            }
            PluginStepType.DEDUP_LINES -> {
                val unique = input.lines().distinct().joinToString("\n")
                unique to "${unique.lines().size} unique lines"
            }
            PluginStepType.JSON_PRETTY -> {
                val trimmed = input.trim()
                val pretty = when {
                    trimmed.startsWith("{") -> JSONObject(trimmed).toString(2)
                    trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
                    else -> throw JSONException("Input is not a JSON object or array")
                }
                pretty to "${pretty.lines().size} formatted lines"
            }
            PluginStepType.JSON_MINIFY -> {
                val trimmed = input.trim()
                val mini = when {
                    trimmed.startsWith("{") -> JSONObject(trimmed).toString()
                    trimmed.startsWith("[") -> JSONArray(trimmed).toString()
                    else -> throw JSONException("Input is not a JSON object or array")
                }
                mini to "${mini.length} chars"
            }
            PluginStepType.SCRIPT_EVAL -> {
                val exec = SandboxedScriptEngine().execute(step.script, input).getOrThrow()
                exec.output to "${exec.stepCount} sandbox step(s)"
            }
        }
    }

    private fun sanitizeManifest(manifest: PluginManifest, builtIn: Boolean): PluginManifest {
        val cleanId = manifest.id.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
        require(cleanId.isNotBlank()) { "Plugin id is required" }
        require(manifest.name.isNotBlank()) { "Plugin '$cleanId' requires a name" }
        require(manifest.steps.isNotEmpty() && manifest.steps.size <= MAX_STEPS) {
            "Plugin '$cleanId' must define 1 to $MAX_STEPS steps"
        }
        return manifest.copy(
            id = cleanId.take(64),
            name = manifest.name.trim().take(64),
            version = manifest.version.trim().ifBlank { "1.0.0" }.take(24),
            author = manifest.author.trim().ifBlank { "Community" }.take(48),
            description = manifest.description.trim().take(240),
            badge = manifest.badge.trim().ifBlank { "PLUGIN" }.uppercase(Locale.US).take(14),
            isBuiltIn = builtIn
        )
    }

    private fun mergeUserPlugins(incoming: List<PluginManifest>): List<PluginManifest> {
        val builtInIds = builtInPlugins().map { it.id }.toSet()
        val byId = LinkedHashMap<String, PluginManifest>()
        loadUserPlugins().forEach { byId[it.id] = it }
        incoming.forEach { plugin ->
            val targetId = if (plugin.id in builtInIds) "${plugin.id}_custom" else plugin.id
            byId[targetId] = plugin.copy(id = targetId, isBuiltIn = false)
        }
        return byId.values.toList()
    }

    private fun loadAllPlugins(): List<PluginManifest> = builtInPlugins() + loadUserPlugins()

    private fun loadUserPlugins(): List<PluginManifest> {
        if (!storageFile.exists()) return emptyList()
        return runCatching {
            val raw = storageFile.readText(Charsets.UTF_8)
            json.decodeFromString<List<PluginManifest>>(raw).map { it.copy(isBuiltIn = false) }
        }.getOrDefault(emptyList())
    }

    private fun persistUserPlugins(userPlugins: List<PluginManifest>) {
        runCatching {
            storageFile.writeText(json.encodeToString(userPlugins), Charsets.UTF_8)
        }
        _plugins.value = builtInPlugins() + userPlugins
    }

    companion object {
        const val DEFAULT_REGISTRY_URL =
            "https://raw.githubusercontent.com/GETMODDEVICE/devforge-plugins/main/registry.json"
        private const val MAX_INPUT_CHARS = 262_144
        private const val MAX_MANIFEST_CHARS = 524_288
        private const val MAX_REGEX_CHARS = 2048
        private const val MAX_STEPS = 24

        private const val BASE58_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
        private val BASE58_INDEXES = IntArray(128) { -1 }.apply {
            BASE58_ALPHABET.forEachIndexed { idx, ch -> this[ch.code] = idx }
        }

        private const val BECH32_CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"
        private val BECH32_REV = IntArray(128) { -1 }.apply {
            BECH32_CHARSET.forEachIndexed { idx, ch -> this[ch.code] = idx }
        }
        private val BECH32_GEN = intArrayOf(0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3)

        fun encodeBase58(input: ByteArray): String {
            if (input.isEmpty()) return ""
            var zeros = 0
            while (zeros < input.size && input[zeros].toInt() == 0) zeros++

            val copy = input.copyOf()
            val encoded = CharArray(copy.size * 2)
            var outputStart = encoded.size
            var inputStart = zeros
            while (inputStart < copy.size) {
                val remainder = divMod(copy, inputStart, 256, 58)
                encoded[--outputStart] = BASE58_ALPHABET[remainder]
                if (copy[inputStart].toInt() == 0) inputStart++
            }
            while (outputStart < encoded.size && encoded[outputStart] == BASE58_ALPHABET[0]) {
                outputStart++
            }
            repeat(zeros) {
                encoded[--outputStart] = BASE58_ALPHABET[0]
            }
            return String(encoded, outputStart, encoded.size - outputStart)
        }

        fun decodeBase58(input: String): ByteArray {
            if (input.isEmpty()) return ByteArray(0)
            val input58 = ByteArray(input.length)
            for (i in input.indices) {
                val c = input[i]
                val digit = if (c.code < 128) BASE58_INDEXES[c.code] else -1
                require(digit >= 0) { "Invalid Base58 character '$c' at index $i" }
                input58[i] = digit.toByte()
            }
            var zeros = 0
            while (zeros < input58.size && input58[zeros].toInt() == 0) zeros++

            val decoded = ByteArray(input.length)
            var outputStart = decoded.size
            var inputStart = zeros
            while (inputStart < input58.size) {
                val remainder = divMod(input58, inputStart, 58, 256)
                decoded[--outputStart] = remainder.toByte()
                if (input58[inputStart].toInt() == 0) inputStart++
            }
            while (outputStart < decoded.size && decoded[outputStart].toInt() == 0) {
                outputStart++
            }
            return decoded.copyOfRange(outputStart - zeros, decoded.size)
        }

        private fun divMod(number: ByteArray, firstDigit: Int, base: Int, divisor: Int): Int {
            var remainder = 0
            for (i in firstDigit until number.size) {
                val digit = number[i].toInt() and 0xFF
                val temp = remainder * base + digit
                number[i] = (temp / divisor).toByte()
                remainder = temp % divisor
            }
            return remainder
        }

        fun encodeBech32(hrp: String, payload: ByteArray): String {
            val cleanHrp = hrp.trim().lowercase(Locale.US)
            require(cleanHrp.length in 1..83 && cleanHrp.all { it.code in 33..126 }) {
                "Invalid Bech32 human-readable prefix"
            }
            val data5Bit = convertBits(payload, 8, 5, pad = true)
            val checksum = createBech32Checksum(cleanHrp, data5Bit)
            return buildString(cleanHrp.length + 1 + data5Bit.size + checksum.size) {
                append(cleanHrp)
                append('1')
                data5Bit.forEach { append(BECH32_CHARSET[it]) }
                checksum.forEach { append(BECH32_CHARSET[it]) }
            }
        }

        fun decodeBech32(bech32: String): Pair<String, ByteArray> {
            val trimmed = bech32.trim()
            require(trimmed.length in 8..1024) { "Invalid Bech32 string length" }
            val hasLower = trimmed.any { it in 'a'..'z' }
            val hasUpper = trimmed.any { it in 'A'..'Z' }
            require(!(hasLower && hasUpper)) { "Bech32 mixed case is invalid" }

            val lower = trimmed.lowercase(Locale.US)
            val sep = lower.lastIndexOf('1')
            require(sep >= 1 && sep + 7 <= lower.length) { "Malformed Bech32 separator" }

            val hrp = lower.substring(0, sep)
            val dataChars = lower.substring(sep + 1)
            val values = IntArray(dataChars.length) { idx ->
                val c = dataChars[idx]
                val v = if (c.code < 128) BECH32_REV[c.code] else -1
                require(v >= 0) { "Invalid Bech32 character '$c'" }
                v
            }
            require(bech32Polymod(hrpExpand(hrp) + values) == 1) { "Bech32 checksum mismatch" }

            val payload5Bit = values.copyOfRange(0, values.size - 6)
            val payloadInts = convertBits(ByteArray(payload5Bit.size) { payload5Bit[it].toByte() }, 5, 8, pad = false)
            val payloadBytes = ByteArray(payloadInts.size) { payloadInts[it].toByte() }
            return hrp to payloadBytes
        }

        private fun bech32Polymod(values: IntArray): Int {
            var chk = 1
            for (v in values) {
                val top = chk ushr 25
                chk = ((chk and 0x1ffffff) shl 5) xor v
                for (i in 0..4) {
                    if (((top ushr i) and 1) != 0) chk = chk xor BECH32_GEN[i]
                }
            }
            return chk
        }

        private fun hrpExpand(hrp: String): IntArray {
            val out = IntArray(hrp.length * 2 + 1)
            for (i in hrp.indices) {
                out[i] = hrp[i].code ushr 5
                out[i + hrp.length + 1] = hrp[i].code and 31
            }
            out[hrp.length] = 0
            return out
        }

        private fun createBech32Checksum(hrp: String, data: IntArray): IntArray {
            val values = hrpExpand(hrp) + data + IntArray(6)
            val mod = bech32Polymod(values) xor 1
            return IntArray(6) { i -> (mod ushr (5 * (5 - i))) and 31 }
        }

        private fun convertBits(data: ByteArray, fromBits: Int, toBits: Int, pad: Boolean): IntArray {
            var acc = 0
            var bits = 0
            val maxv = (1 shl toBits) - 1
            val out = mutableListOf<Int>()
            for (b in data) {
                val value = b.toInt() and 0xFF
                require((value ushr fromBits) == 0) { "Bit conversion overflow" }
                acc = (acc shl fromBits) or value
                bits += fromBits
                while (bits >= toBits) {
                    bits -= toBits
                    out.add((acc ushr bits) and maxv)
                }
            }
            if (pad) {
                if (bits > 0) out.add((acc shl (toBits - bits)) and maxv)
            } else {
                require(bits < fromBits && ((acc shl (toBits - bits)) and maxv) == 0) {
                    "Invalid Bech32 padding bits"
                }
            }
            return out.toIntArray()
        }

        fun builtInPlugins(): List<PluginManifest> = listOf(
            PluginManifest(
                id = "base58_encoder",
                name = "Base58 Encoder",
                version = "2.0.0",
                author = "GETMODDEVICE",
                description = "Encodes UTF-8 payloads using Bitcoin/IPFS Base58 alphabet with zero-byte preservation.",
                badge = "BASE58",
                sampleInput = "DevForge-v2.0.0-node",
                isBuiltIn = true,
                steps = listOf(PluginStep(type = PluginStepType.BASE58_ENCODE))
            ),
            PluginManifest(
                id = "base58_decoder",
                name = "Base58 Decoder",
                version = "2.0.0",
                author = "GETMODDEVICE",
                description = "Decodes Base58 strings back to UTF-8 text.",
                badge = "BASE58",
                sampleInput = encodeBase58("DevForge-v2.0.0-node".toByteArray(Charsets.UTF_8)),
                isBuiltIn = true,
                steps = listOf(PluginStep(type = PluginStepType.BASE58_DECODE))
            ),
            PluginManifest(
                id = "bech32_encoder",
                name = "Bech32 Encoder (BIP-173)",
                version = "2.0.0",
                author = "GETMODDEVICE",
                description = "Encodes payloads with BIP-173 polymod error-detection checksum under the 'df1' prefix.",
                badge = "BECH32",
                sampleInput = "devforge-key-id-01",
                isBuiltIn = true,
                steps = listOf(PluginStep(type = PluginStepType.BECH32_ENCODE, hrp = "df"))
            ),
            PluginManifest(
                id = "bech32_decoder",
                name = "Bech32 Decoder (BIP-173)",
                version = "2.0.0",
                author = "GETMODDEVICE",
                description = "Verifies BIP-173 checksum and decodes Bech32 payload back to UTF-8.",
                badge = "BECH32",
                sampleInput = encodeBech32("df", "devforge-key-id-01".toByteArray(Charsets.UTF_8)),
                isBuiltIn = true,
                steps = listOf(PluginStep(type = PluginStepType.BECH32_DECODE))
            ),
            PluginManifest(
                id = "log_pii_redactor",
                name = "Log PII & Bearer Redactor",
                version = "2.0.0",
                author = "Community",
                description = "Multi-step regex pipeline scrubbing Bearer tokens, IPv4 addresses, and emails from crash logs.",
                badge = "SANITIZE",
                sampleInput = "GET /v1/auth Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.payload.sig from 192.168.1.44 user alice@example.org",
                isBuiltIn = true,
                steps = listOf(
                    PluginStep(
                        type = PluginStepType.REGEX_REPLACE,
                        pattern = "Bearer\\s+[A-Za-z0-9._\\-]+",
                        replacement = "Bearer [REDACTED]"
                    ),
                    PluginStep(
                        type = PluginStepType.REGEX_REPLACE,
                        pattern = "\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b",
                        replacement = "[IP_REDACTED]"
                    ),
                    PluginStep(
                        type = PluginStepType.REGEX_REPLACE,
                        pattern = "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}",
                        replacement = "[EMAIL_REDACTED]"
                    ),
                    PluginStep(
                        type = PluginStepType.TEMPLATE_FORMAT,
                        template = "=== SANITIZED LOG ({{bytes}} bytes) ===\n{{trim}}"
                    )
                )
            ),
            PluginManifest(
                id = "line_pipeline_normalizer",
                name = "Unique Sorted List Formatter",
                version = "2.0.0",
                author = "Community",
                description = "Trims whitespace, deduplicates lines, sorts lexicographically, and wraps with line count header.",
                badge = "PIPELINE",
                sampleInput = "  zstd\n  brotli \nzstd\ngzip\n",
                isBuiltIn = true,
                steps = listOf(
                    PluginStep(type = PluginStepType.TRIM_LINES),
                    PluginStep(type = PluginStepType.DEDUP_LINES),
                    PluginStep(type = PluginStepType.SORT_LINES),
                    PluginStep(
                        type = PluginStepType.TEMPLATE_FORMAT,
                        template = "# {{lines}} unique entries\n{{input}}"
                    )
                )
            )
        )
    }
}
