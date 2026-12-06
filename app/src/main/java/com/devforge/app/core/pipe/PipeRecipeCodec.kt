package com.devforge.app.core.pipe

import android.util.Base64
import com.devforge.app.core.macro.MacroStep
import com.devforge.app.core.macro.MacroWorkflow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Serializable
data class PipeRecipe(
    val v: Int = CURRENT_VERSION,
    val name: String,
    val description: String = "",
    val steps: List<MacroStep>
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

/**
 * Encodes and decodes shareable multi-step [MacroWorkflow] recipes as compressed Base64Url
 * `devforge://pipe?recipe=...` deep links or QR-ready JSON payloads.
 */
object PipeRecipeCodec {
    const val SCHEME = "devforge"
    const val HOST = "pipe"
    private const val QUERY_PARAM = "recipe"
    private const val MAX_ENCODED_CHARS = 32_768
    private const val MAX_DECOMPRESSED_BYTES = 65_536

    private val codecJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    /** Compresses [macro] into a `devforge://pipe?recipe=...` deep-link URI. */
    fun encodeToDeepLink(macro: MacroWorkflow): String {
        val recipe = PipeRecipe(
            v = PipeRecipe.CURRENT_VERSION,
            name = macro.name.trim().ifBlank { "Shared Pipe Recipe" }.take(80),
            description = macro.description.trim().take(200),
            steps = macro.steps
        )
        return encodeToDeepLink(recipe)
    }

    /** Compresses [recipe] into a `devforge://pipe?recipe=...` deep-link URI. */
    fun encodeToDeepLink(recipe: PipeRecipe): String {
        require(recipe.steps.isNotEmpty()) { "Recipe must contain at least one tool step" }
        val rawJson = codecJson.encodeToString(recipe)
        val compressed = gzipCompress(rawJson.toByteArray(Charsets.UTF_8))
        val token = Base64.encodeToString(
            compressed,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "$SCHEME://$HOST?$QUERY_PARAM=$token"
    }

    /** Builds a QR-friendly JSON wrapper containing both the deep-link URI and readable workflow steps. */
    fun encodeToQrJson(macro: MacroWorkflow): String {
        val link = encodeToDeepLink(macro)
        val stepsArr = org.json.JSONArray().apply {
            macro.steps.forEach { step ->
                put(
                    JSONObject().apply {
                        put("toolId", step.toolId)
                        put("operation", step.operation)
                    }
                )
            }
        }
        return JSONObject().apply {
            put("scheme", "$SCHEME://$HOST")
            put("v", PipeRecipe.CURRENT_VERSION)
            put("name", macro.name)
            put("description", macro.description)
            put("steps", stepsArr)
            put("uri", link)
        }.toString(2)
    }

    /**
     * Parses a `devforge://pipe?recipe=...` deep link, QR JSON snippet, or raw compressed token
     * into a validated [PipeRecipe].
     */
    fun decode(rawInput: String): Result<PipeRecipe> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Empty recipe payload"))
        }

        return try {
            val recipe = when {
                trimmed.startsWith("$SCHEME://", ignoreCase = true) -> {
                    val token = extractRecipeQueryParam(trimmed)
                    decodeCompressedToken(token)
                }
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    val embeddedUri = obj.optString("uri").trim()
                    val embeddedToken = obj.optString(QUERY_PARAM).trim()
                    when {
                        embeddedUri.startsWith("$SCHEME://", ignoreCase = true) ->
                            decodeCompressedToken(extractRecipeQueryParam(embeddedUri))
                        embeddedToken.isNotEmpty() ->
                            decodeCompressedToken(embeddedToken)
                        else ->
                            codecJson.decodeFromString<PipeRecipe>(trimmed)
                    }
                }
                else -> decodeCompressedToken(trimmed)
            }
            validateRecipe(recipe)
            Result.success(recipe)
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: SerializationException) {
            Result.failure(IllegalArgumentException("Malformed recipe JSON: ${e.message}", e))
        } catch (e: JSONException) {
            Result.failure(IllegalArgumentException("Invalid recipe JSON wrapper: ${e.message}", e))
        } catch (e: IOException) {
            Result.failure(IllegalArgumentException("Failed to decompress recipe stream", e))
        }
    }

    private fun extractRecipeQueryParam(uriText: String): String {
        val parsed = URI(uriText)
        require(parsed.scheme.equals(SCHEME, ignoreCase = true)) { "Unsupported URI scheme" }
        require(parsed.host.equals(HOST, ignoreCase = true)) { "Unsupported DevForge link host" }
        val query = parsed.rawQuery.orEmpty()
        val rawToken = query.split('&')
            .firstOrNull { it.startsWith("$QUERY_PARAM=") }
            ?.substringAfter("$QUERY_PARAM=")
            .orEmpty()
        require(rawToken.isNotBlank()) { "Missing 'recipe' query parameter" }
        return URLDecoder.decode(rawToken, Charsets.UTF_8.name())
    }

    private fun decodeCompressedToken(token: String): PipeRecipe {
        require(token.length <= MAX_ENCODED_CHARS) { "Recipe token exceeds 32 KB safety limit" }
        val compressed = Base64.decode(token, Base64.URL_SAFE or Base64.NO_PADDING)
        val rawJsonBytes = gzipDecompressBounded(compressed)
        val jsonText = String(rawJsonBytes, Charsets.UTF_8)
        return codecJson.decodeFromString(jsonText)
    }

    private fun validateRecipe(recipe: PipeRecipe) {
        require(recipe.v in 1..PipeRecipe.CURRENT_VERSION) { "Unsupported recipe version v${recipe.v}" }
        require(recipe.name.isNotBlank()) { "Recipe name is required" }
        require(recipe.steps.isNotEmpty() && recipe.steps.size <= 16) {
            "Recipe must include 1 to 16 steps"
        }
        val invalidTools = recipe.steps.map { it.toolId }.filter { DevToolId.fromId(it) == null }
        require(invalidTools.isEmpty()) {
            "Unknown tool(s) in recipe: ${invalidTools.joinToString()}"
        }
    }

    private fun gzipCompress(input: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { gzip ->
            gzip.write(input)
        }
        return bos.toByteArray()
    }

    private fun gzipDecompressBounded(compressed: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(compressed)).use { gzip ->
            val buf = ByteArray(2048)
            var total = 0
            while (true) {
                val read = gzip.read(buf)
                if (read == -1) break
                total += read
                if (total > MAX_DECOMPRESSED_BYTES) {
                    throw IOException("Recipe exceeds maximum 64 KB decompressed size")
                }
                out.write(buf, 0, read)
            }
        }
        return out.toByteArray()
    }
}
