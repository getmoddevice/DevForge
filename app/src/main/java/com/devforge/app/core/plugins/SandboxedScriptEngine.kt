package com.devforge.app.core.plugins

import android.util.Base64
import com.devforge.app.core.pipe.PipePayload
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.system.measureTimeMillis

data class ScriptPreset(
    val id: String,
    val title: String,
    val badge: String,
    val sampleInput: String,
    val script: String
)

data class ScriptExecutionResult(
    val output: String,
    val outputMime: String,
    val stepCount: Int,
    val durationMs: Long,
    val traceLogs: List<String>
)

/**
 * Deterministic, memory- and step-bounded expression/pipeline interpreter embedded inside Plugin Hub.
 * Executes JS-like fluent transforms, JSONPath queries, and bitwise/hex arithmetic inside an isolated
 * value model with zero Android filesystem, network, reflection, or dynamic bytecode access.
 */
@Singleton
class SandboxedScriptEngine @Inject constructor() {

    fun execute(script: String, input: String): Result<ScriptExecutionResult> {
        if (script.length > MAX_SCRIPT_CHARS) {
            return Result.failure(IllegalArgumentException("Script exceeds $MAX_SCRIPT_CHARS char safety limit"))
        }
        if (input.length > MAX_INPUT_CHARS) {
            return Result.failure(IllegalArgumentException("Input exceeds $MAX_INPUT_CHARS char safety limit"))
        }
        val forbidden = FORBIDDEN_SYMBOLS.firstOrNull { it in script }
        if (forbidden != null) {
            return Result.failure(SecurityException("Sandbox violation: forbidden API reference '$forbidden'"))
        }
        val statements = splitTopLevelStatements(script)
        if (statements.isEmpty()) {
            return Result.failure(IllegalArgumentException("Script is empty"))
        }

        return try {
            val env = linkedMapOf<String, Any>("input" to input)
            val trace = mutableListOf<String>()
            var lastValue: Any = input
            val counter = StepCounter(MAX_EXECUTION_STEPS)
            val elapsedMs = measureTimeMillis {
                for (stmt in statements) {
                    counter.tick("statement")
                    val trimmed = stmt.trim()
                    if (trimmed.isEmpty()) continue
                    if (trimmed.startsWith("return ")) {
                        val expr = trimmed.removePrefix("return ").trim()
                        lastValue = evalPipeline(expr, env, counter, depth = 0)
                        trace.add("return -> ${previewValue(lastValue)}")
                        break
                    }
                    val assignMatch = ASSIGN_REGEX.matchEntire(trimmed)
                    if (assignMatch != null) {
                        val varName = assignMatch.groupValues[1]
                        require(varName != "input") { "Cannot reassign immutable 'input' binding" }
                        val rhs = assignMatch.groupValues[2]
                        val evaluated = evalPipeline(rhs, env, counter, depth = 0)
                        env[varName] = evaluated
                        lastValue = evaluated
                        trace.add("let $varName = ${previewValue(evaluated)}")
                    } else {
                        lastValue = evalPipeline(trimmed, env, counter, depth = 0)
                        trace.add("eval -> ${previewValue(lastValue)}")
                    }
                }
            }
            val rendered = valueToString(lastValue)
            require(rendered.length <= MAX_OUTPUT_CHARS) {
                "Script output exceeds $MAX_OUTPUT_CHARS character sandbox cap"
            }
            val mime = when {
                rendered.trimStart().startsWith("{") || rendered.trimStart().startsWith("[") -> PipePayload.MIME_JSON
                else -> PipePayload.MIME_TEXT_PLAIN
            }
            Result.success(
                ScriptExecutionResult(
                    output = rendered,
                    outputMime = mime,
                    stepCount = counter.count,
                    durationMs = elapsedMs.coerceAtLeast(1L),
                    traceLogs = trace
                )
            )
        } catch (e: SecurityException) {
            Result.failure(e)
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (e: JSONException) {
            Result.failure(IllegalArgumentException("JSON evaluation error: ${e.message}", e))
        }
    }

    private fun evalPipeline(
        expr: String,
        env: MutableMap<String, Any>,
        counter: StepCounter,
        depth: Int
    ): Any {
        checkDepth(depth)
        val stages = splitTopLevelByToken(expr, "|>")
        var current = evalExpression(stages.first(), env, counter, depth + 1)
        for (i in 1 until stages.size) {
            counter.tick("pipe")
            val stage = stages[i].trim()
            current = invokePipeStage(current, stage, env, counter, depth + 1)
        }
        return current
    }

    private fun invokePipeStage(
        receiver: Any,
        stage: String,
        env: Map<String, Any>,
        counter: StepCounter,
        depth: Int
    ): Any {
        checkDepth(depth)
        val openParen = stage.indexOf('(')
        val (name, rawArgs) = if (openParen > 0 && stage.endsWith(")")) {
            stage.substring(0, openParen).trim() to splitTopLevelArgs(stage.substring(openParen + 1, stage.length - 1))
        } else {
            stage.trim() to emptyList()
        }
        val args = rawArgs.map { evalExpression(it, env, counter, depth + 1) }
        return invokeMethodOrBuiltin(receiver, name, args, counter)
    }

    private fun evalExpression(
        raw: String,
        env: Map<String, Any>,
        counter: StepCounter,
        depth: Int
    ): Any {
        checkDepth(depth)
        counter.tick("expr")
        val parser = ExprParser(raw.trim(), env, counter, depth)
        val value = parser.parseBitOr()
        parser.skipWs()
        require(parser.isAtEnd()) { "Unexpected token '${parser.remainingPreview()}'" }
        return value
    }

    private inner class ExprParser(
        private val src: String,
        private val env: Map<String, Any>,
        private val counter: StepCounter,
        private val baseDepth: Int
    ) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= src.length
        fun remainingPreview(): String = src.substring(pos).take(18)

        fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        fun parseBitOr(): Any {
            var left = parseBitXor()
            while (true) {
                skipWs()
                if (pos < src.length && src[pos] == '|' && (pos + 1 >= src.length || src[pos + 1] != '>')) {
                    pos++
                    val right = parseBitXor()
                    left = asLong(left) or asLong(right)
                } else break
            }
            return left
        }

        private fun parseBitXor(): Any {
            var left = parseBitAnd()
            while (true) {
                skipWs()
                if (pos < src.length && src[pos] == '^') {
                    pos++
                    val right = parseBitAnd()
                    left = asLong(left) xor asLong(right)
                } else break
            }
            return left
        }

        private fun parseBitAnd(): Any {
            var left = parseShift()
            while (true) {
                skipWs()
                if (pos < src.length && src[pos] == '&') {
                    pos++
                    val right = parseShift()
                    left = asLong(left) and asLong(right)
                } else break
            }
            return left
        }

        private fun parseShift(): Any {
            var left = parseAddSub()
            while (true) {
                skipWs()
                when {
                    src.startsWith(">>>", pos) -> {
                        pos += 3
                        left = asLong(left) ushr asLong(parseAddSub()).toInt()
                    }
                    src.startsWith(">>", pos) -> {
                        pos += 2
                        left = asLong(left) shr asLong(parseAddSub()).toInt()
                    }
                    src.startsWith("<<", pos) -> {
                        pos += 2
                        left = asLong(left) shl asLong(parseAddSub()).toInt()
                    }
                    else -> return left
                }
            }
        }

        private fun parseAddSub(): Any {
            var left = parseMulDiv()
            while (true) {
                skipWs()
                when {
                    pos < src.length && src[pos] == '+' -> {
                        pos++
                        val right = parseMulDiv()
                        left = if (left is String || right is String || left is List<*> || right is List<*>) {
                            valueToString(left) + valueToString(right)
                        } else {
                            asLong(left) + asLong(right)
                        }
                    }
                    pos < src.length && src[pos] == '-' -> {
                        pos++
                        left = asLong(left) - asLong(parseMulDiv())
                    }
                    else -> return left
                }
            }
        }

        private fun parseMulDiv(): Any {
            var left = parseUnary()
            while (true) {
                skipWs()
                when {
                    pos < src.length && src[pos] == '*' -> {
                        pos++
                        left = asLong(left) * asLong(parseUnary())
                    }
                    pos < src.length && src[pos] == '/' -> {
                        pos++
                        val divisor = asLong(parseUnary())
                        require(divisor != 0L) { "Division by zero" }
                        left = asLong(left) / divisor
                    }
                    pos < src.length && src[pos] == '%' -> {
                        pos++
                        val divisor = asLong(parseUnary())
                        require(divisor != 0L) { "Modulo by zero" }
                        left = asLong(left) % divisor
                    }
                    else -> return left
                }
            }
        }

        private fun parseUnary(): Any {
            skipWs()
            return when {
                pos < src.length && src[pos] == '~' -> {
                    pos++
                    asLong(parseUnary()).inv()
                }
                pos < src.length && src[pos] == '-' -> {
                    pos++
                    -asLong(parseUnary())
                }
                pos < src.length && src[pos] == '+' -> {
                    pos++
                    asLong(parseUnary())
                }
                else -> parsePostfix()
            }
        }

        private fun parsePostfix(): Any {
            var target = parsePrimary()
            while (true) {
                skipWs()
                if (pos < src.length && src[pos] == '.') {
                    pos++
                    val member = readIdentifier()
                    skipWs()
                    target = if (pos < src.length && src[pos] == '(') {
                        val args = readCallArgs()
                        invokeMethodOrBuiltin(target, member, args, counter)
                    } else {
                        readProperty(target, member)
                    }
                } else break
            }
            return target
        }

        private fun parsePrimary(): Any {
            skipWs()
            require(pos < src.length) { "Unexpected end of expression" }
            return when (val ch = src[pos]) {
                '(' -> {
                    pos++
                    val inner = parseBitOr()
                    skipWs()
                    require(pos < src.length && src[pos] == ')') { "Missing closing ')'" }
                    pos++
                    inner
                }
                '"', '\'' -> readStringLiteral(ch)
                in '0'..'9' -> readNumberLiteral()
                else -> {
                    val ident = readIdentifier()
                    skipWs()
                    if (pos < src.length && src[pos] == '(') {
                        val args = readCallArgs()
                        invokeGlobalBuiltin(ident, args, env, counter)
                    } else {
                        when (ident) {
                            "true" -> true
                            "false" -> false
                            else -> env[ident] ?: throw IllegalArgumentException("Undefined variable '$ident'")
                        }
                    }
                }
            }
        }

        private fun readCallArgs(): List<Any> {
            pos++ // '('
            skipWs()
            val args = mutableListOf<Any>()
            if (pos < src.length && src[pos] == ')') {
                pos++
                return args
            }
            while (true) {
                checkDepth(baseDepth + 1)
                args.add(parseBitOr())
                skipWs()
                require(pos < src.length) { "Unclosed argument list" }
                if (src[pos] == ',') {
                    pos++
                } else if (src[pos] == ')') {
                    pos++
                    break
                } else {
                    throw IllegalArgumentException("Expected ',' or ')' near '${remainingPreview()}'")
                }
            }
            return args
        }

        private fun readIdentifier(): String {
            val start = pos
            require(pos < src.length && (src[pos].isLetter() || src[pos] == '_' || src[pos] == '$')) {
                "Expected identifier near '${remainingPreview()}'"
            }
            pos++
            while (pos < src.length && (src[pos].isLetterOrDigit() || src[pos] == '_')) {
                pos++
            }
            return src.substring(start, pos)
        }

        private fun readNumberLiteral(): Long {
            val start = pos
            return when {
                src.startsWith("0x", pos, ignoreCase = true) -> {
                    pos += 2
                    val hexStart = pos
                    while (pos < src.length && (src[pos] in '0'..'9' || src[pos] in 'a'..'f' || src[pos] in 'A'..'F')) {
                        pos++
                    }
                    require(pos > hexStart) { "Invalid hex literal near '${src.substring(start)}'" }
                    java.lang.Long.parseUnsignedLong(src.substring(hexStart, pos), 16)
                }
                src.startsWith("0b", pos, ignoreCase = true) -> {
                    pos += 2
                    val binStart = pos
                    while (pos < src.length && (src[pos] == '0' || src[pos] == '1')) {
                        pos++
                    }
                    require(pos > binStart) { "Invalid binary literal" }
                    java.lang.Long.parseUnsignedLong(src.substring(binStart, pos), 2)
                }
                else -> {
                    while (pos < src.length && src[pos].isDigit()) pos++
                    src.substring(start, pos).toLong()
                }
            }
        }

        private fun readStringLiteral(quote: Char): String {
            pos++ // opening quote
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                when {
                    c == '\\' && pos < src.length -> {
                        val next = src[pos++]
                        sb.append(
                            when (next) {
                                'n' -> '\n'
                                'r' -> '\r'
                                't' -> '\t'
                                '\\' -> '\\'
                                '"' -> '"'
                                '\'' -> '\''
                                else -> next
                            }
                        )
                    }
                    c == quote -> return sb.toString()
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("Unterminated string literal")
        }
    }

    private fun invokeGlobalBuiltin(
        name: String,
        args: List<Any>,
        env: Map<String, Any>,
        counter: StepCounter
    ): Any {
        counter.tick("fn:$name")
        return when (name) {
            "jsonPath" -> {
                val (jsonStr, path) = when (args.size) {
                    1 -> valueToString(env["input"] ?: "") to valueToString(args[0])
                    2 -> valueToString(args[0]) to valueToString(args[1])
                    else -> throw IllegalArgumentException("jsonPath expects (path) or (json, path)")
                }
                extractJsonPath(jsonStr, path)
            }
            "toHex", "hex" -> {
                val n = asLong(args.firstOrNull() ?: 0L)
                val prefix = (args.getOrNull(1) as? Boolean) == true
                val h = java.lang.Long.toHexString(n)
                if (prefix) "0x$h" else h
            }
            "hex0x" -> "0x" + java.lang.Long.toHexString(asLong(args.firstOrNull() ?: 0L))
            "fromHex" -> {
                val s = valueToString(args.firstOrNull() ?: "0").trim().removePrefix("0x").removePrefix("0X")
                java.lang.Long.parseUnsignedLong(s, 16)
            }
            "hexEncode" -> valueToString(args.firstOrNull() ?: "").toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
            "hexDecode" -> {
                val clean = valueToString(args.firstOrNull() ?: "").replace(Regex("\\s+"), "").removePrefix("0x")
                require(clean.length % 2 == 0) { "Hex payload must have even length" }
                String(clean.chunked(2).map { it.toInt(16).toByte() }.toByteArray(), Charsets.UTF_8)
            }
            "xorHex" -> {
                require(args.size == 2) { "xorHex(dataHex, keyHex) requires 2 arguments" }
                xorHexStrings(valueToString(args[0]), valueToString(args[1]))
            }
            "crc32" -> {
                val bytes = valueToString(args.firstOrNull() ?: "").toByteArray(Charsets.UTF_8)
                CRC32().apply { update(bytes) }.value
            }
            "crc32Hex" -> {
                val bytes = valueToString(args.firstOrNull() ?: "").toByteArray(Charsets.UTF_8)
                java.lang.Long.toHexString(CRC32().apply { update(bytes) }.value).padStart(8, '0')
            }
            "sha256" -> MessageDigest.getInstance("SHA-256")
                .digest(valueToString(args.firstOrNull() ?: "").toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            "sha512" -> MessageDigest.getInstance("SHA-512")
                .digest(valueToString(args.firstOrNull() ?: "").toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            "base64Encode", "b64enc" -> Base64.encodeToString(
                valueToString(args.firstOrNull() ?: "").toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP
            )
            "base64Decode", "b64dec" -> String(
                Base64.decode(valueToString(args.firstOrNull() ?: "").trim(), Base64.DEFAULT),
                Charsets.UTF_8
            )
            "base58Encode" -> CommunityPluginEngine.encodeBase58(
                valueToString(args.firstOrNull() ?: "").toByteArray(Charsets.UTF_8)
            )
            "base58Decode" -> String(
                CommunityPluginEngine.decodeBase58(valueToString(args.firstOrNull() ?: "").trim()),
                Charsets.UTF_8
            )
            "bech32Encode" -> {
                val hrp = args.getOrNull(0)?.let(::valueToString) ?: "df"
                val payload = valueToString(args.getOrNull(1) ?: "").toByteArray(Charsets.UTF_8)
                CommunityPluginEngine.encodeBech32(hrp, payload)
            }
            "bech32Decode" -> {
                val (_, bytes) = CommunityPluginEngine.decodeBech32(valueToString(args.firstOrNull() ?: ""))
                String(bytes, Charsets.UTF_8)
            }
            "jsonPretty" -> formatJson(valueToString(args.firstOrNull() ?: ""), pretty = true)
            "jsonMinify" -> formatJson(valueToString(args.firstOrNull() ?: ""), pretty = false)
            else -> throw IllegalArgumentException("Unknown sandbox function '$name'")
        }
    }

    private fun invokeMethodOrBuiltin(
        receiver: Any,
        method: String,
        args: List<Any>,
        counter: StepCounter
    ): Any {
        counter.tick("method:$method")
        val asStr by lazy { valueToString(receiver) }
        return when (method) {
            "trim" -> asStr.trim()
            "upper", "toUpperCase" -> asStr.uppercase(Locale.US)
            "lower", "toLowerCase" -> asStr.lowercase(Locale.US)
            "length", "len" -> when (receiver) {
                is List<*> -> receiver.size.toLong()
                else -> asStr.length.toLong()
            }
            "reverse" -> when (receiver) {
                is List<*> -> receiver.reversed()
                else -> asStr.reversed()
            }
            "replace", "regexReplace" -> {
                val pattern = valueToString(args.getOrNull(0) ?: throw IllegalArgumentException("replace(pattern, repl) missing pattern"))
                val repl = valueToString(args.getOrNull(1) ?: "")
                Regex(pattern).replace(asStr, repl)
            }
            "split" -> {
                val sep = valueToString(args.getOrNull(0) ?: "\n")
                if (sep.isEmpty()) asStr.map { it.toString() } else asStr.split(sep)
            }
            "join" -> {
                val sep = valueToString(args.getOrNull(0) ?: "\n")
                when (receiver) {
                    is List<*> -> receiver.joinToString(sep) { valueToString(it ?: "") }
                    else -> asStr.lines().joinToString(sep)
                }
            }
            "sort" -> when (receiver) {
                is List<*> -> receiver.map { valueToString(it ?: "") }.sorted()
                else -> asStr.lines().sorted().joinToString("\n")
            }
            "unique" -> when (receiver) {
                is List<*> -> receiver.map { valueToString(it ?: "") }.distinct()
                else -> asStr.lines().distinct().joinToString("\n")
            }
            "slice" -> {
                val start = asLong(args.getOrNull(0) ?: 0L).toInt().coerceIn(0, asStr.length)
                val end = args.getOrNull(1)?.let { asLong(it).toInt().coerceIn(start, asStr.length) } ?: asStr.length
                asStr.substring(start, end)
            }
            "padStart" -> {
                val len = asLong(args.getOrNull(0) ?: 0L).toInt().coerceIn(0, 1024)
                val padChar = valueToString(args.getOrNull(1) ?: " ").firstOrNull() ?: ' '
                asStr.padStart(len, padChar)
            }
            "padEnd" -> {
                val len = asLong(args.getOrNull(0) ?: 0L).toInt().coerceIn(0, 1024)
                val padChar = valueToString(args.getOrNull(1) ?: " ").firstOrNull() ?: ' '
                asStr.padEnd(len, padChar)
            }
            "jsonPath" -> {
                val path = valueToString(args.firstOrNull() ?: "$")
                extractJsonPath(asStr, path)
            }
            "jsonPretty" -> formatJson(asStr, pretty = true)
            "jsonMinify" -> formatJson(asStr, pretty = false)
            "base64Encode", "b64enc" -> Base64.encodeToString(asStr.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            "base64Decode", "b64dec" -> String(Base64.decode(asStr.trim(), Base64.DEFAULT), Charsets.UTF_8)
            "base58Encode" -> CommunityPluginEngine.encodeBase58(asStr.toByteArray(Charsets.UTF_8))
            "base58Decode" -> String(CommunityPluginEngine.decodeBase58(asStr.trim()), Charsets.UTF_8)
            "bech32Encode" -> {
                val hrp = args.firstOrNull()?.let(::valueToString) ?: "df"
                CommunityPluginEngine.encodeBech32(hrp, asStr.toByteArray(Charsets.UTF_8))
            }
            "sha256" -> MessageDigest.getInstance("SHA-256").digest(asStr.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            "toHex", "hexEncode" -> asStr.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
            "hexDecode" -> {
                val clean = asStr.replace(Regex("\\s+"), "").removePrefix("0x")
                require(clean.length % 2 == 0) { "Hex payload must have even length" }
                String(clean.chunked(2).map { it.toInt(16).toByte() }.toByteArray(), Charsets.UTF_8)
            }
            "toHexNum" -> java.lang.Long.toHexString(asLong(receiver))
            "template" -> {
                val tpl = valueToString(args.firstOrNull() ?: "{{value}}")
                tpl.replace("{{value}}", asStr)
                    .replace("{{length}}", asStr.length.toString())
            }
            else -> throw IllegalArgumentException("Unsupported sandbox method '$method'")
        }
    }

    private fun readProperty(target: Any, prop: String): Any = when (prop) {
        "length" -> when (target) {
            is List<*> -> target.size.toLong()
            else -> valueToString(target).length.toLong()
        }
        "trim" -> valueToString(target).trim()
        "upper" -> valueToString(target).uppercase(Locale.US)
        "lower" -> valueToString(target).lowercase(Locale.US)
        else -> throw IllegalArgumentException("Unknown property '.$prop'")
    }

    /** Evaluates bounded JSONPath queries supporting keys, `[index]`, and wildcard `[*]`. */
    fun extractJsonPath(rawJson: String, rawPath: String): String {
        val trimmedJson = rawJson.trim()
        val root: Any = when {
            trimmedJson.startsWith("{") -> JSONObject(trimmedJson)
            trimmedJson.startsWith("[") -> JSONArray(trimmedJson)
            else -> throw IllegalArgumentException("JSONPath input must be a JSON object or array")
        }
        val cleanPath = rawPath.trim().removePrefix("$").removePrefix(".")
        if (cleanPath.isEmpty()) return formatJson(trimmedJson, pretty = true)

        val tokens = parseJsonPathTokens(cleanPath)
        var nodes: List<Any?> = listOf(root)
        var usedWildcard = false

        for (tok in tokens) {
            val next = mutableListOf<Any?>()
            when (tok) {
                is PathToken.Key -> {
                    for (node in nodes) {
                        if (node is JSONObject && node.has(tok.name)) {
                            next.add(node.get(tok.name))
                        }
                    }
                }
                is PathToken.Index -> {
                    for (node in nodes) {
                        if (node is JSONArray && tok.index in 0 until node.length()) {
                            next.add(node.get(tok.index))
                        }
                    }
                }
                PathToken.Wildcard -> {
                    usedWildcard = true
                    for (node in nodes) {
                        when (node) {
                            is JSONArray -> for (i in 0 until node.length()) next.add(node.get(i))
                            is JSONObject -> node.keys().forEach { k -> next.add(node.get(k)) }
                        }
                    }
                }
            }
            nodes = next
        }

        if (nodes.isEmpty()) return "null"
        if (usedWildcard || nodes.size > 1) {
            return JSONArray(nodes).toString(2)
        }
        return when (val single = nodes.single()) {
            is JSONObject -> single.toString(2)
            is JSONArray -> single.toString(2)
            JSONObject.NULL, null -> "null"
            else -> single.toString()
        }
    }

    private sealed interface PathToken {
        data class Key(val name: String) : PathToken
        data class Index(val index: Int) : PathToken
        data object Wildcard : PathToken
    }

    private fun parseJsonPathTokens(path: String): List<PathToken> {
        val tokens = mutableListOf<PathToken>()
        var i = 0
        while (i < path.length) {
            when (path[i]) {
                '.' -> i++
                '[' -> {
                    val close = path.indexOf(']', i + 1)
                    require(close > i) { "Unclosed JSONPath bracket in '$path'" }
                    val inner = path.substring(i + 1, close).trim().trim('"', '\'')
                    if (inner == "*") {
                        tokens.add(PathToken.Wildcard)
                    } else {
                        val idx = inner.toIntOrNull()
                        if (idx != null) tokens.add(PathToken.Index(idx))
                        else tokens.add(PathToken.Key(inner))
                    }
                    i = close + 1
                }
                else -> {
                    val start = i
                    while (i < path.length && path[i] != '.' && path[i] != '[') i++
                    val name = path.substring(start, i).trim()
                    if (name.isNotEmpty()) tokens.add(PathToken.Key(name))
                }
            }
        }
        return tokens
    }

    private fun xorHexStrings(dataHex: String, keyHex: String): String {
        val dClean = dataHex.replace(Regex("\\s+"), "").removePrefix("0x")
        val kClean = keyHex.replace(Regex("\\s+"), "").removePrefix("0x")
        require(dClean.isNotEmpty() && dClean.length % 2 == 0) { "Data hex must have even length" }
        require(kClean.isNotEmpty() && kClean.length % 2 == 0) { "Key hex must have even length" }
        val data = dClean.chunked(2).map { it.toInt(16) }
        val key = kClean.chunked(2).map { it.toInt(16) }
        return data.mapIndexed { idx, b -> "%02x".format(b xor key[idx % key.size]) }.joinToString("")
    }

    private fun formatJson(raw: String, pretty: Boolean): String {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("{") -> if (pretty) JSONObject(trimmed).toString(2) else JSONObject(trimmed).toString()
            trimmed.startsWith("[") -> if (pretty) JSONArray(trimmed).toString(2) else JSONArray(trimmed).toString()
            else -> throw JSONException("Value is not valid JSON")
        }
    }

    private fun splitTopLevelStatements(script: String): List<String> {
        val stripped = script.lines().joinToString("\n") { line ->
            val trimmed = line.trimStart()
            if (trimmed.startsWith("//")) "" else line
        }
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var quote: Char? = null
        var escape = false
        var parenDepth = 0
        for (ch in stripped) {
            when {
                escape -> {
                    sb.append(ch)
                    escape = false
                }
                quote != null && ch == '\\' -> {
                    sb.append(ch)
                    escape = true
                }
                quote != null -> {
                    sb.append(ch)
                    if (ch == quote) quote = null
                }
                ch == '"' || ch == '\'' -> {
                    quote = ch
                    sb.append(ch)
                }
                ch == '(' -> {
                    parenDepth++
                    sb.append(ch)
                }
                ch == ')' -> {
                    if (parenDepth > 0) parenDepth--
                    sb.append(ch)
                }
                (ch == ';' || ch == '\n') && parenDepth == 0 -> {
                    val stmt = sb.toString().trim()
                    if (stmt.isNotEmpty()) out.add(stmt)
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        val tail = sb.toString().trim()
        if (tail.isNotEmpty()) out.add(tail)
        return out
    }

    private fun splitTopLevelByToken(expr: String, token: String): List<String> {
        val parts = mutableListOf<String>()
        var last = 0
        var i = 0
        var quote: Char? = null
        var escape = false
        var depth = 0
        while (i < expr.length) {
            val ch = expr[i]
            when {
                escape -> escape = false
                quote != null && ch == '\\' -> escape = true
                quote != null -> if (ch == quote) quote = null
                ch == '"' || ch == '\'' -> quote = ch
                ch == '(' -> depth++
                ch == ')' -> if (depth > 0) depth--
                depth == 0 && expr.startsWith(token, i) -> {
                    parts.add(expr.substring(last, i))
                    i += token.length
                    last = i
                    continue
                }
            }
            i++
        }
        parts.add(expr.substring(last))
        return parts
    }

    private fun splitTopLevelArgs(argStr: String): List<String> {
        if (argStr.isBlank()) return emptyList()
        val parts = mutableListOf<String>()
        var last = 0
        var i = 0
        var quote: Char? = null
        var escape = false
        var depth = 0
        while (i < argStr.length) {
            val ch = argStr[i]
            when {
                escape -> escape = false
                quote != null && ch == '\\' -> escape = true
                quote != null -> if (ch == quote) quote = null
                ch == '"' || ch == '\'' -> quote = ch
                ch == '(' -> depth++
                ch == ')' -> if (depth > 0) depth--
                depth == 0 && ch == ',' -> {
                    parts.add(argStr.substring(last, i).trim())
                    last = i + 1
                }
            }
            i++
        }
        parts.add(argStr.substring(last).trim())
        return parts.filter { it.isNotEmpty() }
    }

    private fun checkDepth(depth: Int) {
        require(depth <= MAX_AST_DEPTH) { "Expression nesting exceeds max depth ($MAX_AST_DEPTH)" }
    }

    private fun asLong(value: Any): Long = when (value) {
        is Long -> value
        is Int -> value.toLong()
        is String -> value.trim().let { s ->
            if (s.startsWith("0x", ignoreCase = true)) java.lang.Long.parseUnsignedLong(s.drop(2), 16)
            else s.toLong()
        }
        else -> throw IllegalArgumentException("Expected integer value, got '${previewValue(value)}'")
    }

    private fun valueToString(value: Any): String = when (value) {
        is List<*> -> value.joinToString("\n") { it?.toString().orEmpty() }
        else -> value.toString()
    }

    private fun previewValue(value: Any): String = valueToString(value).replace("\n", "\\n").take(48)

    private class StepCounter(private val maxSteps: Int) {
        var count: Int = 0
            private set

        fun tick(label: String) {
            count++
            if (count > maxSteps) {
                throw IllegalStateException("Sandbox execution halted: exceeded $maxSteps step budget ($label)")
            }
        }
    }

    companion object {
        private const val MAX_SCRIPT_CHARS = 16_384
        private const val MAX_INPUT_CHARS = 262_144
        private const val MAX_OUTPUT_CHARS = 524_288
        private const val MAX_EXECUTION_STEPS = 2_000
        private const val MAX_AST_DEPTH = 32

        private val ASSIGN_REGEX = Regex("""^(?:let|const|var)\s+([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.+)$""")

        private val FORBIDDEN_SYMBOLS = listOf(
            "Runtime.getRuntime",
            "ProcessBuilder",
            "Class.forName",
            "java.io.File",
            "java.net.Socket",
            "System.exit"
        )

        val PRESETS: List<ScriptPreset> = listOf(
            ScriptPreset(
                id = "jsonpath_pipeline",
                title = "JSONPath + Pipe",
                badge = "JSONPATH",
                sampleInput = """{"service":{"name":"edge-gw","port":8443},"nodes":[{"id":"ap-south-1","ok":true},{"id":"eu-central-1","ok":true}]}""",
                script = """
                    let extracted = jsonPath(input, "$.nodes[*].id");
                    extracted |> jsonMinify() |> base58Encode() |> template("nodes_b58={{value}} ({{length}} chars)")
                """.trimIndent()
            ),
            ScriptPreset(
                id = "bitwise_hex",
                title = "Bitwise & Hex XOR",
                badge = "BITWISE",
                sampleInput = "48656c6c6f",
                script = """
                    let mask = ((0xAB ^ 0xFF) << 2) & 0xFF;
                    let xored = xorHex(input, toHex(mask));
                    "mask=0x" + toHex(mask) + " xored=" + xored + " crc32=" + crc32Hex(input)
                """.trimIndent()
            ),
            ScriptPreset(
                id = "js_fluent_transform",
                title = "JS Fluent Chain",
                badge = "DSL",
                sampleInput = "  Bearer   devforge_token_9981  \n  Bearer   devforge_token_9981  ",
                script = """
                    let clean = input.split("\n").unique().join("\n").trim();
                    let masked = clean.replace("Bearer\\s+[A-Za-z0-9_]+", "Bearer [MASKED]");
                    masked.upper() + " | sha256=" + masked.sha256().slice(0, 16)
                """.trimIndent()
            )
        )
    }
}
